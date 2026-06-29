package com.paceup.core.timing

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PrecisionTimerTest {

    private val timer = PrecisionTimer()

    @Test
    fun targetNanos_accumulatesAbsolutely_noDrift() {
        val start = 1_000L
        val interval = 333L
        // n번째 목표 = start + n*interval (이전 틱 오차와 무관)
        assertEquals(1_000L, timer.targetNanosForTick(start, interval, 0))
        assertEquals(1_333L, timer.targetNanosForTick(start, interval, 1))
        assertEquals(1_000L + 333L * 100, timer.targetNanosForTick(start, interval, 100))
    }

    @Test
    fun ticks_emitsSequentialIndices() = runTest {
        val emitted = timer.ticks(intervalNanos = 1_000_000).take(5).toList()
        assertEquals(listOf(0L, 1L, 2L, 3L, 4L), emitted)
    }
}
