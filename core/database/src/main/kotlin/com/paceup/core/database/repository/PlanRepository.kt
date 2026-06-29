package com.paceup.core.database.repository

import com.paceup.core.database.PlanDao
import com.paceup.core.database.toDomain
import com.paceup.core.database.toEntity
import com.paceup.core.model.PlanDay
import com.paceup.core.model.PlanStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 캘린더 플랜(날짜→트레이닝 배정 + 완주 기록) 저장소.
 * 트레이닝 생성/조회는 [TrainingRepository], 여기서는 날짜 배정·완주 기록만 다룬다.
 */
@Singleton
class PlanRepository @Inject constructor(
    private val planDao: PlanDao,
) {
    fun observeAll(): Flow<List<PlanDay>> =
        planDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    /** [start]~[end] (ISO `yyyy-MM-dd`) 구간만. 월 보기용. */
    fun observeBetween(start: String, end: String): Flow<List<PlanDay>> =
        planDao.observeBetween(start, end).map { rows -> rows.map { it.toDomain() } }

    suspend fun getDay(date: String): PlanDay? = planDao.getByDate(date)?.toDomain()

    /** 이미 배정된 날짜 집합(import diff 용). */
    suspend fun existingDates(): Set<String> = planDao.allDates().toSet()

    /** 날짜에 트레이닝을 배정한다(기존 배정·완주 기록은 PLANNED 로 초기화). */
    suspend fun assign(date: String, trainingId: String) {
        planDao.upsert(PlanDay(date = date, trainingId = trainingId).toEntity())
    }

    /** 여러 날 일괄 배정(패턴 빌더·import). 겹치는 날짜는 새 배정으로 덮어쓴다. */
    suspend fun assignAll(assignments: List<Pair<String, String>>) {
        planDao.upsertAll(
            assignments.map { (date, trainingId) -> PlanDay(date = date, trainingId = trainingId).toEntity() },
        )
    }

    suspend fun removeDay(date: String) = planDao.deleteByDate(date)

    /** 완주 기록을 남긴다(자동 ✓/부분 %/수동 보정 공용). */
    suspend fun recordCompletion(
        date: String,
        status: PlanStatus,
        completedPercent: Int,
        actualSec: Int,
        completedAt: Long,
    ) {
        val existing = planDao.getByDate(date) ?: return
        planDao.upsert(
            existing.copy(
                status = status.name,
                completedPercent = completedPercent.coerceIn(0, 100),
                actualSec = actualSec,
                completedAt = completedAt,
            ),
        )
    }
}
