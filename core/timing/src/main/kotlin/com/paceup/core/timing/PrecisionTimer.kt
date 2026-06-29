package com.paceup.core.timing

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * 단조시계(`System.nanoTime()`) 기반 고정밀 타이머.
 *
 * 각 틱의 목표 시각을 **시작시각 + n × 간격**(절대시각 누적)으로 계산하므로,
 * `delay` 자체의 미세 오차가 누적되지 않는다(드리프트 방지). 매 틱마다 현재 시각과
 * 목표 시각의 차이만큼만 대기한다.
 */
class PrecisionTimer {

    /**
     * [intervalNanos] 간격으로 틱 인덱스(0, 1, 2 …)를 방출하는 무한 스트림.
     * 첫 틱(0)은 즉시 방출되고, 이후 틱은 절대 목표시각에 맞춰 정렬된다.
     *
     * 간격을 실시간으로 바꾸려면 수집 측에서 새 간격으로 다시 collect 하면 된다.
     */
    fun ticks(intervalNanos: Long): Flow<Long> = flow {
        require(intervalNanos > 0) { "intervalNanos must be positive: $intervalNanos" }
        val startNanos = System.nanoTime()
        var tick = 0L
        while (true) {
            emit(tick)
            tick++
            val targetNanos = targetNanosForTick(startNanos, intervalNanos, tick)
            val sleepNanos = targetNanos - System.nanoTime()
            if (sleepNanos > 0) {
                delay(sleepNanos / NANOS_PER_MILLI)
            }
        }
    }

    /** 시작 시각 기준 n번째 틱의 목표 절대시각(ns). */
    fun targetNanosForTick(startNanos: Long, intervalNanos: Long, tick: Long): Long =
        startNanos + intervalNanos * tick

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
