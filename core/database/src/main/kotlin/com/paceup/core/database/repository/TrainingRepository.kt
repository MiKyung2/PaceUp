package com.paceup.core.database.repository

import com.paceup.core.database.PaletteDao
import com.paceup.core.database.TrainingDao
import com.paceup.core.database.entity.BlockEntity
import com.paceup.core.database.entity.BlockKind
import com.paceup.core.database.entity.SegmentEntity
import com.paceup.core.database.entity.TrainingBundleEntity
import com.paceup.core.database.entity.TrainingBundleItemEntity
import com.paceup.core.database.entity.TrainingEntity
import com.paceup.core.database.entity.TrainingRunHistoryEntity
import com.paceup.core.database.toDomain
import com.paceup.core.model.Block
import com.paceup.core.model.Segment
import com.paceup.core.model.Training
import com.paceup.core.model.TrainingBundle
import com.paceup.core.model.TrainingRunHistory
import com.paceup.core.model.withPaceSnapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrainingRepository @Inject constructor(
    private val trainingDao: TrainingDao,
    private val paletteDao: PaletteDao,
) {
    fun observeLibrary(): Flow<List<Training>> =
        trainingDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    fun observeBundles(): Flow<List<TrainingBundle>> =
        combine(
            trainingDao.observeBundles(),
            trainingDao.observeBundleItems(),
            observeLibrary(),
        ) { bundles, items, trainings ->
            val trainingById = trainings.associateBy { it.id }
            val itemsByBundle = items.groupBy { it.bundleId }
            bundles.map { bundle ->
                TrainingBundle(
                    id = bundle.id,
                    name = bundle.name,
                    trainings = itemsByBundle[bundle.id].orEmpty()
                        .sortedBy { it.position }
                        .mapNotNull { trainingById[it.trainingId] },
                )
            }
        }

    fun observeRunHistory(): Flow<List<TrainingRunHistory>> =
        trainingDao.observeRunHistory().map { rows -> rows.map { it.toDomain() } }

    suspend fun load(id: String): Training? = trainingDao.getById(id)?.toDomain()

    /** 일회성 전체 조회(import 시 이름으로 기존 트레이닝 찾기용). */
    suspend fun getAllOnce(): List<Training> = trainingDao.getAllOnce().map { it.toDomain() }

    /**
     * 저장 시 현재 팔레트로 각 구간의 페이스를 스냅샷 박제한다(PRD F1.3).
     * 새 트레이닝이면 id 를 생성한다. 반환값은 확정된 id.
     */
    suspend fun save(training: Training): String {
        val palette = paletteDao.getAll().map { it.toDomain() }
        val id = training.id.ifBlank { UUID.randomUUID().toString() }
        val snapshotted = training.copy(id = id).withPaceSnapshots(palette)
        persist(snapshotted)
        return id
    }

    /**
     * 기존 트레이닝을 복제한다. 이미 박제된 스냅샷을 그대로 옮겨 원본 의미를 보존한다
     * (현재 팔레트로 재해석하지 않음).
     */
    suspend fun duplicate(id: String): String? {
        val original = load(id) ?: return null
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            name = "${original.name} 사본",
        )
        persist(copy)
        return copy.id
    }

    suspend fun delete(id: String) = trainingDao.deleteTrainingAndRefs(id)

    suspend fun deleteSelected(ids: Set<String>) {
        if (ids.isNotEmpty()) trainingDao.deleteTrainingsAndRefs(ids.toList())
    }

    suspend fun deleteAllTrainings() = trainingDao.deleteAllTrainingsAndRefs()

    suspend fun saveBundle(name: String, trainingIds: List<String>): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        trainingDao.replaceBundle(
            TrainingBundleEntity(id = id, name = name, createdAt = now, updatedAt = now),
            trainingIds.distinct().mapIndexed { index, trainingId ->
                TrainingBundleItemEntity(bundleId = id, trainingId = trainingId, position = index)
            },
        )
        return id
    }

    suspend fun deleteBundle(id: String) = trainingDao.deleteBundleById(id)

    suspend fun recordRunHistory(
        trainingId: String,
        trainingName: String,
        totalSec: Int,
        elapsedSec: Int,
        skippedSegmentNumbers: List<Int>,
        completedAt: Long = System.currentTimeMillis(),
    ) {
        val percent = if (totalSec > 0) elapsedSec * 100 / totalSec else 0
        trainingDao.insertRunHistory(
            TrainingRunHistoryEntity(
                id = UUID.randomUUID().toString(),
                trainingId = trainingId,
                trainingName = trainingName,
                completedAt = completedAt,
                totalSec = totalSec,
                elapsedSec = elapsedSec,
                completedPercent = percent.coerceIn(0, 100),
                skippedSegmentNumbers = skippedSegmentNumbers.joinToString(","),
            ),
        )
    }

    private suspend fun persist(training: Training) {
        val now = System.currentTimeMillis()
        val entities = training.toEntities(now)
        trainingDao.upsertTraining(entities.training, entities.blocks, entities.segments)
    }
}

private class TrainingEntities(
    val training: TrainingEntity,
    val blocks: List<BlockEntity>,
    val segments: List<SegmentEntity>,
)

/** 도메인 트레이닝을 평면 엔티티 그래프로 변환(블록·구간 id 는 영속 시점에 생성). */
private fun Training.toEntities(now: Long): TrainingEntities {
    val blockEntities = mutableListOf<BlockEntity>()
    val segmentEntities = mutableListOf<SegmentEntity>()

    blocks.forEachIndexed { blockIndex, block ->
        val blockId = UUID.randomUUID().toString()
        val kind: String
        val times: Int
        val segments: List<Segment>
        when (block) {
            is Block.Single -> {
                kind = BlockKind.SINGLE
                times = 1
                segments = listOf(block.segment)
            }
            is Block.Repeat -> {
                kind = BlockKind.REPEAT
                times = block.times
                segments = block.segments
            }
        }
        blockEntities += BlockEntity(
            id = blockId,
            trainingId = id,
            position = blockIndex,
            kind = kind,
            times = times,
        )
        segments.forEachIndexed { segIndex, segment ->
            segmentEntities += SegmentEntity(
                id = UUID.randomUUID().toString(),
                blockId = blockId,
                position = segIndex,
                durationSec = segment.durationSec,
                paceColorId = segment.paceColorId,
                paceSnapshotSecPerKm = segment.paceSnapshotSecPerKm,
            )
        }
    }

    return TrainingEntities(
        training = TrainingEntity(id = id, name = name, createdAt = now, updatedAt = now),
        blocks = blockEntities,
        segments = segmentEntities,
    )
}
