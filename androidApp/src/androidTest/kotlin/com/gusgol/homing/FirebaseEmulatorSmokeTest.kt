package com.gusgol.homing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthError
import com.gusgol.homing.core.domain.auth.AuthResult
import com.gusgol.homing.core.domain.auth.ProfileBootstrapResult
import com.gusgol.homing.core.domain.auth.SessionValidity
import com.gusgol.homing.core.domain.backend.BackendHealth
import com.gusgol.homing.core.domain.listing.CapturedImage
import com.gusgol.homing.core.domain.listing.CapturedUrl
import com.gusgol.homing.core.domain.listing.ExtractionError
import com.gusgol.homing.core.domain.listing.ExtractionStatus
import com.gusgol.homing.core.domain.listing.FactField
import com.gusgol.homing.core.domain.listing.ListingFacts
import com.gusgol.homing.core.domain.listing.Money
import com.gusgol.homing.core.domain.listing.SourceType
import com.gusgol.homing.core.domain.search.InviteLink
import com.gusgol.homing.core.domain.search.InviteToken
import com.gusgol.homing.core.domain.search.MemberRole
import com.gusgol.homing.core.domain.search.SearchDraft
import com.gusgol.homing.data.firebase.FirebaseBackend
import com.gusgol.homing.data.firebase.firebaseAuthRepository
import com.gusgol.homing.data.firebase.firebaseBackendHealthCheck
import com.gusgol.homing.data.firebase.firestoreListingRepository
import com.gusgol.homing.data.firebase.firestoreMembershipRepository
import com.gusgol.homing.data.firebase.firestoreSearchRepository
import com.gusgol.homing.data.firebase.firestoreUserProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * End-to-end against the Firebase Emulator Suite on the host (Auth, Firestore, and the real Security Rules).
 * Run with: firebase emulators:exec --only auth,firestore,storage,functions "./gradlew :androidApp:connectedDevDebugAndroidTest"
 * (build the functions first: npm --prefix functions run build).
 */
@RunWith(AndroidJUnit4::class)
class FirebaseEmulatorSmokeTest {
    private val auth by lazy { firebaseAuthRepository() }
    private val profiles by lazy { firestoreUserProfileRepository() }
    private val searches by lazy { firestoreSearchRepository() }
    private val memberships by lazy { firestoreMembershipRepository() }
    private val listings by lazy { firestoreListingRepository() }

    @Before
    fun useEmulators() {
        FirebaseBackend.useEmulators(host = "10.0.2.2")
    }

    @Test
    fun signUpBootstrapsTheProfileIdempotentlyAndTheUserCanSignBackIn() =
        runTest(timeout = 60.seconds) {
            auth.signOut()
            val email = "smoke-${Random.nextInt(0, Int.MAX_VALUE)}@example.test"
            val password = "password-123"

            val signUp = assertIs<AuthResult.Success>(auth.signUp("Smoke Test", email, password))
            assertEquals("Smoke Test", signUp.user.displayName)
            assertEquals(signUp.user, auth.currentUser.first())

            // First call creates users/{uid}; the second takes the update path, which the rules only allow
            // when uid and createdAt are unchanged.
            assertEquals(ProfileBootstrapResult.Success, profiles.ensureProfile(signUp.user))
            assertEquals(ProfileBootstrapResult.Success, profiles.ensureProfile(signUp.user.copy(displayName = null)))
            assertEquals(BackendHealth.Healthy, firebaseBackendHealthCheck().check())

            auth.signOut()
            assertNull(auth.currentUser.first())
            assertEquals(BackendHealth.Unhealthy("not-signed-in"), firebaseBackendHealthCheck().check())

            assertEquals(AuthResult.Failure(AuthError.InvalidCredentials), auth.signIn(email, "wrong-password"))
            assertEquals(AuthResult.Failure(AuthError.EmailAlreadyInUse), auth.signUp("Again", email, password))
            val signIn = assertIs<AuthResult.Success>(auth.signIn(email, password))
            assertEquals(signUp.user.uid, signIn.user.uid)
            assertEquals(SessionValidity.Valid, auth.verifySession())
            assertEquals(null, auth.sendPasswordReset(email))
            auth.signOut()
        }

    @Test
    fun searchesAreCreatedListedEditedAndIsolatedBetweenUsers() =
        // Real time: the adapter's write-acknowledgement timeout must not be skipped by virtual time.
        runTest(timeout = 60.seconds) { withContext(Dispatchers.Default) { searchScenario() } }

    private suspend fun searchScenario() {
        auth.signOut()
        val password = "password-123"
        val ana =
            assertIs<AuthResult.Success>(
                auth.signUp("Ana", "ana-${Random.nextInt(0, Int.MAX_VALUE)}@example.test", password),
            ).user

        // Batch: Search plus the owner's membership, accepted only together by the rules.
        val id = assertIs<Outcome.Success<String>>(searches.create(ana, SearchDraft("Next apartment", null))).value
        val listed = searches.searchesFor(ana.uid).first { list -> list.any { it.id == id } }
        assertEquals(listOf(ana.uid), listed.single { it.id == id }.memberIds)

        assertEquals(Outcome.Success(Unit), searches.update(id, SearchDraft("Our next home", "Porto Alegre")))
        val edited = searches.search(id).first { it?.name == "Our next home" }
        assertEquals("Porto Alegre", edited?.description)

        // Another user neither lists nor reads it.
        auth.signOut()
        val bruno =
            assertIs<AuthResult.Success>(
                auth.signUp("Bruno", "bruno-${Random.nextInt(0, Int.MAX_VALUE)}@example.test", password),
            ).user
        assertEquals(emptyList(), searches.searchesFor(bruno.uid).first())
        assertNull(searches.search(id).first())
        assertIs<Outcome.Failure>(searches.update(id, SearchDraft("Mine now", null)))
        auth.signOut()
    }

    @Test
    fun anInvitedAccountJoinsAndLosesAccessWhenRemoved() =
        runTest(timeout = 90.seconds) { withContext(Dispatchers.Default) { invitationScenario() } }

    private suspend fun invitationScenario() {
        auth.signOut()
        val password = "password-123"
        val suffix = Random.nextInt(0, Int.MAX_VALUE)
        val carolEmail = "carol-$suffix@example.test"
        val ana = assertIs<AuthResult.Success>(auth.signUp("Ana", "ana-i-$suffix@example.test", password)).user
        val id = assertIs<Outcome.Success<String>>(searches.create(ana, SearchDraft("Shared home", null))).value
        val search = assertNotNull(searches.search(id).first { it != null })

        val token = InviteToken.from(Random.nextBytes(InviteToken.BYTES))
        assertEquals(Outcome.Success(Unit), memberships.invite(search, ana, carolEmail, token))
        val link = assertNotNull(InviteLink.parse(InviteLink(id, token).format()))
        assertEquals(listOf(carolEmail), memberships.invitations(id).first().map { it.email })

        // Someone else with the link sees nothing and cannot join.
        auth.signOut()
        val dan = assertIs<AuthResult.Success>(auth.signUp("Dan", "dan-$suffix@example.test", password)).user
        assertEquals(Outcome.Success(null), memberships.invitation(link))

        // The invited account joins and then reads the Search.
        auth.signOut()
        val carol = assertIs<AuthResult.Success>(auth.signUp("Carol", carolEmail, password)).user
        val invitation = assertNotNull(assertIs<Outcome.Success<*>>(memberships.invitation(link)).value)
        assertIs<com.gusgol.homing.core.domain.search.Invitation>(invitation)
        assertEquals(Outcome.Success(Unit), memberships.accept(invitation, carol))
        assertEquals("Shared home", searches.search(id).first { it != null }?.name)
        val members = memberships.members(id).first { it.size == 2 }
        assertEquals(listOf(MemberRole.Owner, MemberRole.Member), members.map { it.role })
        // A used invitation cannot be accepted a second time by another account.
        auth.signOut()
        assertIs<AuthResult.Success>(auth.signIn("dan-$suffix@example.test", password))
        assertIs<Outcome.Failure>(memberships.accept(invitation, dan))

        // The owner removes Carol; she loses access.
        auth.signOut()
        assertIs<AuthResult.Success>(auth.signIn("ana-i-$suffix@example.test", password))
        assertEquals(Outcome.Success(Unit), memberships.removeMember(id, carol.uid))
        auth.signOut()
        assertIs<AuthResult.Success>(auth.signIn(carolEmail, password))
        assertNull(searches.search(id).first())
        assertEquals(emptyList(), searches.searchesFor(carol.uid).first())
        auth.signOut()
    }

    @Test
    fun aCapturedUrlIsKeptWhenExtractionFailsAndCanBeCorrected() =
        runTest(timeout = 120.seconds) { withContext(Dispatchers.Default) { listingScenario() } }

    private suspend fun listingScenario() {
        auth.signOut()
        val password = "password-123"
        val suffix = Random.nextInt(0, Int.MAX_VALUE)
        val ana = assertIs<AuthResult.Success>(auth.signUp("Ana", "ana-l-$suffix@example.test", password)).user
        val searchId = assertIs<Outcome.Success<String>>(searches.create(ana, SearchDraft("Listings", null))).value

        // .invalid never resolves (RFC 6761): the backend trigger must fail cleanly, keeping the source.
        val url = assertIs<CapturedUrl.Result.Valid>(CapturedUrl.parse("https://listing.invalid/apto/1")).url
        val id = assertIs<Outcome.Success<String>>(listings.captureUrl(searchId, ana, url)).value
        val failed =
            withTimeout(60.seconds) {
                listings.listing(searchId, id).first { it?.extraction?.status == ExtractionStatus.Failed }
            }
        assertNotNull(failed)
        assertEquals(ExtractionError.Unreachable, failed.extraction.error)
        assertEquals("https://listing.invalid/apto/1", failed.source.url)
        assertEquals(
            listOf(id),
            listings
                .listings(searchId)
                .first()
                .listings
                .map { it.id },
        )

        // Manual entry is never blocked by a failed extraction.
        val facts = failed.facts.copy(title = "Apartamento 2 dormitórios", price = Money(85_000_000), bedrooms = 2)
        val edited = setOf(FactField.Title, FactField.Price, FactField.Bedrooms)
        assertEquals(Outcome.Success(Unit), listings.saveFacts(searchId, id, facts, edited, ana.uid))
        val saved = assertNotNull(listings.listing(searchId, id).first { it?.reviewed == true })
        assertEquals(Money(85_000_000), saved.facts.price)
        assertEquals(edited, saved.edited)

        // A non-member neither reads nor captures into the Search.
        auth.signOut()
        val bruno = assertIs<AuthResult.Success>(auth.signUp("Bruno", "bruno-l-$suffix@example.test", password)).user
        assertNull(listings.listing(searchId, id).first())
        assertIs<Outcome.Failure>(listings.captureUrl(searchId, bruno, url))
        auth.signOut()
    }

    @Test
    fun aCapturedImageIsStoredForMembersOnlyAndKeptWithoutAutomaticReading() =
        runTest(timeout = 120.seconds) { withContext(Dispatchers.Default) { imageScenario() } }

    private suspend fun imageScenario() {
        auth.signOut()
        val password = "password-123"
        val suffix = Random.nextInt(0, Int.MAX_VALUE)
        val ana = assertIs<AuthResult.Success>(auth.signUp("Ana", "ana-img-$suffix@example.test", password)).user
        val searchId = assertIs<Outcome.Success<String>>(searches.create(ana, SearchDraft("Images", null))).value

        // A synthetic JPEG-shaped payload; with AI reading off the backend never decodes it.
        val bytes =
            byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()) + ByteArray(2048) { it.toByte() }
        val image = assertIs<CapturedImage.Result.Valid>(CapturedImage.from(bytes)).image
        val id = assertIs<Outcome.Success<String>>(listings.captureImage(searchId, ana, image)).value

        val failed =
            withTimeout(60.seconds) {
                listings.listing(searchId, id).first { it?.extraction?.status == ExtractionStatus.Failed }
            }
        assertNotNull(failed)
        assertEquals(SourceType.Image, failed.source.type)
        assertEquals(ExtractionError.Unavailable, failed.extraction.error)
        val stored = assertIs<Outcome.Success<ByteArray>>(listings.sourceImage(failed)).value
        assertTrue(stored.contentEquals(bytes), "the original image is kept as uploaded")

        // A non-member can neither read the image nor upload into the Search.
        auth.signOut()
        val bruno = assertIs<AuthResult.Success>(auth.signUp("Bruno", "bruno-img-$suffix@example.test", password)).user
        assertIs<Outcome.Failure>(listings.sourceImage(failed))
        assertIs<Outcome.Failure>(listings.captureImage(searchId, bruno, image))
        auth.signOut()
    }

    @Test
    fun anEditIsSignedAndDeletingAListingRemovesItsImageForEveryone() =
        runTest(timeout = 120.seconds) { withContext(Dispatchers.Default) { deletionScenario() } }

    private suspend fun deletionScenario() {
        auth.signOut()
        val password = "password-123"
        val suffix = Random.nextInt(0, Int.MAX_VALUE)
        val ana = assertIs<AuthResult.Success>(auth.signUp("Ana", "ana-del-$suffix@example.test", password)).user
        val searchId = assertIs<Outcome.Success<String>>(searches.create(ana, SearchDraft("Deleting", null))).value
        val bytes =
            byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()) + ByteArray(1024) { it.toByte() }
        val image = assertIs<CapturedImage.Result.Valid>(CapturedImage.from(bytes)).image
        val id = assertIs<Outcome.Success<String>>(listings.captureImage(searchId, ana, image)).value
        val captured =
            withTimeout(60.seconds) {
                listings.listing(searchId, id).first { it?.extraction?.status == ExtractionStatus.Failed }
            }!!

        // Editing records who edited, through the real Security Rules.
        assertIs<Outcome.Success<Unit>>(
            listings.saveFacts(searchId, id, ListingFacts(title = "Casa"), setOf(FactField.Title), ana.uid),
        )
        val edited = withTimeout(30.seconds) { listings.listing(searchId, id).first { it?.updatedBy == ana.uid } }!!
        assertEquals("Casa", edited.facts.title)

        // Deleting removes the listing, and the backend then deletes its original image.
        assertIs<Outcome.Success<Unit>>(listings.delete(edited))
        withTimeout(30.seconds) { listings.listing(searchId, id).first { it == null } }
        withTimeout(60.seconds) {
            while (listings.sourceImage(captured) is Outcome.Success) delay(1_000)
        }
        auth.signOut()
    }
}
