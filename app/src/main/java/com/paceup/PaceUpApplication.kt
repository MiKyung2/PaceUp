package com.paceup

import android.app.Application
import com.paceup.core.audio.SoundEngine
import com.paceup.core.audio.SoundType
import com.paceup.core.database.repository.PaletteRepository
import com.paceup.core.database.repository.PlanRepository
import com.paceup.core.database.settings.UserPreferencesRepository
import com.paceup.core.model.PlanStatus
import com.paceup.core.service.RunStatus
import com.paceup.core.service.TrainingEngine
import com.paceup.core.service.TrainingRunState
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class PaceUpApplication : Application() {

    @Inject
    lateinit var paletteRepository: PaletteRepository

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var soundEngine: SoundEngine

    @Inject
    lateinit var trainingEngine: TrainingEngine

    @Inject
    lateinit var planRepository: PlanRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // 첫 실행 시 기본 팔레트 시드(이미 있으면 무시).
        appScope.launch { paletteRepository.ensureSeeded() }

        // 사용자 볼륨 설정을 사운드 엔진에 단일 지점에서 반영(설정 변경 시 자동 갱신).
        appScope.launch {
            preferencesRepository.preferences
                .map { it.metronomeVolume to it.paceCueVolume }
                .distinctUntilChanged()
                .collect { (metronome, paceCue) ->
                    soundEngine.setVolume(SoundType.CLICK, metronome)
                    soundEngine.setVolume(SoundType.PACE_CUE, paceCue)
                }
        }

        // 완주 기록을 화면이 아닌 앱 스코프에서 단일 처리한다.
        // 미니 바 복귀(새 화면 인스턴스)·알림/잠금화면 종료·최소화 중 완주 등
        // 어떤 경로로 끝나도 캘린더 실행(planDate 보유)은 일관되게 기록된다.
        appScope.launch { observeTrainingCompletion() }
    }

    /**
     * 엔진 상태 전이를 추적해 캘린더 실행의 완주/부분 완료를 기록한다.
     * - FINISHED 진입(완주) → DONE 100%.
     * - 활성(COUNTDOWN/RUNNING/PAUSED) → IDLE 전이(사용자 종료)이고 경과>0 → PARTIAL.
     */
    private suspend fun observeTrainingCompletion() {
        var prev = trainingEngine.state.value
        trainingEngine.state.collect { st ->
            val wasActive = prev.status.let {
                it == RunStatus.COUNTDOWN || it == RunStatus.RUNNING || it == RunStatus.PAUSED
            }
            when {
                st.status == RunStatus.FINISHED && prev.status != RunStatus.FINISHED &&
                    st.planDate.isNotBlank() -> {
                    planRepository.recordCompletion(
                        date = st.planDate,
                        status = PlanStatus.DONE,
                        completedPercent = 100,
                        actualSec = st.totalSec,
                        completedAt = System.currentTimeMillis(),
                    )
                }
                wasActive && st.status == RunStatus.IDLE &&
                    prev.planDate.isNotBlank() && prev.elapsedTotalSec > 0 -> {
                    recordPartial(prev)
                }
            }
            prev = st
        }
    }

    private suspend fun recordPartial(state: TrainingRunState) {
        val percent = if (state.totalSec > 0) state.elapsedTotalSec * 100 / state.totalSec else 0
        planRepository.recordCompletion(
            date = state.planDate,
            status = PlanStatus.PARTIAL,
            completedPercent = percent,
            actualSec = state.elapsedTotalSec,
            completedAt = System.currentTimeMillis(),
        )
    }
}
