package com.paceup.core.model

/** 캘린더 한 날의 완주 상태. */
enum class PlanStatus { PLANNED, DONE, PARTIAL }

/**
 * 캘린더의 하루 = 날짜에 배정된 트레이닝 + 완주 기록.
 * GPS 가 없으므로 기록은 예정 훈련 + 완주율/실제 소요시간 수준이다.
 *
 * @param date ISO `yyyy-MM-dd`. 하루 한 개(키).
 * @param trainingId 배정된 트레이닝 id(라이브러리 참조). 삭제되면 상위에서 "삭제됨" 처리.
 */
data class PlanDay(
    val date: String,
    val trainingId: String,
    val status: PlanStatus = PlanStatus.PLANNED,
    val completedPercent: Int = 0,
    val actualSec: Int = 0,
    val completedAt: Long? = null,
)
