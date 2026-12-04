package com.gusgol.homing.core.domain.listing

import com.gusgol.homing.core.domain.FieldError

/**
 * A listing URL a person shared or pasted. The client only rejects what is plainly not a public web page;
 * the backend validates again (DNS, redirects, private addresses) before fetching anything.
 */
data class CapturedUrl(
    val url: String,
    val host: String,
) {
    companion object {
        const val MAX_LENGTH = 2048
        private val urlInText = Regex("""https?://[^\s<>"'`]+""", RegexOption.IGNORE_CASE)
        private val trailingPunctuation = charArrayOf('.', ',', ';', ':', '!', '?', ')', ']', '}')
        private val hostShape = Regex("""^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$""")
        private val ipv4 = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
        private val blockedSuffixes = listOf(".localhost", ".local", ".internal", ".lan", ".home.arpa")

        /**
         * Finds the first http(s) URL in [text], which may be a whole shared message ("Look at this
         * apartment https://…"). Returns the URL or why it can't be captured.
         */
        fun parse(text: String): Result {
            if (text.isBlank()) return Result.Invalid(FieldError.Required)
            val raw =
                urlInText.find(text)?.value?.trimEnd(*trailingPunctuation)
                    ?: return Result.Invalid(FieldError.InvalidUrl)
            if (raw.length > MAX_LENGTH) return Result.Invalid(FieldError.TooLong)
            val scheme = raw.substringBefore("://").lowercase()
            val rest = raw.substringAfter("://")
            val authority = rest.substringBefore('/').substringBefore('?').substringBefore('#')
            // Credentials in a URL are never needed for a public listing.
            if ('@' in authority) return Result.Invalid(FieldError.UnsupportedUrl)
            val host = authority.substringBefore(':').lowercase().trimEnd('.')
            val port = authority.substringAfter(':', "")
            if (port.isNotEmpty() && port != "80" && port != "443") return Result.Invalid(FieldError.UnsupportedUrl)
            if (!hostShape.matches(host)) return Result.Invalid(FieldError.UnsupportedUrl)
            if (ipv4.matches(host) || blockedSuffixes.any(host::endsWith)) {
                return Result.Invalid(FieldError.UnsupportedUrl)
            }
            if (host.substringAfterLast('.').all(Char::isDigit)) return Result.Invalid(FieldError.UnsupportedUrl)
            return Result.Valid(CapturedUrl("$scheme://$rest", host.removePrefix("www.")))
        }
    }

    sealed interface Result {
        data class Valid(
            val url: CapturedUrl,
        ) : Result

        data class Invalid(
            val error: FieldError,
        ) : Result
    }
}
