package com.paceup.feature.training

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paceup.core.database.repository.PaletteRepository
import com.paceup.core.database.repository.TrainingRepository
import com.paceup.core.database.settings.UserPreferences
import com.paceup.core.database.settings.UserPreferencesRepository
import com.paceup.core.model.PaceColor
import com.paceup.core.model.Training
import com.paceup.core.service.MetronomeEngine
import com.paceup.core.service.MetronomeState
import com.paceup.core.service.PlaybackService
import com.paceup.core.service.RunSegment
import com.paceup.core.service.RunStatus
import com.paceup.core.service.TrainingEngine
import com.paceup.core.service.TrainingRunState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 캘린더에서 실행할 때 넘기는 날짜(ISO). 완주 자동 기록 대상. */
const val RUNNER_ARG_PLAN_DATE = "planDate"

/** 시작 전(준비) 화면용. 엔진이 IDLE 일 때 표시한다. */
data class RunnerSetup(
    val trainingId: String = "",
    val name: String = "",
    val segments: List<RunSegment> = emptyList(),
    val totalSec: Int = 0,
    val loaded: Boolean = false,
    val notFound: Boolean = false,
)

@HiltViewModel
class TrainingRunnerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val trainingRepository: TrainingRepository,
    private val paletteRepository: PaletteRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val trainingEngine: TrainingEngine,
    private val metronomeEngine: MetronomeEngine,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val trainingId: String = savedStateHandle.get<String>(BUILDER_ARG_TRAINING_ID).orEmpty()

    /**
     * 캘린더에서 실행했으면 그 날짜. 비어 있으면 라이브러리 연습 실행(기록 안 함).
     * 실제 완주 기록은 [com.paceup.core.service.TrainingEngine] 상태를 앱 스코프에서 관측해 처리한다.
     */
    private val planDate: String = savedStateHandle.get<String>(RUNNER_ARG_PLAN_DATE).orEmpty()

    val runState: StateFlow<TrainingRunState> = trainingEngine.state
    val metronomeState: StateFlow<MetronomeState> = metronomeEngine.state
    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences

    private val _setup = MutableStateFlow(RunnerSetup())
    val setup: StateFlow<RunnerSetup> = _setup.asStateFlow()

    init {
        viewModelScope.launch {
            // 이전 실행이 완료 상태로 남아 있으면 초기화해 준비 화면을 보여준다.
            if (trainingEngine.state.value.status == RunStatus.FINISHED) trainingEngine.stop()

            val training = trainingId.takeIf { it.isNotBlank() }?.let { trainingRepository.load(it) }
            if (training == null) {
                _setup.value = RunnerSetup(loaded = true, notFound = true)
                return@launch
            }
            val palette = paletteRepository.getPalette()
            val segments = buildSegments(training, palette)
            _setup.value = RunnerSetup(
                trainingId = training.id,
                name = training.name,
                segments = segments,
                totalSec = segments.sumOf { it.durationSec },
                loaded = true,
            )
        }
    }

    fun start() {
        val s = _setup.value
        if (s.segments.isEmpty()) return
        trainingEngine.start(
            name = s.name,
            segments = s.segments,
            countdownSec = preferencesRepository.preferences.value.countdownSec,
            planDate = planDate,
            trainingId = s.trainingId,
        )
        PlaybackService.showTraining(context)
    }

    fun pauseResume() = trainingEngine.togglePauseResume()

    fun skip() = trainingEngine.skip()

    /** 종료. 엔진을 IDLE 로 되돌리면 서비스 옵저버가 포그라운드를 내리고, 앱 스코프가 완주/부분을 기록한다. */
    fun stop() {
        trainingEngine.stop()
    }

    fun toggleMetronome() {
        if (metronomeEngine.state.value.isPlaying) {
            PlaybackService.stop(context)
        } else {
            PlaybackService.play(context)
        }
    }

    fun nudgeMetronome(delta: Int) = metronomeEngine.nudgeSpm(delta)

    private fun buildSegments(training: Training, palette: List<PaceColor>): List<RunSegment> {
        val colorById = palette.associateBy { it.id }
        val fallbackArgb = 0xFF9E9E9E.toInt()
        return training.flatten().map { segment ->
            val color = colorById[segment.paceColorId]
            RunSegment(
                durationSec = segment.durationSec,
                colorArgb = color?.colorArgb ?: fallbackArgb,
                paceSecPerKm = segment.paceSnapshotSecPerKm,
                label = color?.label ?: "구간",
            )
        }
    }
}
