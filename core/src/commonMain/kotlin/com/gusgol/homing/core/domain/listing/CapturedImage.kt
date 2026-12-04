package com.gusgol.homing.core.domain.listing

/**
 * A screenshot or photo ready to upload: the platform picker re-encodes what the person chose as JPEG,
 * at most [MAX_DIMENSION] px on the long side, so uploads stay small and metadata (location!) is dropped.
 */
class CapturedImage private constructor(
    val bytes: ByteArray,
) {
    val contentType: String get() = JPEG

    companion object {
        const val JPEG = "image/jpeg"
        const val MAX_DIMENSION = 2048

        /** Must match firebase/storage.rules and the backend. */
        const val MAX_BYTES = 5 * 1024 * 1024

        /** Accepts a JPEG within the size limit; anything else is rejected before upload. */
        fun from(bytes: ByteArray): Result =
            when {
                bytes.isEmpty() -> Result.Invalid(Problem.Empty)
                bytes.size > MAX_BYTES -> Result.Invalid(Problem.TooLarge)
                !isJpeg(bytes) -> Result.Invalid(Problem.NotAnImage)
                else -> Result.Valid(CapturedImage(bytes))
            }

        private fun isJpeg(bytes: ByteArray): Boolean =
            bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
    }

    enum class Problem { Empty, TooLarge, NotAnImage }

    sealed interface Result {
        class Valid(
            val image: CapturedImage,
        ) : Result

        data class Invalid(
            val problem: Problem,
        ) : Result
    }
}
