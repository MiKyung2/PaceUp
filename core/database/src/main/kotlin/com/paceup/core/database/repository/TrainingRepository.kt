package com.paceup.core.database.repository

import com.paceup.core.database.PaletteDao
import com.paceup.core.database.TrainingDao
import com.paceup.core.database.entity.BlockEntity
import com.paceup.core.database.entity.BlockKind
import com.paceup.core.database.entity.SegmentEntity
import com.paceup.core.database.entity.TrainingEntity
import com.paceup.core.database.toDomain
import com.paceup.core.model.Block
import com.paceup.core.model.Segment
import com.paceup.core.model.Training
import com.paceup.core.model.withPaceSnapshots
import kotlinx.coroutines.flow.Flow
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

    suspend fun delete(id: String) = trainingDao.deleteById(id)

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
