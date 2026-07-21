package com.paceup.core.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [TrainingRunState.performedSec] 회귀 테스트.
 * 핵심 불변식: 스킵으로 건너뛴 시간은 수행으로 치지 않으므로,
 * 마지막 구간까지 진행(elapsedTotalSec == totalSec)했어도 스킵이 있으면 100%가 아니다.
 * ("성공률 100% + N구간 스킵" 모순 방지.)
 */
class TrainingRunStateTest {

    @Test
    fun `스킵 없이 완주하면 수행시간은 총시간과 같다`() {
        val state = TrainingRunState(totalSec = 600, elapsedTotalSec = 600, skippedSec = 0)
        assertEquals(600, state.performedSec)
    }

    @Test
    fun `마지막 구간을 스킵해 finish 되어도 수행시간은 총시간보다 작다`() {
        // finish() 는 elapsedTotalSec 를 totalSec 로 채우지만 skippedSec 만큼 빠져야 한다.
        val state = TrainingRunState(totalSec = 600, elapsedTotalSec = 600, skippedSec = 120)
        assertEquals(480, state.performedSec)
        assertTrue("스킵이 있으면 100%로 보고되면 안 된다", state.performedSec < state.totalSec)
    }

    @Test
    fun `중도 종료 시 건너뛴 시간을 뺀 실제 수행만 센다`() {
        val state = TrainingRunState(totalSec = 600, elapsedTotalSec = 300, skippedSec = 60)
        assertEquals(240, state.performedSec)
    }

    @Test
    fun `수행시간은 0과 총시간 범위로 클램프된다`() {
        val overflow = TrainingRunState(totalSec = 100, elapsedTotalSec = 100, skippedSec = 200)
        assertEquals(0, overflow.performedSec)
    }
}
