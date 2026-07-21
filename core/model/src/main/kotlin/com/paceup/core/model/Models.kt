package com.paceup.core.model

/** 페이스↔색 매핑 (전역 팔레트 슬롯). */
data class PaceColor(
    val id: String,
    val colorArgb: Int,
    val paceSecPerKm: Int?,
    val label: String,
)

/** 트레이닝 구간 (실행 시 펼쳐지는 최소 단위). */
data class Segment(
    val durationSec: Int,
    val paceColorId: String,
    val paceSnapshotSecPerKm: Int?,
)

/** 블록: 단일 또는 반복. */
sealed interface Block {
    data class Single(val segment: Segment) : Block

    data class Repeat(val segments: List<Segment>, val times: Int) : Block
}

data class Training(
    val id: String,
    val name: String,
    val blocks: List<Block>,
) {
    /** 실행용 평탄화: Repeat 를 times 만큼 펼친다. */
    fun flatten(): List<Segment> =
        blocks.flatMap { block ->
            when (block) {
                is Block.Single -> listOf(block.segment)
                is Block.Repeat -> List(block.times) { block.segments }.flatten()
            }
        }
}

data class TrainingBundle(
    val id: String,
    val name: String,
    val trainings: List<Training>,
)

data class TrainingRunHistory(
    val id: String,
    val trainingId: String,
    val trainingName: String,
    val completedAt: Long,
    val totalSec: Int,
    val elapsedSec: Int,
    val completedPercent: Int,
    val skippedSegmentNumbers: List<Int>,
)
