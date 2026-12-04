package com.gusgol.homing.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class RelativeTimeTest {
    @Test
    fun picksTheLargestWholeUnit() {
        assertEquals(Elapsed.JustNow, elapsed(30.seconds))
        assertEquals(Elapsed.Minutes(59), elapsed(59.minutes))
        assertEquals(Elapsed.Hours(2), elapsed(2.hours + 10.minutes))
        assertEquals(Elapsed.Days(3), elapsed(3.days + 5.hours))
    }
}
