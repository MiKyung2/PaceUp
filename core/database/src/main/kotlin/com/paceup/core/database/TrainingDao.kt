package com.paceup.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.paceup.core.database.entity.BlockEntity
import com.paceup.core.database.entity.SegmentEntity
import com.paceup.core.database.entity.TrainingEntity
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

    @Insert
    suspend fun insertTraining(training: TrainingEntity)

    @Insert
    suspend fun insertBlocks(blocks: List<BlockEntity>)

    @Insert
    suspend fun insertSegments(segments: List<SegmentEntity>)

    @Query("DELETE FROM training WHERE id = :id")
    suspend fun deleteById(id: String)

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
}
