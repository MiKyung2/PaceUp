package com.paceup.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.paceup.core.database.entity.PlanDayEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {
    @Query("SELECT * FROM plan_day ORDER BY date")
    fun observeAll(): Flow<List<PlanDayEntity>>

    /** 월 보기용: [start]~[end] (ISO 날짜는 사전식 정렬이 곧 시간순). */
    @Query("SELECT * FROM plan_day WHERE date BETWEEN :start AND :end ORDER BY date")
    fun observeBetween(start: String, end: String): Flow<List<PlanDayEntity>>

    @Query("SELECT * FROM plan_day WHERE date = :date")
    suspend fun getByDate(date: String): PlanDayEntity?

    @Query("SELECT date FROM plan_day")
    suspend fun allDates(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(day: PlanDayEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(days: List<PlanDayEntity>)

    @Query("DELETE FROM plan_day WHERE date = :date")
    suspend fun deleteByDate(date: String)
}
