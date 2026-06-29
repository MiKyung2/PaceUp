package com.paceup.core.model

/**
 * 엑셀/CSV import 의 "워크아웃 DSL" 한 줄을 [Block] 목록으로 파싱한다.
 *
 * 문법(하루 한 줄):
 * - 블록 구분: `;`
 * - 단일 블록: `<라벨> <mm:ss>`           예) `이지 10:00`
 * - 반복 블록: `(<구간> + <구간> + …) xN`   예) `(인터벌 1:00 + 쉼 2:00) x8`  (`x`/`×`/대문자 허용)
 * - 라벨은 전역 팔레트 라벨을 정확히 참조한다. 없으면 실패(임의 생성·매핑하지 않음).
 *
 * 페이스 스냅샷은 저장 시 리포지토리가 채우므로 여기서는 `null` 로 둔다.
 */
object WorkoutDsl {

    fun parse(dsl: String, palette: List<PaceColor>): WorkoutParseResult {
        val byLabel = palette.associateBy { it.label.trim() }
        val blockTokens = dsl.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        if (blockTokens.isEmpty()) return WorkoutParseResult.Failure("빈 워크아웃")

        val blocks = mutableListOf<Block>()
        for (token in blockTokens) {
            val block = if (token.startsWith("(")) {
                parseRepeat(token, byLabel)
            } else {
                parseSingle(token, byLabel)
            }
            when (block) {
                is BlockOutcome.Ok -> blocks += block.block
                is BlockOutcome.Error -> return WorkoutParseResult.Failure(block.reason)
            }
        }
        return WorkoutParseResult.Success(blocks)
    }

    private fun parseSingle(token: String, byLabel: Map<String, PaceColor>): BlockOutcome =
        when (val seg = parseSegment(token, byLabel)) {
            is SegOutcome.Ok -> BlockOutcome.Ok(Block.Single(seg.segment))
            is SegOutcome.Error -> BlockOutcome.Error(seg.reason)
        }

    private fun parseRepeat(token: String, byLabel: Map<String, PaceColor>): BlockOutcome {
        val close = token.indexOf(')')
        if (close < 0) return BlockOutcome.Error("괄호가 닫히지 않음: \"$token\"")
        val inner = token.substring(1, close)
        val times = parseTimes(token.substring(close + 1))
            ?: return BlockOutcome.Error("반복 횟수 형식 오류: \"$token\" (예: x8)")

        val segTokens = inner.split("+").map { it.trim() }.filter { it.isNotEmpty() }
        if (segTokens.isEmpty()) return BlockOutcome.Error("반복 블록에 구간이 없음: \"$token\"")

        val segments = mutableListOf<Segment>()
        for (st in segTokens) {
            when (val seg = parseSegment(st, byLabel)) {
                is SegOutcome.Ok -> segments += seg.segment
                is SegOutcome.Error -> return BlockOutcome.Error(seg.reason)
            }
        }
        return BlockOutcome.Ok(Block.Repeat(segments = segments, times = times))
    }

    /** `<라벨> <mm:ss>` 한 구간. 라벨은 공백을 포함할 수 있어 마지막 토큰을 시간으로 본다. */
    private fun parseSegment(token: String, byLabel: Map<String, PaceColor>): SegOutcome {
        val parts = token.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.size < 2) return SegOutcome.Error("형식 오류(라벨 시간 필요): \"$token\"")
        val timeStr = parts.last()
        val label = parts.dropLast(1).joinToString(" ")
        val seconds = parseMmSs(timeStr) ?: return SegOutcome.Error("시간 형식 오류: \"$timeStr\" (mm:ss)")
        val color = byLabel[label] ?: return SegOutcome.Error("팔레트에 없는 페이스: \"$label\"")
        return SegOutcome.Ok(
            Segment(durationSec = seconds, paceColorId = color.id, paceSnapshotSecPerKm = null),
        )
    }

    /** `x8` / `×8` / `X 8` 등에서 반복 횟수를 뽑는다. */
    private fun parseTimes(raw: String): Int? {
        val cleaned = raw.trim()
            .removePrefix("x").removePrefix("X").removePrefix("×")
            .trim()
        val n = cleaned.toIntOrNull() ?: return null
        return if (n >= 1) n else null
    }

    private sealed interface SegOutcome {
        data class Ok(val segment: Segment) : SegOutcome
        data class Error(val reason: String) : SegOutcome
    }

    private sealed interface BlockOutcome {
        data class Ok(val block: Block) : BlockOutcome
        data class Error(val reason: String) : BlockOutcome
    }
}

/** 워크아웃 DSL 파싱 결과. 실패 시 사람이 읽을 사유를 담는다(행 단위 오류 리포트용). */
sealed interface WorkoutParseResult {
    data class Success(val blocks: List<Block>) : WorkoutParseResult
    data class Failure(val reason: String) : WorkoutParseResult
}
