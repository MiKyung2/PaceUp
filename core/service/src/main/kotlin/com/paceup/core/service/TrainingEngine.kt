package com.paceup.core.service

import com.paceup.core.audio.AudioFocusEvent
import com.paceup.core.audio.AudioFocusManager
import com.paceup.core.audio.SoundEngine
import com.paceup.core.audio.SoundType
import com.paceup.core.timing.PrecisionTimer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/** 실행용으로 펼쳐진 구간(색/페이스/라벨을 박아 엔진이 DB·팔레트에 의존하지 않게 함). */
data class RunSegment(
    val durationSec: Int,
    val colorArgb: Int,
    val paceSecPerKm: Int?,
    val label: String,
)

enum class RunStatus { IDLE, COUNTDOWN, RUNNING, PAUSED, FINISHED }

data class TrainingRunState(
    val status: RunStatus = RunStatus.IDLE,
    val trainingName: String = "",
    val trainingId: String = "",
    val segments: List<RunSegment> = emptyList(),
    val currentIndex: Int = 0,
    val remainingInSegmentSec: Int = 0,
    val elapsedTotalSec: Int = 0,
    val totalSec: Int = 0,
    val countdownRemainingSec: Int = 0,
    /** 캘린더에서 실행한 경우 그 날짜(ISO). 비어 있으면 라이브러리 연습 실행(완주 기록 안 함). */
    val planDate: String = "",
    val skippedSegmentNumbers: List<Int> = emptyList(),
    /** 스킵으로 건너뛴 총 시간(초). elapsedTotalSec 에는 포함되므로 완주율 계산 시 빼야 한다. */
    val skippedSec: Int = 0,
) {
    val isActive: Boolean
        get() = status == RunStatus.COUNTDOWN || status == RunStatus.RUNNING || status == RunStatus.PAUSED

    /**
     * 실제로 수행한 시간(초). 스킵으로 건너뛴 구간 시간은 제외한다.
     * 완주율·실소요시간 기록의 기준값 — 마지막 구간을 스킵해 [finish] 되어도
     * 100%로 보고되지 않도록 한다.
     */
    val performedSec: Int
        get() = (elapsedTotalSec - skippedSec).coerceIn(0, totalSec)

    val currentSegment: RunSegment?
        get() = segments.getOrNull(currentIndex)

    val nextSegment: RunSegment?
        get() = segments.getOrNull(currentIndex + 1)
}

/**
 * 트레이닝 실행의 단일 진실 공급원(@Singleton). [MetronomeEngine]과 같은 구조다.
 *
 * 단조시계 기반 1초 틱(절대시각 누적, 드리프트 없음)으로 카운트다운과 구간 진행을 몰고,
 * 구간 경계마다 [SoundType.PACE_CUE]를 울린다. AudioFocus 상실/회복을 단일 지점에서
 * 처리해 전화 등으로 끊겨도 일관되게 일시정지/재개한다. 메트로놈과 독립적으로 동작하므로
 * 동시 실행이 가능하다(서로 다른 사운드로 구별).
 */
@Singleton
class TrainingEngine @Inject constructor(
    private val soundEngine: SoundEngine,
    private val audioFocusManager: AudioFocusManager,
) {
    private val timer = PrecisionTimer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(TrainingRunState())
    val state: StateFlow<TrainingRunState> = _state.asStateFlow()

    private var tickerJob: Job? = null

    init {
        audioFocusManager.events
            .onEach { event ->
                when (event) {
                    AudioFocusEvent.PAUSE -> if (_state.value.status == RunStatus.RUNNING) pause()
                    AudioFocusEvent.RESUME -> if (_state.value.status == RunStatus.PAUSED) resume()
                }
            }
            .launchIn(scope)
    }

    /**
     * 새 트레이닝을 카운트다운부터 시작한다. [countdownSec]==0 이면 즉시 실행.
     * [planDate]가 비어 있지 않으면 캘린더 실행으로 보고 완주 기록 대상이 된다(기록은 앱 스코프에서).
     */
    fun start(
        name: String,
        segments: List<RunSegment>,
        countdownSec: Int,
        planDate: String = "",
        trainingId: String = "",
    ) {
        if (segments.isEmpty()) return
        audioFocusManager.requestFocus()
        val total = segments.sumOf { it.durationSec }
        _state.value = TrainingRunState(
            status = if (countdownSec > 0) RunStatus.COUNTDOWN else RunStatus.RUNNING,
            trainingName = name,
            trainingId = trainingId,
            segments = segments,
            currentIndex = 0,
            remainingInSegmentSec = segments.first().durationSec,
            elapsedTotalSec = 0,
            totalSec = total,
            countdownRemainingSec = countdownSec,
            planDate = planDate,
        )
        if (countdownSec > 0) {
            launchSecondTicker(::onCountdownSecond)
        } else {
            soundEngine.play(SoundType.PACE_CUE)
            launchSecondTicker(::onRunSecond)
        }
    }

    fun pause() {
        if (_state.value.status != RunStatus.RUNNING) return
        stopTicking()
        _state.update { it.copy(status = RunStatus.PAUSED) }
    }

    fun resume() {
        if (_state.value.status != RunStatus.PAUSED) return
        audioFocusManager.requestFocus()
        _state.update { it.copy(status = RunStatus.RUNNING) }
        launchSecondTicker(::onRunSecond)
    }

    fun togglePauseResume() {
        when (_state.value.status) {
            RunStatus.RUNNING -> pause()
            RunStatus.PAUSED -> resume()
            else -> Unit
        }
    }

    /** 다음 구간으로 건너뛴다. 현재 구간의 남은 시간을 전체 경과에 더한다. */
    fun skip() {
        val s = _state.value
        if (!s.isActive) return
        val skippedNumber = s.currentIndex + 1
        val boundary = (s.elapsedTotalSec + s.remainingInSegmentSec).coerceAtMost(s.totalSec)
        // 건너뛴 시간(현재 구간의 남은 시간)만큼 수행 시간에서 제외한다.
        val jumped = boundary - s.elapsedTotalSec
        if (boundary >= s.totalSec) {
            _state.update {
                it.copy(
                    skippedSegmentNumbers = (it.skippedSegmentNumbers + skippedNumber).distinct(),
                    skippedSec = it.skippedSec + jumped,
                )
            }
            finish()
            return
        }
        val (index, remaining) = locate(boundary)
        soundEngine.play(SoundType.PACE_CUE)
        _state.update {
            it.copy(
                elapsedTotalSec = boundary,
                currentIndex = index,
                remainingInSegmentSec = remaining,
                skippedSegmentNumbers = (it.skippedSegmentNumbers + skippedNumber).distinct(),
                skippedSec = it.skippedSec + jumped,
            )
        }
    }

    /** 완전 종료(사용자 종료 또는 완주). 상태를 IDLE 로 되돌린다. */
    fun stop() {
        stopTicking()
        audioFocusManager.abandonFocus()
        _state.value = TrainingRunState()
    }

    private fun finish() {
        stopTicking()
        audioFocusManager.abandonFocus()
        soundEngine.play(SoundType.PACE_CUE)
        _state.update {
            it.copy(
                status = RunStatus.FINISHED,
                elapsedTotalSec = it.totalSec,
                remainingInSegmentSec = 0,
                currentIndex = it.segments.lastIndex.coerceAtLeast(0),
            )
        }
    }

    private fun onCountdownSecond() {
        val remaining = _state.value.countdownRemainingSec - 1
        if (remaining <= 0) {
            soundEngine.play(SoundType.PACE_CUE)
            _state.update {
                it.copy(
                    status = RunStatus.RUNNING,
                    countdownRemainingSec = 0,
                    currentIndex = 0,
                    elapsedTotalSec = 0,
                    remainingInSegmentSec = it.segments.firstOrNull()?.durationSec ?: 0,
                )
            }
            launchSecondTicker(::onRunSecond)
        } else {
            soundEngine.play(SoundType.CLICK)
            _state.update { it.copy(countdownRemainingSec = remaining) }
        }
    }

    private fun onRunSecond() {
        val s = _state.value
        val newElapsed = s.elapsedTotalSec + 1
        if (newElapsed >= s.totalSec) {
            finish()
            return
        }
        val previousIndex = s.currentIndex
        val (index, remaining) = locate(newElapsed)
        if (index != previousIndex) {
            // 구간 경계 진입 → 페이스 알림음.
            soundEngine.play(SoundType.PACE_CUE)
        }
        _state.update {
            it.copy(elapsedTotalSec = newElapsed, currentIndex = index, remainingInSegmentSec = remaining)
        }
    }

    /** 전체 경과초로부터 현재 구간 인덱스와 그 구간의 남은초를 구한다. */
    private fun locate(elapsed: Int): Pair<Int, Int> {
        var acc = 0
        _state.value.segments.forEachIndexed { i, segment ->
            if (elapsed < acc + segment.durationSec) {
                return i to (acc + segment.durationSec - elapsed)
            }
            acc += segment.durationSec
        }
        return _state.value.segments.lastIndex.coerceAtLeast(0) to 0
    }

    private fun launchSecondTicker(onTick: () -> Unit) {
        tickerJob?.cancel()
        tickerJob = timer.ticks(ONE_SECOND_NANOS)
            .drop(1) // 첫 emit(즉시 0틱)은 버리고, 이후 매 emit 을 "1초 경과"로 센다.
            .onEach { onTick() }
            .launchIn(scope)
    }

    private fun stopTicking() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private companion object {
        const val ONE_SECOND_NANOS = 1_000_000_000L
    }
}
