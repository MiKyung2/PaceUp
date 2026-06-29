package com.paceup.feature.training

import com.paceup.core.model.Block
import com.paceup.core.model.PaceColor
import com.paceup.core.model.Segment
import com.paceup.core.model.Training
import java.util.UUID

/**
 * 빌더 편집용 모델. 도메인 모델([Segment]/[Block])과 달리 **안정적 UI 키**(`key`)를
 * 가져 리스트 재정렬·부분 갱신·삭제 시 Compose 가 항목을 추적할 수 있게 한다.
 * 페이스 스냅샷은 저장 시 리포지토리가 채우므로 여기서는 다루지 않는다.
 */
data class SegmentDraft(
    val key: String = UUID.randomUUID().toString(),
    val durationSec: Int,
    val paceColorId: String,
)

sealed interface BlockDraft {
    val key: String

    data class Single(
        override val key: String = UUID.randomUUID().toString(),
        val segment: SegmentDraft,
    ) : BlockDraft

    data class Repeat(
        override val key: String = UUID.randomUUID().toString(),
        val segments: List<SegmentDraft>,
        val times: Int,
    ) : BlockDraft
}

/** 타임라인 미리보기용 색 조각(반복 펼침 결과). */
data class TimelineSlice(val durationSec: Int, val colorArgb: Int)

private fun SegmentDraft.toDomain(): Segment =
    Segment(durationSec = durationSec, paceColorId = paceColorId, paceSnapshotSecPerKm = null)

private fun Segment.toDraft(): SegmentDraft =
    SegmentDraft(durationSec = durationSec, paceColorId = paceColorId)

fun List<BlockDraft>.toDomainBlocks(): List<Block> = map { draft ->
    when (draft) {
        is BlockDraft.Single -> Block.Single(draft.segment.toDomain())
        is BlockDraft.Repeat -> Block.Repeat(draft.segments.map { it.toDomain() }, draft.times)
    }
}

fun Training.toBlockDrafts(): List<BlockDraft> = blocks.map { block ->
    when (block) {
        is Block.Single -> BlockDraft.Single(segment = block.segment.toDraft())
        is Block.Repeat -> BlockDraft.Repeat(segments = block.segments.map { it.toDraft() }, times = block.times)
    }
}

/** 반복 블록을 펼쳐 시간 순서대로 색 조각을 만든다(타임라인 미리보기용). */
fun List<BlockDraft>.toTimelineSlices(palette: List<PaceColor>): List<TimelineSlice> {
    val colorById = palette.associateBy { it.id }
    val fallbackArgb = 0xFF9E9E9E.toInt()
    val slices = mutableListOf<TimelineSlice>()
    forEach { block ->
        val expanded = when (block) {
            is BlockDraft.Single -> listOf(block.segment)
            is BlockDraft.Repeat -> List(block.times) { block.segments }.flatten()
        }
        expanded.forEach { segment ->
            slices += TimelineSlice(
                durationSec = segment.durationSec,
                colorArgb = colorById[segment.paceColorId]?.colorArgb ?: fallbackArgb,
            )
        }
    }
    return slices
}

fun List<BlockDraft>.totalDurationSec(): Int = sumOf { block ->
    when (block) {
        is BlockDraft.Single -> block.segment.durationSec
        is BlockDraft.Repeat -> block.segments.sumOf { it.durationSec } * block.times
    }
}
