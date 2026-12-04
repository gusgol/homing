package com.gusgol.homing.core.domain.listing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CapturedImageTest {
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2)

    @Test
    fun acceptsAJpegWithinTheLimit() {
        val image = assertIs<CapturedImage.Result.Valid>(CapturedImage.from(jpeg)).image
        assertEquals("image/jpeg", image.contentType)
    }

    @Test
    fun rejectsEmptyOversizedAndNonJpegData() {
        assertEquals(CapturedImage.Result.Invalid(CapturedImage.Problem.Empty), CapturedImage.from(ByteArray(0)))
        assertEquals(
            CapturedImage.Result.Invalid(CapturedImage.Problem.TooLarge),
            CapturedImage.from(jpeg + ByteArray(CapturedImage.MAX_BYTES)),
        )
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        assertEquals(CapturedImage.Result.Invalid(CapturedImage.Problem.NotAnImage), CapturedImage.from(png))
    }
}
