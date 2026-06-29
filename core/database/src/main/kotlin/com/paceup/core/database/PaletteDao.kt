package com.paceup.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.paceup.core.database.entity.PaceColorEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PaletteDao {
    @Query("SELECT * FROM pace_color ORDER BY position")
    fun observeAll(): Flow<List<PaceColorEntity>>

    @Query("SELECT * FROM pace_color ORDER BY position")
    suspend fun getAll(): List<PaceColorEntity>

    @Query("SELECT COUNT(*) FROM pace_color")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(colors: List<PaceColorEntity>)

    @Query("DELETE FROM pace_color")
    suspend fun deleteAll()

    /** 슬롯 수가 적어 통째 교체가 단순·안전(순서 = position). */
    @Transaction
    suspend fun replaceAll(colors: List<PaceColorEntity>) {
        deleteAll()
        insertAll(colors)
    }
}
