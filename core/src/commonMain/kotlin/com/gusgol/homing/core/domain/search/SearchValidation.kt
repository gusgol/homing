package com.gusgol.homing.core.domain.search

import com.gusgol.homing.core.domain.FieldError

/** Input rules for a Search; the same limits are enforced by Security Rules. */
object SearchValidation {
    const val MAX_NAME_LENGTH = 80
    const val MAX_DESCRIPTION_LENGTH = 500

    fun name(raw: String): FieldError? {
        val name = raw.trim()
        return when {
            name.isEmpty() -> FieldError.Required
            name.length > MAX_NAME_LENGTH -> FieldError.TooLong
            else -> null
        }
    }

    fun description(raw: String): FieldError? =
        if (raw.trim().length > MAX_DESCRIPTION_LENGTH) FieldError.TooLong else null

    /** Normalized draft (trimmed; a blank description becomes null). Call after validation passes. */
    fun draft(
        name: String,
        description: String,
    ): SearchDraft = SearchDraft(name = name.trim(), description = description.trim().ifEmpty { null })
}
