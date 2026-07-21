package com.paceup.core.database

import com.paceup.core.database.entity.BlockKind
import com.paceup.core.database.entity.BlockWithSegments
import com.paceup.core.database.entity.PaceColorEntity
import com.paceup.core.database.entity.PlanDayEntity
import com.paceup.core.database.entity.SegmentEntity
import com.paceup.core.database.entity.TrainingRunHistoryEntity
import com.paceup.core.database.entity.TrainingWithBlocks
import com.paceup.core.model.Block
import com.paceup.core.model.PaceColor
import com.paceup.core.model.PlanDay
import com.paceup.core.model.PlanStatus
import com.paceup.core.model.Segment
import com.paceup.core.model.Training
import com.paceup.core.model.TrainingRunHistory

internal fun PaceColorEntity.toDomain(): PaceColor =
    PaceColor(id = id, colorArgb = colorArgb, paceSecPerKm = paceSecPerKm, label = label)

internal fun PaceColor.toEntity(position: Int): PaceColorEntity =
    PaceColorEntity(
        id = id,
        position = position,
        colorArgb = colorArgb,
        paceSecPerKm = paceSecPerKm,
        label = label,
    )

internal fun SegmentEntity.toDomain(): Segment =
    Segment(
        durationSec = durationSec,
        paceColorId = paceColorId,
        paceSnapshotSecPerKm = paceSnapshotSecPerKm,
    )

internal fun BlockWithSegments.toDomain(): Block {
    // @Relation 은 순서를 보장하지 않으므로 position 으로 정렬해 복원한다.
    val orderedSegments = segments.sortedBy { it.position }.map { it.toDomain() }
    return if (block.kind == BlockKind.REPEAT) {
        Block.Repeat(segments = orderedSegments, times = block.times)
    } else {
        Block.Single(segment = orderedSegments.first())
    }
}

internal fun TrainingWithBlocks.toDomain(): Training =
    Training(
        id = training.id,
        name = training.name,
        blocks = blocks.sortedBy { it.block.position }.map { it.toDomain() },
    )

internal fun PlanDayEntity.toDomain(): PlanDay =
    PlanDay(
        date = date,
        trainingId = trainingId,
        status = runCatching { PlanStatus.valueOf(status) }.getOrDefault(PlanStatus.PLANNED),
        completedPercent = completedPercent,
        actualSec = actualSec,
        completedAt = completedAt,
    )

internal fun PlanDay.toEntity(): PlanDayEntity =
    PlanDayEntity(
        date = date,
        trainingId = trainingId,
        status = status.name,
        completedPercent = completedPercent,
        actualSec = actualSec,
        completedAt = completedAt,
    )

internal fun TrainingRunHistoryEntity.toDomain(): TrainingRunHistory =
    TrainingRunHistory(
        id = id,
        trainingId = trainingId,
        trainingName = trainingName,
        completedAt = completedAt,
        totalSec = totalSec,
        elapsedSec = elapsedSec,
        completedPercent = completedPercent,
        skippedSegmentNumbers = skippedSegmentNumbers
            .split(",")
            .mapNotNull { it.toIntOrNull() },
    )
