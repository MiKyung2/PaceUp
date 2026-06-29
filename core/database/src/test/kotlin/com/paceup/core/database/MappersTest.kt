package com.paceup.core.database

import com.paceup.core.database.entity.BlockEntity
import com.paceup.core.database.entity.BlockKind
import com.paceup.core.database.entity.BlockWithSegments
import com.paceup.core.database.entity.SegmentEntity
import com.paceup.core.database.entity.TrainingEntity
import com.paceup.core.database.entity.TrainingWithBlocks
import com.paceup.core.model.Block
import org.junit.Assert.assertEquals
import org.junit.Test

class MappersTest {
    @Test
    fun toDomain_sortsBlocksAndSegmentsByPosition_andRestoresBlockKind() {
        // @Relation 이 뒤섞어 돌려줘도 position 으로 복원되는지 검증.
        val graph = TrainingWithBlocks(
            training = TrainingEntity(id = "t1", name = "interval", createdAt = 0, updatedAt = 0),
            blocks = listOf(
                BlockWithSegments(
                    block = BlockEntity(id = "b2", trainingId = "t1", position = 1, kind = BlockKind.REPEAT, times = 3),
                    segments = listOf(
                        SegmentEntity("s-rec", "b2", position = 1, durationSec = 90, paceColorId = "rest", paceSnapshotSecPerKm = 420),
                        SegmentEntity("s-fast", "b2", position = 0, durationSec = 60, paceColorId = "fast", paceSnapshotSecPerKm = 240),
                    ),
                ),
                BlockWithSegments(
                    block = BlockEntity(id = "b1", trainingId = "t1", position = 0, kind = BlockKind.SINGLE, times = 1),
                    segments = listOf(
                        SegmentEntity("s-warm", "b1", position = 0, durationSec = 300, paceColorId = "warm", paceSnapshotSecPerKm = 360),
                    ),
                ),
            ),
        )

        val training = graph.toDomain()

        // 블록 순서: position 0(Single) → 1(Repeat)
        val first = training.blocks[0]
        val second = training.blocks[1]
        assertEquals(true, first is Block.Single)
        assertEquals(true, second is Block.Repeat)

        // 반복 블록의 구간도 position 으로 정렬(fast → recover)
        val repeat = second as Block.Repeat
        assertEquals(3, repeat.times)
        assertEquals("fast", repeat.segments[0].paceColorId)
        assertEquals("rest", repeat.segments[1].paceColorId)

        // 평탄화 검증: warmup + (fast, rest) × 3 = 7
        assertEquals(7, training.flatten().size)
    }
}
