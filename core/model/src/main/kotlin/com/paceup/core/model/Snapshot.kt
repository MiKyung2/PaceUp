package com.paceup.core.model

/**
 * 저장 시점의 팔레트 페이스 값을 각 구간에 박제(스냅샷)한다(PRD F1.3).
 *
 * 트레이닝은 팔레트를 색 id 로 **참조**하지만, 저장 순간의 `paceSecPerKm` 를
 * `paceSnapshotSecPerKm` 에 함께 굳혀 둔다. 이후 팔레트의 페이스를 바꿔도
 * 이미 저장된 트레이닝이 의도했던 페이스 의미는 보존된다.
 */
fun Training.withPaceSnapshots(palette: List<PaceColor>): Training {
    val paceByColorId: Map<String, Int?> = palette.associate { it.id to it.paceSecPerKm }
    fun Segment.snapshot(): Segment = copy(paceSnapshotSecPerKm = paceByColorId[paceColorId])
    return copy(
        blocks = blocks.map { block ->
            when (block) {
                is Block.Single -> Block.Single(block.segment.snapshot())
                is Block.Repeat -> Block.Repeat(block.segments.map { it.snapshot() }, block.times)
            }
        },
    )
}
