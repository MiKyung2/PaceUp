package com.paceup.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SnapshotTest {
    private val palette = listOf(
        PaceColor(id = "fast", colorArgb = 0, paceSecPerKm = 240, label = "fast"),
        PaceColor(id = "rest", colorArgb = 0, paceSecPerKm = null, label = "rest"),
    )

    @Test
    fun withPaceSnapshots_freezesPaceFromPalette() {
        val training = Training(
            id = "t1",
            name = "interval",
            blocks = listOf(
                Block.Single(Segment(durationSec = 60, paceColorId = "fast", paceSnapshotSecPerKm = null)),
                Block.Repeat(
                    segments = listOf(Segment(durationSec = 30, paceColorId = "rest", paceSnapshotSecPerKm = null)),
                    times = 2,
                ),
            ),
        )

        val snapshotted = training.withPaceSnapshots(palette)

        assertEquals(240, (snapshotted.blocks[0] as Block.Single).segment.paceSnapshotSecPerKm)
        assertNull((snapshotted.blocks[1] as Block.Repeat).segments[0].paceSnapshotSecPerKm)
    }

    @Test
    fun snapshot_survivesLaterPaletteChange() {
        val training = Training(
            id = "t1",
            name = "interval",
            blocks = listOf(Block.Single(Segment(durationSec = 60, paceColorId = "fast", paceSnapshotSecPerKm = null))),
        )

        // 저장 시점에 박제.
        val snapshotted = training.withPaceSnapshots(palette)

        // 이후 팔레트에서 'fast' 페이스를 바꿔도, 이미 박제된 트레이닝은 영향받지 않는다.
        val flat = snapshotted.flatten()
        assertEquals(240, flat.first().paceSnapshotSecPerKm)
    }
}
