package com.paceup.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteImportTest {

    @Test
    fun parsesLabelsPaceColor_andRest() {
        val csv = "label,pace,color\n" +
            "조깅,7:30,#43A047\n" +
            "목표,6:00,#1E88E5\n" +
            "쉼,,#9E9E9E\n"

        val result = PaletteImport.parse(csv.toByteArray())

        assertTrue(result.errors.isEmpty())
        assertEquals(3, result.colors.size)
        assertEquals("조깅", result.colors[0].label)
        assertEquals(450, result.colors[0].paceSecPerKm)
        assertEquals(0xFF43A047.toInt(), result.colors[0].colorArgb)
        assertNull("빈 페이스는 쉼", result.colors[2].paceSecPerKm)
    }

    @Test
    fun reportsBadColorAndPace() {
        val csv = "라벨,페이스,색\n" +
            "조깅,7:30,초록\n" +     // 색 오류
            "목표,육분,#1E88E5\n"    // 페이스 오류
        val result = PaletteImport.parse(csv.toByteArray())

        assertEquals(0, result.colors.size)
        assertEquals(2, result.errors.size)
        assertTrue(result.errors[0].reason.contains("색"))
        assertTrue(result.errors[1].reason.contains("페이스"))
    }
}
