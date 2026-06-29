package com.paceup.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WorkoutImportTest {

    private val palette = listOf(
        PaceColor(id = "easy", colorArgb = 0xFF4CAF50.toInt(), paceSecPerKm = 360, label = "이지"),
        PaceColor(id = "interval", colorArgb = 0xFFF44336.toInt(), paceSecPerKm = 210, label = "인터벌"),
        PaceColor(id = "rest", colorArgb = 0xFF9E9E9E.toInt(), paceSecPerKm = null, label = "쉼"),
    )

    @Test
    fun csv_skipsHeaderAndBom_keepsLineNumbers() {
        val csv = "﻿date,training,workout\n" +
            "2026-07-01,인터벌8,이지 10:00; (인터벌 1:00 + 쉼 2:00) x8\n" +
            "\n" +
            "2026-07-02,휴식,쉼 30:00\n"

        val rows = WorkoutImport.readCsv(csv)

        assertEquals(2, rows.size)
        assertEquals(2, rows[0].line) // 헤더 다음 원본 2번째 줄
        assertEquals("2026-07-01", rows[0].date)
        assertEquals("인터벌8", rows[0].trainingName)
        assertEquals("이지 10:00; (인터벌 1:00 + 쉼 2:00) x8", rows[0].workoutDsl)
        assertEquals(4, rows[1].line) // 빈 줄 건너뛰어도 원본 줄번호 유지
        assertEquals("휴식", rows[1].trainingName)
    }

    @Test
    fun csv_quotedWorkoutField() {
        val csv = "date,training,workout\n2026-07-03,\"템포런\",\"이지 5:00; 이지 5:00\"\n"
        val rows = WorkoutImport.readCsv(csv)
        assertEquals(1, rows.size)
        assertEquals("템포런", rows[0].trainingName)
        assertEquals("이지 5:00; 이지 5:00", rows[0].workoutDsl)
    }

    @Test
    fun xlsx_readsSharedStrings() {
        val shared = listOf(
            "date", "training", "workout",
            "2026-07-01", "인터벌8", "이지 10:00; (인터벌 1:00 + 쉼 2:00) x8",
        )
        val bytes = buildXlsx(shared)

        val rows = WorkoutImport.readXlsx(bytes)

        assertEquals(1, rows.size) // 헤더 제외
        assertEquals(2, rows[0].line)
        assertEquals("2026-07-01", rows[0].date)
        assertEquals("인터벌8", rows[0].trainingName)
        assertEquals("이지 10:00; (인터벌 1:00 + 쉼 2:00) x8", rows[0].workoutDsl)
    }

    @Test
    fun validate_separatesOkAndErrors() {
        val rows = listOf(
            RawImportRow(2, "2026-07-01", "인터벌8", "이지 10:00; (인터벌 1:00 + 쉼 2:00) x8"),
            RawImportRow(3, "2026/07/02", "휴식", "쉼 30:00"), // 날짜 형식 오류
            RawImportRow(4, "2026-07-03", "템포런", "스프린트 1:00"), // 미지 라벨
            RawImportRow(5, "2026-07-04", "", "쉼 30:00"), // 이름 비어 있음
        )

        val preview = WorkoutImport.validate(rows, palette)

        assertEquals(1, preview.rows.size)
        assertEquals("인터벌8", preview.rows[0].trainingName)
        assertEquals(2, preview.rows[0].blocks.size) // single + repeat

        assertEquals(3, preview.errors.size)
        assertEquals(3, preview.errors[0].line)
        assertTrue(preview.errors[0].reason.contains("날짜"))
        assertTrue(preview.errors[1].reason.contains("스프린트"))
        assertTrue(preview.errors[2].reason.contains("이름"))
    }

    // ---- 테스트용 최소 .xlsx 생성(sharedStrings + sheet1) ----

    private fun buildXlsx(shared: List<String>): ByteArray {
        val sharedXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?><sst>""")
            shared.forEach { append("<si><t>").append(escape(it)).append("</t></si>") }
            append("</sst>")
        }
        // 6개 공유문자열 = 2행 × 3열(A,B,C). 0~2=헤더, 3~5=데이터.
        val sheetXml = """<?xml version="1.0" encoding="UTF-8"?><worksheet><sheetData>""" +
            """<row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c><c r="C1" t="s"><v>2</v></c></row>""" +
            """<row r="2"><c r="A2" t="s"><v>3</v></c><c r="B2" t="s"><v>4</v></c><c r="C2" t="s"><v>5</v></c></row>""" +
            """</sheetData></worksheet>"""

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
            zip.write(sharedXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zip.write(sheetXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    private fun escape(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
