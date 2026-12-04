package com.gusgol.homing.core.domain.listing

/**
 * pt-BR number input and output for listings: "1.250.000" and "1.250.000,50" are amounts in reais,
 * "112,5" is an area. Formatting lives here (not in the platform) so both apps format identically.
 */
object BrNumbers {
    private const val MAX_MINOR = 100_000_000_000L * 100 // R$ 100 bilhões

    /** Parses a typed amount in reais to centavos, or null if it isn't a number. */
    fun parseMoney(text: String): Long? {
        val cleaned =
            text
                .trim()
                .removePrefix("R$")
                .trim()
                .replace(" ", "")
        if (cleaned.isEmpty()) return null
        val (whole, fraction) =
            when {
                ',' in cleaned -> cleaned.substringBeforeLast(',') to cleaned.substringAfterLast(',')

                // "1.250" in pt-BR is a thousand-separated integer, never a decimal.
                else -> cleaned to ""
            }
        val digits = whole.replace(".", "")
        if (digits.isEmpty() || !digits.all(Char::isDigit) || !fraction.all(Char::isDigit)) return null
        if (fraction.length > 2) return null
        if (whole.contains('.') && !whole.matches(Regex("""^\d{1,3}(\.\d{3})+$"""))) return null
        val reais = digits.toLongOrNull() ?: return null
        val cents = fraction.padEnd(2, '0').ifEmpty { "00" }.toLong()
        return (reais * 100 + cents).takeIf { it in 0..MAX_MINOR }
    }

    /** Parses a decimal like "112,5" or "112.5" (a single separator) and positive. */
    fun parseDecimal(text: String): Double? {
        val cleaned = text.trim().replace(" ", "")
        if (cleaned.isEmpty() || cleaned.count { it == ',' || it == '.' } > 1) return null
        return cleaned.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it.isFinite() }
    }

    fun parseCount(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in 0..MAX_COUNT }

    /** "R$ 1.250.000", or "R$ 1.250.000,50" when there are centavos. */
    fun formatMoney(money: Money): String {
        val symbol = if (money.currency == Money.BRL) "R$" else money.currency
        return "$symbol ${formatAmount(money.amountMinor)}"
    }

    /** The amount without currency, as typed into a form: "1.250.000" or "1.250.000,50". */
    fun formatAmount(amountMinor: Long): String {
        val reais = amountMinor / 100
        val cents = amountMinor % 100
        val grouped = groupThousands(reais)
        return if (cents == 0L) grouped else "$grouped,${cents.toString().padStart(2, '0')}"
    }

    /** "112" or "112,5". */
    fun formatDecimal(value: Double): String {
        val rounded = kotlin.math.round(value * 100) / 100
        val whole = rounded.toLong()
        val fraction = kotlin.math.round((rounded - whole) * 100).toInt()
        return when {
            fraction == 0 -> groupThousands(whole)
            fraction % 10 == 0 -> "${groupThousands(whole)},${fraction / 10}"
            else -> "${groupThousands(whole)},${fraction.toString().padStart(2, '0')}"
        }
    }

    private fun groupThousands(value: Long): String =
        value
            .toString()
            .reversed()
            .chunked(3)
            .joinToString(".")
            .reversed()

    const val MAX_COUNT = 99
}
