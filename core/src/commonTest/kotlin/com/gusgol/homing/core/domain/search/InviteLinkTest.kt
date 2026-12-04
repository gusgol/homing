package com.gusgol.homing.core.domain.search

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

class InviteLinkTest {
    private val token = InviteToken.from(ByteArray(InviteToken.BYTES) { it.toByte() })

    @Test
    fun sha256MatchesKnownVectors() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Sha256.hex("abc".encodeToByteArray()),
        )
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            Sha256.hex(ByteArray(0)),
        )
        assertEquals(
            "41edece42d63e8d9bf515a9ba6932e1c20cbc9f5a5d134645adb5db1b9737ea3",
            Sha256.hex("a".repeat(1000).encodeToByteArray()),
        )
    }

    @Test
    fun tokensAreHexOfTheRandomBytes() {
        assertEquals("000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f", token.value)
        assertFailsWith<IllegalArgumentException> { InviteToken.from(ByteArray(16)) }
        assertFalse(token.toString().contains(token.value))
    }

    @Test
    fun aFormattedLinkParsesBackEvenInsideAMessage() {
        val link = InviteLink("abc123", token)
        val message = "Join my search on Homing: ${link.format()} (expires in 7 days)"

        val parsed = InviteLink.parse(message)

        assertEquals(link.searchId, parsed?.searchId)
        assertEquals(link.invitationId, parsed?.invitationId)
    }

    @Test
    fun malformedOrTamperedLinksAreRejected() {
        val valid = InviteLink("abc123", token).format()
        listOf(
            "",
            "https://example.test",
            valid.replace("s=abc123", "s="),
            valid.replace("s=abc123", "s=abc/../x"),
            valid.dropLast(1),
            valid + "0",
            valid.replace("t=00", "t=ZZ"),
            "homing://invite?s=abc123",
        ).forEach { assertNull(InviteLink.parse(it), "accepted: $it") }
    }

    @Test
    fun invitationStatusFollowsAcceptRevokeAndExpiry() {
        val pending = invitation(createdAt = FakeSearchRepository.NOW)
        val now = FakeSearchRepository.NOW

        assertEquals(InvitationStatus.Pending, pending.status(now))
        assertEquals(InvitationStatus.Pending, pending.status(now + 7.days - 1.seconds))
        assertEquals(InvitationStatus.Expired, pending.status(now + 7.days))
        assertEquals(InvitationStatus.Revoked, pending.copy(revokedAt = now).status(now))
        assertEquals(
            InvitationStatus.Accepted,
            pending.copy(acceptedBy = "bob", acceptedAt = now).status(now + 30.days),
        )
        // Not yet stamped by the server: still pending, never "expired".
        assertEquals(InvitationStatus.Pending, pending.copy(createdAt = null).status(now + 30.days))
    }
}
