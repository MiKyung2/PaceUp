package com.paceup.core.model

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/** 한 줄(원본 행 번호 + 셀들). 헤더 스킵·컬럼 의미부여는 상위 importer 담당. */
data class RawRow(val line: Int, val cells: List<String>)

/**
 * CSV / .xlsx 를 컬럼 무관하게 행+셀 목록으로 읽는 저수준 리더.
 * 훈련 플랜([WorkoutImport])·팔레트([PaletteImport]) import 가 공유한다.
 * 외부 라이브러리 없이 java.util.zip + javax.xml(DOM)만 사용.
 */
object TabularImport {

    /** 매직바이트(zip `PK`)로 .xlsx/CSV 자동 판별. */
    fun read(bytes: ByteArray): List<RawRow> =
        if (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            readXlsx(bytes)
        } else {
            readCsv(bytes.toString(Charsets.UTF_8))
        }

    fun readCsv(text: String): List<RawRow> {
        val lines = text.split("\r\n", "\n", "\r")
        val result = mutableListOf<RawRow>()
        lines.forEachIndexed { idx, rawLine ->
            val line = if (idx == 0) rawLine.removePrefix("﻿") else rawLine
            if (line.isBlank()) return@forEachIndexed
            result += RawRow(idx + 1, splitCsvLine(line).map { it.trim() })
        }
        return result
    }

    fun readXlsx(bytes: ByteArray): List<RawRow> {
        var sharedXml: ByteArray? = null
        var sheetXml: ByteArray? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    name == "xl/sharedStrings.xml" -> sharedXml = zip.readBytes()
                    sheetXml == null && name.startsWith("xl/worksheets/") && name.endsWith(".xml") ->
                        sheetXml = zip.readBytes()
                }
                entry = zip.nextEntry
            }
        }
        val sheet = sheetXml ?: return emptyList()
        val shared = sharedXml?.let(::parseSharedStrings) ?: emptyList()
        return parseSheet(sheet, shared)
    }

    private fun splitCsvLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                inQuotes -> when {
                    ch == '"' && i + 1 < line.length && line[i + 1] == '"' -> {
                        sb.append('"'); i++
                    }
                    ch == '"' -> inQuotes = false
                    else -> sb.append(ch)
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    fields += sb.toString(); sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        fields += sb.toString()
        return fields
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val doc = parseXml(bytes)
        val siList = doc.getElementsByTagName("si")
        return (0 until siList.length).map { i ->
            val si = siList.item(i) as Element
            val tList = si.getElementsByTagName("t")
            buildString { for (j in 0 until tList.length) append(tList.item(j).textContent) }
        }
    }

    private fun parseSheet(bytes: ByteArray, shared: List<String>): List<RawRow> {
        val doc = parseXml(bytes)
        val rowNodes = doc.getElementsByTagName("row")
        val result = mutableListOf<RawRow>()
        for (i in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(i) as Element
            val rowNum = rowEl.getAttribute("r").toIntOrNull() ?: (i + 1)
            val cellNodes = rowEl.getElementsByTagName("c")
            val byCol = HashMap<Int, String>()
            var maxCol = -1
            for (j in 0 until cellNodes.length) {
                val cell = cellNodes.item(j) as Element
                val col = colIndex(cell.getAttribute("r"))
                if (col < 0) continue
                byCol[col] = cellValue(cell, shared)
                if (col > maxCol) maxCol = col
            }
            if (maxCol < 0) continue
            val cells = (0..maxCol).map { byCol[it]?.trim().orEmpty() }
            if (cells.all { it.isEmpty() }) continue
            result += RawRow(rowNum, cells)
        }
        return result
    }

    private fun cellValue(cell: Element, shared: List<String>): String =
        when (cell.getAttribute("t")) {
            "s" -> firstTagText(cell, "v").trim().toIntOrNull()?.let { shared.getOrNull(it) }.orEmpty()
            "inlineStr" -> {
                val tList = cell.getElementsByTagName("t")
                buildString { for (k in 0 until tList.length) append(tList.item(k).textContent) }
            }
            else -> firstTagText(cell, "v")
        }

    private fun firstTagText(parent: Element, tag: String): String {
        val list = parent.getElementsByTagName(tag)
        return if (list.length > 0) list.item(0).textContent else ""
    }

    /** 셀 참조("B3")의 열 문자 → 0-based 인덱스(A=0, B=1, AA=26…). */
    private fun colIndex(ref: String): Int {
        var idx = 0
        for (c in ref) {
            if (!c.isLetter()) break
            idx = idx * 26 + (c.uppercaseChar() - 'A' + 1)
        }
        return idx - 1
    }

    private fun parseXml(bytes: ByteArray) =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(bytes))
}
