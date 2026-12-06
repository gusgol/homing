package com.gusgol.homing.feature.listings

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.core.domain.auth.alice
import com.gusgol.homing.core.domain.listing.CapturedImage
import com.gusgol.homing.core.domain.listing.Extraction
import com.gusgol.homing.core.domain.listing.ExtractionStatus
import com.gusgol.homing.core.domain.listing.FactField
import com.gusgol.homing.core.domain.listing.FakeListingRepository
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.listing.ListingFacts
import com.gusgol.homing.core.domain.listing.ListingRepository
import com.gusgol.homing.core.domain.listing.ListingType
import com.gusgol.homing.core.domain.listing.Money
import com.gusgol.homing.core.domain.listing.SourceType
import com.gusgol.homing.core.domain.listing.listing
import com.gusgol.homing.core.domain.search.FakeSearchRepository
import com.gusgol.homing.core.domain.search.search
import com.gusgol.homing.platform.PickedImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ListingsViewModelsTest {
    private lateinit var dispatcher: TestDispatcher
    private val searches = FakeSearchRepository()
    private val listings = FakeListingRepository()

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun captureInsideASearchSavesTheLinkFoundInText() =
        runTest(dispatcher) {
            val vm = CaptureViewModel(alice, "s1", "Veja https://imoveis.example.test/a/1 !", searches, listings)
            vm.submit()
            advanceUntilIdle()
            assertEquals(
                listOf("s1" to "https://imoveis.example.test/a/1"),
                listings.captured.map {
                    it.first to
                        it.second.url
                },
            )
            assertEquals(
                "s1",
                vm.state.value.saved
                    ?.searchId,
            )
        }

    @Test
    fun captureRejectsAnUnsupportedLinkWithoutSaving() =
        runTest(dispatcher) {
            val vm = CaptureViewModel(alice, "s1", "http://192.168.0.1/admin", searches, listings)
            vm.submit()
            advanceUntilIdle()
            assertEquals(FieldError.UnsupportedUrl, vm.state.value.linkError)
            assertTrue(listings.captured.isEmpty())
        }

    @Test
    fun sharedCaptureAsksForASearchWhenThereAreSeveral() =
        runTest(dispatcher) {
            searches.seed(search("s1", "alice"), search("s2", "alice"))
            val vm = CaptureViewModel(alice, null, "https://example.test/x", searches, listings)
            vm.searches.launchIn(backgroundScope)
            advanceUntilIdle()
            vm.submit()
            assertEquals(FieldError.Required, vm.state.value.searchError)

            vm.select("s2")
            vm.submit()
            advanceUntilIdle()
            assertEquals(
                "s2",
                vm.state.value.saved
                    ?.searchId,
            )
        }

    @Test
    fun sharedCaptureUsesTheOnlySearch() =
        runTest(dispatcher) {
            searches.seed(search("only", "alice"), search("other", "bob"))
            val vm = CaptureViewModel(alice, null, "https://example.test/x", searches, listings)
            vm.searches.launchIn(backgroundScope)
            advanceUntilIdle()
            vm.submit()
            advanceUntilIdle()
            assertEquals(
                "only",
                vm.state.value.saved
                    ?.searchId,
            )
        }

    @Test
    fun captureFailureKeepsTheFormAndReportsTheError() =
        runTest(dispatcher) {
            listings.writeError = DataError.PermissionDenied
            val vm = CaptureViewModel(alice, "s1", "https://example.test/x", searches, listings)
            vm.submit()
            advanceUntilIdle()
            assertEquals(DataError.PermissionDenied, vm.state.value.error)
            assertNull(vm.state.value.saved)
            assertEquals("https://example.test/x", vm.link.text.toString())
        }

    @Test
    fun reviewFillsExtractedFactsButNeverOverwritesTyping() =
        runTest(dispatcher) {
            listings.seed(listing("l1"))
            val vm = ListingReviewViewModel("s1", "l1", "bob", listings)
            vm.listing.launchIn(backgroundScope)
            advanceUntilIdle()

            vm.fields.getValue(ReviewField.Title).setTextAndPlaceCursorAtEnd("Meu título")
            vm.onEdited(ReviewField.Title)
            listings.update("l1") {
                it.copy(
                    facts = ListingFacts(title = "Título extraído", price = Money(125_000_000), areaM2 = 112.5),
                    extraction = it.extraction.copy(status = ExtractionStatus.Done),
                )
            }
            advanceUntilIdle()

            assertEquals(
                "Meu título",
                vm.fields
                    .getValue(ReviewField.Title)
                    .text
                    .toString(),
            )
            assertEquals(
                "1.250.000",
                vm.fields
                    .getValue(ReviewField.Price)
                    .text
                    .toString(),
            )
            assertEquals(
                "112,5",
                vm.fields
                    .getValue(ReviewField.Area)
                    .text
                    .toString(),
            )
        }

    @Test
    fun reviewSavesParsedFactsAndMarksTouchedFieldsAsEdited() =
        runTest(dispatcher) {
            listings.seed(
                listing("l1", facts = ListingFacts(title = "Apto", bedrooms = 2), edited = setOf(FactField.City)),
            )
            val vm = ListingReviewViewModel("s1", "l1", "bob", listings)
            vm.listing.launchIn(backgroundScope)
            advanceUntilIdle()

            vm.fields.getValue(ReviewField.Price).setTextAndPlaceCursorAtEnd("R$ 850.000")
            vm.onEdited(ReviewField.Price)
            vm.setListingType(ListingType.Sale)
            vm.save()
            advanceUntilIdle()

            assertTrue(vm.state.value.saved)
            assertEquals(setOf(FactField.City, FactField.Price, FactField.ListingType), listings.savedEdits.single())
            val saved = (vm.listing.value as com.gusgol.homing.ui.LoadState.Ready).value!!.facts
            assertEquals(Money(85_000_000), saved.price)
            assertEquals(2, saved.bedrooms)
            assertEquals("Apto", saved.title)
            assertEquals("bob", (vm.listing.value as com.gusgol.homing.ui.LoadState.Ready).value!!.updatedBy)
        }

    @Test
    fun reviewRejectsInvalidNumbersWithoutSaving() =
        runTest(dispatcher) {
            listings.seed(listing("l1"))
            val vm = ListingReviewViewModel("s1", "l1", "bob", listings)
            vm.listing.launchIn(backgroundScope)
            advanceUntilIdle()

            vm.fields.getValue(ReviewField.Area).setTextAndPlaceCursorAtEnd("muito")
            vm.fields.getValue(ReviewField.Bedrooms).setTextAndPlaceCursorAtEnd("300")
            vm.save()
            advanceUntilIdle()

            assertEquals(
                mapOf(ReviewField.Area to FieldError.InvalidNumber, ReviewField.Bedrooms to FieldError.InvalidNumber),
                vm.state.value.errors,
            )
            assertTrue(listings.savedEdits.isEmpty())
        }

    @Test
    fun retryAsksForAnotherAttempt() =
        runTest(dispatcher) {
            listings.seed(listing("l1", extraction = Extraction(ExtractionStatus.Failed, 1, null, null)))
            val vm = ListingReviewViewModel("s1", "l1", "bob", listings)
            vm.listing.launchIn(backgroundScope)
            advanceUntilIdle()
            vm.retryExtraction()
            advanceUntilIdle()
            assertEquals(1, listings.retries)
            val listing = (vm.listing.value as com.gusgol.homing.ui.LoadState.Ready).value!!
            assertEquals(2, listing.extraction.attempt)
        }

    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3)

    private fun imageCapture(
        presetSearchId: String? = "s1",
        sharedImage: ByteArray? = null,
        prepare: suspend (ByteArray) -> ByteArray? = { jpeg },
    ) = CaptureViewModel(alice, presetSearchId, null, searches, listings, sharedImage, prepare)

    @Test
    fun aPickedImageIsPreparedAndSavedAsAnImageListing() =
        runTest(dispatcher) {
            val vm = imageCapture()
            vm.onImagePicked(PickedImage.Bytes(byteArrayOf(1, 2, 3)))
            advanceUntilIdle()
            assertTrue(vm.state.value.image != null)

            vm.submit()
            advanceUntilIdle()
            val saved = assertNotNull(vm.state.value.saved)
            val stored = listings.listing("s1", saved.listingId).first()!!
            assertEquals(SourceType.Image, stored.source.type)
            assertTrue(listings.images.getValue(stored.source.imagePath!!).contentEquals(jpeg))
            assertTrue(listings.captured.isEmpty(), "the link field is ignored when an image is chosen")
        }

    @Test
    fun aSharedImageArrivesPreparedAndAsksForTheSearch() =
        runTest(dispatcher) {
            searches.seed(search("s1", "alice"), search("s2", "alice"))
            val vm = imageCapture(presetSearchId = null, sharedImage = byteArrayOf(9))
            vm.searches.launchIn(backgroundScope)
            advanceUntilIdle()
            assertTrue(vm.state.value.image != null)
            vm.submit()
            assertEquals(FieldError.Required, vm.state.value.searchError)
            vm.select("s1")
            vm.submit()
            advanceUntilIdle()
            assertEquals(
                "s1",
                vm.state.value.saved
                    ?.searchId,
            )
        }

    @Test
    fun unreadableAndOversizedImagesAreExplainedAndNotKept() =
        runTest(dispatcher) {
            val unreadable = imageCapture(prepare = { null })
            unreadable.onImagePicked(PickedImage.Bytes(byteArrayOf(1)))
            advanceUntilIdle()
            assertEquals(ImageProblem.Unreadable, unreadable.state.value.imageProblem)
            assertNull(unreadable.state.value.image)

            val huge = imageCapture(prepare = { jpeg + ByteArray(CapturedImage.MAX_BYTES) })
            huge.onImagePicked(PickedImage.Bytes(byteArrayOf(1)))
            advanceUntilIdle()
            assertEquals(ImageProblem.TooLarge, huge.state.value.imageProblem)

            val failed = imageCapture()
            failed.onImagePicked(PickedImage.Failed)
            assertEquals(ImageProblem.Unreadable, failed.state.value.imageProblem)
            failed.onImagePicked(PickedImage.Cancelled)
            assertEquals(ImageProblem.Unreadable, failed.state.value.imageProblem, "cancelling changes nothing")
        }

    @Test
    fun anUploadErrorKeepsTheImageForAnotherTry() =
        runTest(dispatcher) {
            listings.uploadError = DataError.Offline
            val vm = imageCapture()
            vm.onImagePicked(PickedImage.Bytes(byteArrayOf(1)))
            advanceUntilIdle()
            vm.submit()
            advanceUntilIdle()
            assertEquals(DataError.Offline, vm.state.value.error)
            assertTrue(vm.state.value.image != null)
            assertNull(vm.state.value.saved)

            listings.uploadError = null
            vm.submit()
            advanceUntilIdle()
            assertTrue(vm.state.value.saved != null)
        }

    @Test
    fun removingTheImageGoesBackToTheLink() =
        runTest(dispatcher) {
            val vm = imageCapture()
            vm.onImagePicked(PickedImage.Bytes(byteArrayOf(1)))
            advanceUntilIdle()
            vm.removeImage()
            vm.link.setTextAndPlaceCursorAtEnd("https://example.test/a")
            vm.submit()
            advanceUntilIdle()
            assertEquals(1, listings.captured.size)
        }

    @Test
    fun reviewLoadsTheOriginalImageOfImageListings() =
        runTest(dispatcher) {
            val capture = imageCapture()
            capture.onImagePicked(PickedImage.Bytes(byteArrayOf(1)))
            advanceUntilIdle()
            capture.submit()
            advanceUntilIdle()
            val id =
                capture.state.value.saved!!
                    .listingId

            val vm = ListingReviewViewModel("s1", id, "bob", listings)
            vm.listing.launchIn(backgroundScope)
            advanceUntilIdle()
            val loaded = assertIs<SourceImage.Loaded>(vm.sourceImage.value)
            assertTrue(loaded.bytes.contentEquals(jpeg))

            listings.seed(listing("url"))
            val urlReview = ListingReviewViewModel("s1", "url", "bob", listings)
            urlReview.listing.launchIn(backgroundScope)
            advanceUntilIdle()
            assertEquals(SourceImage.None, urlReview.sourceImage.value)
        }

    @Test
    fun reviewDoesNotSubscribeBeforeUiCollectsAndStopsWhenIdle() =
        runTest(dispatcher) {
            listings.seed(listing("l1", facts = ListingFacts(title = "Apto")))
            val counting = CountingListingRepository(listings)
            val vm = ListingReviewViewModel("s1", "l1", "bob", counting)
            runCurrent()
            assertEquals(0, counting.subscriptions)
            assertEquals(0, counting.active)

            val job = vm.listing.launchIn(backgroundScope)
            runCurrent()
            assertEquals(1, counting.subscriptions)
            assertEquals(1, counting.active)
            assertEquals(
                "Apto",
                vm.fields
                    .getValue(ReviewField.Title)
                    .text
                    .toString(),
            )

            job.cancel()
            advanceTimeBy(6.seconds)
            runCurrent()
            assertEquals(0, counting.active)
        }
}

private class CountingListingRepository(
    private val delegate: ListingRepository,
) : ListingRepository by delegate {
    var subscriptions = 0
    var active = 0

    override fun listing(
        searchId: String,
        listingId: String,
    ): Flow<Listing?> =
        delegate
            .listing(searchId, listingId)
            .onStart {
                subscriptions++
                active++
            }.onCompletion { active-- }
}
