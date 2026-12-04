package com.gusgol.homing.core.domain.search

/**
 * A random invitation secret. Only the link carries [value]; Firestore stores the invitation under
 * [hash], so reading the database never reveals a usable token.
 */
class InviteToken(
    val value: String,
) {
    val hash: String get() = Sha256.hex(value.encodeToByteArray())

    override fun toString() = "InviteToken(****)"

    companion object {
        const val BYTES = 32

        /** [randomBytes] must come from a cryptographically secure source. */
        fun from(randomBytes: ByteArray): InviteToken {
            require(randomBytes.size == BYTES) { "Expected $BYTES random bytes" }
            return InviteToken(randomBytes.toHex())
        }

        fun isWellFormed(value: String): Boolean = value.length == BYTES * 2 && value.all { it in HEX_DIGITS }
    }
}

/** `homing://invite?s=<searchId>&t=<token>`: opens the app on the invitation. */
data class InviteLink(
    val searchId: String,
    val token: InviteToken,
) {
    val invitationId: String get() = token.hash

    fun format(): String = "$PREFIX?$SEARCH_PARAM=$searchId&$TOKEN_PARAM=${token.value}"

    override fun toString() = "InviteLink(searchId=$searchId)"

    companion object {
        private const val PREFIX = "homing://invite"
        private const val SEARCH_PARAM = "s"
        private const val TOKEN_PARAM = "t"
        private val searchIdShape = Regex("^[A-Za-z0-9]{1,64}$")
        private val linkInText = Regex("homing://invite\\?[A-Za-z0-9=&]+")

        /**
         * Finds an invite link in [text], which may be a whole shared message. Returns null for anything
         * malformed, so a tampered link never reaches the backend.
         */
        fun parse(text: String): InviteLink? {
            val url = linkInText.find(text.trim())?.value ?: return null
            val params =
                url
                    .substringAfter('?')
                    .split('&')
                    .mapNotNull { part ->
                        part.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] }
                    }.toMap()
            val searchId = params[SEARCH_PARAM]?.takeIf(searchIdShape::matches) ?: return null
            val token = params[TOKEN_PARAM]?.takeIf(InviteToken::isWellFormed) ?: return null
            return InviteLink(searchId, InviteToken(token))
        }
    }
}

private const val HEX_DIGITS = "0123456789abcdef"

internal fun ByteArray.toHex(): String =
    buildString(size * 2) {
        for (byte in this@toHex) {
            val v = byte.toInt() and 0xff
            append(HEX_DIGITS[v ushr 4])
            append(HEX_DIGITS[v and 0x0f])
        }
    }
