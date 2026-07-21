package com.paceup.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.paceup.core.database.entity.BlockEntity
import com.paceup.core.database.entity.SegmentEntity
import com.paceup.core.database.entity.TrainingBundleEntity
import com.paceup.core.database.entity.TrainingBundleItemEntity
import com.paceup.core.database.entity.TrainingEntity
import com.paceup.core.database.entity.TrainingRunHistoryEntity
import com.paceup.core.database.entity.TrainingWithBlocks
import kotlinx.coroutines.flow.Flow

@Dao
interface TrainingDao {
    @Transaction
    @Query("SELECT * FROM training ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<TrainingWithBlocks>>

    @Transaction
    @Query("SELECT * FROM training WHERE id = :id")
    suspend fun getById(id: String): TrainingWithBlocks?

    @Transaction
    @Query("SELECT * FROM training ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<TrainingWithBlocks>

    @Query("SELECT * FROM training_bundle ORDER BY updatedAt DESC")
    fun observeBundles(): Flow<List<TrainingBundleEntity>>

    @Query("SELECT * FROM training_bundle_item ORDER BY position")
    fun observeBundleItems(): Flow<List<TrainingBundleItemEntity>>

    @Query("SELECT * FROM training_run_history ORDER BY completedAt DESC")
    fun observeRunHistory(): Flow<List<TrainingRunHistoryEntity>>

    @Insert
    suspend fun insertTraining(training: TrainingEntity)

    @Insert
    suspend fun insertBlocks(blocks: List<BlockEntity>)

    @Insert
    suspend fun insertSegments(segments: List<SegmentEntity>)

    @Insert
    suspend fun insertBundle(bundle: TrainingBundleEntity)

    @Insert
    suspend fun insertBundleItems(items: List<TrainingBundleItemEntity>)

    @Insert
    suspend fun insertRunHistory(history: TrainingRunHistoryEntity)

    @Query("DELETE FROM training WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM training")
    suspend fun deleteAllTrainings()

    @Query("DELETE FROM training WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM training_bundle WHERE id = :id")
    suspend fun deleteBundleById(id: String)

    // ---- 트레이닝 삭제 시 묶음 참조 정리 ----
    // training_bundle_item.trainingId 에는 training 으로의 FK 가 없어(묶음 편집 편의상)
    // 트레이닝을 지워도 항목이 고아로 남는다. 삭제는 아래 트랜잭션 경로로만 수행해
    // 묶음 참조를 함께 정리한다. (plan_day 는 의도적으로 유지 — 읽을 때 매핑.)

    @Query("DELETE FROM training_bundle_item WHERE trainingId = :trainingId")
    suspend fun deleteBundleItemsByTraining(trainingId: String)

    @Query("DELETE FROM training_bundle_item WHERE trainingId IN (:trainingIds)")
    suspend fun deleteBundleItemsByTrainings(trainingIds: List<String>)

    @Query("DELETE FROM training_bundle_item")
    suspend fun deleteAllBundleItems()

    @Transaction
    suspend fun deleteTrainingAndRefs(id: String) {
        deleteBundleItemsByTraining(id)
        deleteById(id)
    }

    @Transaction
    suspend fun deleteTrainingsAndRefs(ids: List<String>) {
        deleteBundleItemsByTrainings(ids)
        deleteByIds(ids)
    }

    @Transaction
    suspend fun deleteAllTrainingsAndRefs() {
        deleteAllBundleItems()
        deleteAllTrainings()
    }

    /**
     * 트레이닝 전체를 교체 저장한다. 기존 행을 지우면 FK CASCADE 로 블록·구간이
     * 함께 정리되므로, 부모 → 자식 순서로 다시 삽입한다.
     */
    @Transaction
    suspend fun upsertTraining(
        training: TrainingEntity,
        blocks: List<BlockEntity>,
        segments: List<SegmentEntity>,
    ) {
        deleteById(training.id)
        insertTraining(training)
        insertBlocks(blocks)
        insertSegments(segments)
    }

    @Transaction
    suspend fun replaceBundle(bundle: TrainingBundleEntity, items: List<TrainingBundleItemEntity>) {
        deleteBundleById(bundle.id)
        insertBundle(bundle)
        insertBundleItems(items)
    }
}
