package com.gusgol.homing.core.domain.listing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BrNumbersTest {
    @Test
    fun parsesPtBrMoneyToCentavos() {
        assertEquals(125_000_000L, BrNumbers.parseMoney("1.250.000"))
        assertEquals(125_000_050L, BrNumbers.parseMoney("R$ 1.250.000,50"))
        assertEquals(85_000L, BrNumbers.parseMoney("850"))
        assertEquals(85_050L, BrNumbers.parseMoney("850,5"))
    }

    @Test
    fun rejectsAmbiguousOrInvalidMoney() {
        listOf("", "abc", "12.5", "1.25.000", "850,123", "-5").forEach { assertNull(BrNumbers.parseMoney(it), it) }
    }

    @Test
    fun parsesAreasAndCounts() {
        assertEquals(112.5, BrNumbers.parseDecimal("112,5"))
        assertEquals(112.5, BrNumbers.parseDecimal("112.5"))
        assertNull(BrNumbers.parseDecimal("1.112,5"))
        assertNull(BrNumbers.parseDecimal("0"))
        assertEquals(3, BrNumbers.parseCount(" 3 "))
        assertNull(BrNumbers.parseCount("100"))
        assertNull(BrNumbers.parseCount("-1"))
    }

    @Test
    fun formatsLikeTheDesignSpec() {
        assertEquals("R$ 1.250.000", BrNumbers.formatMoney(Money(125_000_000)))
        assertEquals("R$ 850,50", BrNumbers.formatMoney(Money(85_050)))
        assertEquals("112", BrNumbers.formatDecimal(112.0))
        assertEquals("112,5", BrNumbers.formatDecimal(112.5))
        assertEquals("1.200,25", BrNumbers.formatDecimal(1200.25))
    }

    @Test
    fun formattedAmountsParseBack() {
        listOf(0L, 5L, 85_050L, 125_000_000L).forEach {
            assertEquals(it, BrNumbers.parseMoney(BrNumbers.formatAmount(it)))
        }
    }
}
