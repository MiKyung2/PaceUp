package com.paceup.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TrainingTest {
    @Test
    fun flatten_expandsRepeatBlocks() {
        val warmup = Segment(durationSec = 300, paceColorId = "warm", paceSnapshotSecPerKm = 360)
        val fast = Segment(durationSec = 60, paceColorId = "fast", paceSnapshotSecPerKm = 240)
        val recover = Segment(durationSec = 90, paceColorId = "recover", paceSnapshotSecPerKm = 420)

        val training = Training(
            id = "t1",
            name = "interval",
            blocks = listOf(
                Block.Single(warmup),
                Block.Repeat(segments = listOf(fast, recover), times = 3),
            ),
        )

        val flat = training.flatten()

        assertEquals(7, flat.size)
        assertEquals(warmup, flat.first())
        assertEquals(fast, flat[1])
        assertEquals(recover, flat[2])
    }
}
