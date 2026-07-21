package com.paceup.core.database.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** 블록 종류 식별자(도메인 sealed Block 을 DB 에 평면화할 때 보존). */
object BlockKind {
    const val SINGLE = "SINGLE"
    const val REPEAT = "REPEAT"
}

/** 전역 팔레트 슬롯. `position` 으로 표시 순서 유지, `paceSecPerKm == null` 은 쉼/걷기. */
@Entity(tableName = "pace_color")
data class PaceColorEntity(
    @PrimaryKey val id: String,
    val position: Int,
    val colorArgb: Int,
    val paceSecPerKm: Int?,
    val label: String,
)

@Entity(tableName = "training")
data class TrainingEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "training_bundle")
data class TrainingBundleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "training_bundle_item",
    primaryKeys = ["bundleId", "trainingId"],
    foreignKeys = [
        ForeignKey(
            entity = TrainingBundleEntity::class,
            parentColumns = ["id"],
            childColumns = ["bundleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("bundleId"), Index("trainingId")],
)
data class TrainingBundleItemEntity(
    val bundleId: String,
    val trainingId: String,
    val position: Int,
)

@Entity(tableName = "training_run_history")
data class TrainingRunHistoryEntity(
    @PrimaryKey val id: String,
    val trainingId: String,
    val trainingName: String,
    val completedAt: Long,
    val totalSec: Int,
    val elapsedSec: Int,
    val completedPercent: Int,
    val skippedSegmentNumbers: String,
)

@Entity(
    tableName = "block",
    foreignKeys = [
        ForeignKey(
            entity = TrainingEntity::class,
            parentColumns = ["id"],
            childColumns = ["trainingId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("trainingId")],
)
data class BlockEntity(
    @PrimaryKey val id: String,
    val trainingId: String,
    val position: Int,
    val kind: String,
    /** 반복 횟수. SINGLE 이면 1. */
    val times: Int,
)

@Entity(
    tableName = "segment",
    foreignKeys = [
        ForeignKey(
            entity = BlockEntity::class,
            parentColumns = ["id"],
            childColumns = ["blockId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("blockId")],
)
data class SegmentEntity(
    @PrimaryKey val id: String,
    val blockId: String,
    val position: Int,
    val durationSec: Int,
    val paceColorId: String,
    val paceSnapshotSecPerKm: Int?,
)

/**
 * 캘린더 하루(날짜=PK). 트레이닝 참조 + 완주 기록. 트레이닝과 하드 FK 는 두지 않아
 * (트레이닝 삭제 시 플랜이 조용히 사라지지 않게) 읽을 때 매핑한다.
 */
@Entity(tableName = "plan_day")
data class PlanDayEntity(
    @PrimaryKey val date: String,
    val trainingId: String,
    /** PLANNED / DONE / PARTIAL */
    val status: String,
    val completedPercent: Int,
    val actualSec: Int,
    val completedAt: Long?,
)

/** 블록 + 정렬 전 구간들(매퍼에서 position 으로 정렬). */
data class BlockWithSegments(
    @Embedded val block: BlockEntity,
    @Relation(parentColumn = "id", entityColumn = "blockId")
    val segments: List<SegmentEntity>,
)

/** 트레이닝 + 블록(+구간) 전체 그래프. */
data class TrainingWithBlocks(
    @Embedded val training: TrainingEntity,
    @Relation(
        entity = BlockEntity::class,
        parentColumn = "id",
        entityColumn = "trainingId",
    )
    val blocks: List<BlockWithSegments>,
)
