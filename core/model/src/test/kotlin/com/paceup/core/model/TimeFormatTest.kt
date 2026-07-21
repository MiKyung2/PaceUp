package com.paceup.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeFormatTest {
    @Test
    fun formatClock_usesHoursOnlyWhenNeeded() {
        assertEquals("0:30", formatClock(30))
        assertEquals("5:00", formatClock(300))
        assertEquals("1:01:05", formatClock(3665))
    }

    @Test
    fun formatPace_dashesForRest() {
        assertEquals("4:00", formatPace(240))
        assertEquals("—", formatPace(null))
    }

    @Test
    fun parseMmSs_roundTripsAndRejectsBadInput() {
        assertEquals(330, parseMmSs("5:30"))
        assertEquals(90, parseMmSs("1:30"))
        assertEquals(360, parseMmSs("5:60"))
        assertNull(parseMmSs("5"))
        assertNull(parseMmSs("abc"))
    }
}
