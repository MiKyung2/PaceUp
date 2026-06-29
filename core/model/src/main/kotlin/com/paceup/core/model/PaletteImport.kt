package com.paceup.core.model

import java.util.UUID

/** 팔레트 import 결과: 성공 슬롯 + 행 오류. */
data class PaletteImportResult(val colors: List<PaceColor>, val errors: List<ImportError>)

/**
 * 팔레트 import 순수 로직. `라벨, 페이스(mm:ss), 색(#RRGGBB)` 한 줄 = 한 슬롯.
 * 페이스 칸이 비었거나 `-`/`쉼` 이면 쉼 슬롯(pace=null). 색은 `#RRGGBB` 또는 `#AARRGGBB`.
 */
object PaletteImport {

    private val HEADER_KEYS = setOf("label", "라벨", "이름", "name")
    private val REST_KEYS = setOf("", "-", "—", "쉼", "rest")

    fun parse(bytes: ByteArray): PaletteImportResult {
        val colors = mutableListOf<PaceColor>()
        val errors = mutableListOf<ImportError>()
        var headerSkipped = false

        for (r in TabularImport.read(bytes)) {
            val label = r.cells.getOrElse(0) { "" }
            val paceText = r.cells.getOrElse(1) { "" }
            val colorText = r.cells.getOrElse(2) { "" }
            if (label.isEmpty() && paceText.isEmpty() && colorText.isEmpty()) continue
            if (!headerSkipped && label.lowercase() in HEADER_KEYS) {
                headerSkipped = true
                continue
            }
            headerSkipped = true

            if (label.isEmpty()) {
                errors += ImportError(r.line, "라벨이 비어 있음")
                continue
            }
            val isRest = paceText.lowercase() in REST_KEYS
            val pace: Int? = if (isRest) null else parseMmSs(paceText)
            if (!isRest && pace == null) {
                errors += ImportError(r.line, "페이스 형식 오류: \"$paceText\" (mm:ss 또는 빈칸=쉼)")
                continue
            }
            val argb = parseColor(colorText)
            if (argb == null) {
                errors += ImportError(r.line, "색 형식 오류: \"$colorText\" (#RRGGBB)")
                continue
            }
            colors += PaceColor(
                id = UUID.randomUUID().toString(),
                colorArgb = argb,
                paceSecPerKm = pace,
                label = label,
            )
        }
        return PaletteImportResult(colors, errors)
    }

    /** `#RRGGBB` / `RRGGBB` / `#AARRGGBB` → ARGB Int. 실패 시 null. */
    private fun parseColor(text: String): Int? {
        val hex = text.trim().removePrefix("#")
        return when (hex.length) {
            6 -> runCatching { (0xFF000000L or hex.toLong(16)).toInt() }.getOrNull()
            8 -> runCatching { hex.toLong(16).toInt() }.getOrNull()
            else -> null
        }
    }
}
