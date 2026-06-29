package com.paceup.core.model

/** 파일에서 읽어낸 가공 전 한 줄(하루). [line]은 오류 리포트용 원본 행 번호. */
data class RawImportRow(
    val line: Int,
    val date: String,
    val trainingName: String,
    val workoutDsl: String,
)

/** DSL 까지 해석에 성공한 행. 날짜→[trainingName]의 워크아웃([blocks]). */
data class ParsedPlanRow(
    val line: Int,
    val date: String,
    val trainingName: String,
    val blocks: List<Block>,
)

/** 행 단위 import 오류(어느 줄이 왜 실패했는지). */
data class ImportError(val line: Int, val reason: String)

/** 검증 결과: 성공 행 + 오류 행. */
data class ImportPreview(val rows: List<ParsedPlanRow>, val errors: List<ImportError>)

/**
 * 훈련 플랜 import 의 순수 로직: 파일(→[TabularImport]) → `날짜,이름,워크아웃` 행 → DSL 검증.
 * 파일 선택(SAF)·영속(Room)·기존 플랜과의 diff 는 상위 레이어 담당.
 */
object WorkoutImport {

    private val HEADER_KEYS = setOf("date", "날짜")

    fun read(bytes: ByteArray): List<RawImportRow> = mapRows(TabularImport.read(bytes))

    fun readCsv(text: String): List<RawImportRow> = mapRows(TabularImport.readCsv(text))

    fun readXlsx(bytes: ByteArray): List<RawImportRow> = mapRows(TabularImport.readXlsx(bytes))

    /** `날짜, 트레이닝이름, 워크아웃` 으로 매핑하고 헤더(date/날짜) 한 줄을 건너뛴다. */
    private fun mapRows(rows: List<RawRow>): List<RawImportRow> {
        val result = mutableListOf<RawImportRow>()
        var headerSkipped = false
        for (r in rows) {
            val date = r.cells.getOrElse(0) { "" }
            val name = r.cells.getOrElse(1) { "" }
            // 워크아웃은 마지막 컬럼: 따옴표 없이 콤마가 섞여도 복원되도록 나머지를 합친다.
            val workout = if (r.cells.size > 2) r.cells.drop(2).joinToString(",") else ""
            if (date.isEmpty() && name.isEmpty() && workout.isEmpty()) continue
            if (!headerSkipped && date.lowercase() in HEADER_KEYS) {
                headerSkipped = true
                continue
            }
            headerSkipped = true
            result += RawImportRow(r.line, date, name, workout)
        }
        return result
    }

    fun validate(rows: List<RawImportRow>, palette: List<PaceColor>): ImportPreview {
        val ok = mutableListOf<ParsedPlanRow>()
        val errors = mutableListOf<ImportError>()
        for (r in rows) {
            if (!ISO_DATE.matches(r.date)) {
                errors += ImportError(r.line, "날짜 형식 오류: \"${r.date}\" (YYYY-MM-DD)")
                continue
            }
            if (r.trainingName.isBlank()) {
                errors += ImportError(r.line, "트레이닝 이름이 비어 있음")
                continue
            }
            when (val res = WorkoutDsl.parse(r.workoutDsl, palette)) {
                is WorkoutParseResult.Success ->
                    ok += ParsedPlanRow(r.line, r.date, r.trainingName, res.blocks)
                is WorkoutParseResult.Failure ->
                    errors += ImportError(r.line, res.reason)
            }
        }
        return ImportPreview(ok, errors)
    }

    private val ISO_DATE = Regex("""\d{4}-\d{2}-\d{2}""")
}
