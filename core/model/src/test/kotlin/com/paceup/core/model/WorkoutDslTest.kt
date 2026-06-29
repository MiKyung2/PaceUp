package com.paceup.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutDslTest {

    private val palette = listOf(
        PaceColor(id = "easy", colorArgb = 0xFF4CAF50.toInt(), paceSecPerKm = 360, label = "이지"),
        PaceColor(id = "interval", colorArgb = 0xFFF44336.toInt(), paceSecPerKm = 210, label = "인터벌"),
        PaceColor(id = "rest", colorArgb = 0xFF9E9E9E.toInt(), paceSecPerKm = null, label = "쉼"),
        PaceColor(id = "tempo", colorArgb = 0xFFFF9800.toInt(), paceSecPerKm = 270, label = "템포"),
    )

    private fun success(dsl: String): List<Block> {
        val result = WorkoutDsl.parse(dsl, palette)
        assertTrue("expected success but was $result", result is WorkoutParseResult.Success)
        return (result as WorkoutParseResult.Success).blocks
    }

    private fun failure(dsl: String): String {
        val result = WorkoutDsl.parse(dsl, palette)
        assertTrue("expected failure but was $result", result is WorkoutParseResult.Failure)
        return (result as WorkoutParseResult.Failure).reason
    }

    @Test
    fun parses_singleAndRepeatAndSingle() {
        val blocks = success("이지 10:00; (인터벌 1:00 + 쉼 2:00) x8; 이지 5:00")

        assertEquals(3, blocks.size)
        val warmup = blocks[0] as Block.Single
        assertEquals(600, warmup.segment.durationSec)
        assertEquals("easy", warmup.segment.paceColorId)

        val repeat = blocks[1] as Block.Repeat
        assertEquals(8, repeat.times)
        assertEquals(2, repeat.segments.size)
        assertEquals("interval", repeat.segments[0].paceColorId)
        assertEquals(60, repeat.segments[0].durationSec)
        assertEquals("rest", repeat.segments[1].paceColorId)
        assertEquals(120, repeat.segments[1].durationSec)

        val cooldown = blocks[2] as Block.Single
        assertEquals(300, cooldown.segment.durationSec)
    }

    @Test
    fun restDay_singleBlock() {
        val blocks = success("쉼 30:00")
        val single = blocks.single() as Block.Single
        assertEquals(1800, single.segment.durationSec)
        assertEquals("rest", single.segment.paceColorId)
        assertEquals(null, single.segment.paceSnapshotSecPerKm)
    }

    @Test
    fun accepts_multiplicationSignAndUppercaseX() {
        assertEquals(5, (success("(템포 1:00 + 쉼 1:00) ×5").single() as Block.Repeat).times)
        assertEquals(3, (success("(템포 1:00) X3").single() as Block.Repeat).times)
    }

    @Test
    fun unknownLabel_failsWithLabelInReason() {
        val reason = failure("스프린트 1:00")
        assertTrue(reason.contains("스프린트"))
        assertTrue(reason.contains("팔레트"))
    }

    @Test
    fun badTimeFormat_fails() {
        assertTrue(failure("이지 90").contains("시간"))
    }

    @Test
    fun missingRepeatCount_fails() {
        assertTrue(failure("(인터벌 1:00 + 쉼 2:00)").contains("반복"))
    }

    @Test
    fun blankWorkout_fails() {
        assertEquals("빈 워크아웃", failure("   "))
    }
}
