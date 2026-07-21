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
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

data class MetronomeState(
    val spm: Int = DEFAULT_SPM,
    val isPlaying: Boolean = false,
    /** 매 비트마다 증가. 화면 펄스 애니메이션 트리거용. */
    val pulseCount: Long = 0,
) {
    companion object {
        const val MIN_SPM = 40
        const val MAX_SPM = 300
        const val DEFAULT_SPM = 180
    }
}

/**
 * 메트로놈 재생의 단일 진실 공급원(@Singleton).
 *
 * 사운드/타이밍/AudioFocus를 소유하고 자체 코루틴 스코프에서 비트를 돌린다.
 * UI([androidx.lifecycle.ViewModel])와 [PlaybackService]가 같은 인스턴스를 공유하므로,
 * 화면이 꺼져 ViewModel이 사라져도 서비스가 살아 있는 한 재생이 유지된다.
 */
@Singleton
class MetronomeEngine @Inject constructor(
    private val soundEngine: SoundEngine,
    private val audioFocusManager: AudioFocusManager,
) {
    private val timer = PrecisionTimer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(MetronomeState())
    val state: StateFlow<MetronomeState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private val tapTimestamps = ArrayDeque<Long>()

    /**
     * 현재 audio focus 상실로 소리를 멈춘 상태인지. isPlaying 은 자동 재개를 위해 true 로
     * 유지되므로, 이 플래그로 "재생 의도는 있으나 지금은 울리면 안 됨"을 구분한다.
     * (전화 중 spm 을 바꿔도 소리가 되살아나지 않게 함.)
     */
    private var focusLost = false

    init {
        // AudioFocus 상실/회복 단일 처리: 전화 등으로 상실 시 소리만 멈추고,
        // 회복 시(사용자가 정지하지 않았다면) 자동 재개한다.
        audioFocusManager.events
            .onEach { event ->
                when (event) {
                    AudioFocusEvent.PAUSE -> {
                        focusLost = true
                        if (_state.value.isPlaying) stopTicking()
                    }
                    AudioFocusEvent.RESUME -> {
                        focusLost = false
                        if (_state.value.isPlaying) startTicking()
                    }
                }
            }
            .launchIn(scope)
    }

    fun start() {
        if (_state.value.isPlaying) return
        focusLost = false
        audioFocusManager.requestFocus() // 실패해도 신호음은 재생
        _state.update { it.copy(isPlaying = true) }
        startTicking()
    }

    fun stop() {
        if (!_state.value.isPlaying) return
        _state.update { it.copy(isPlaying = false) }
        stopTicking()
        audioFocusManager.abandonFocus()
    }

    fun toggle() {
        if (_state.value.isPlaying) stop() else start()
    }

    fun setSpm(spm: Int) {
        val clamped = spm.coerceIn(MetronomeState.MIN_SPM, MetronomeState.MAX_SPM)
        if (clamped == _state.value.spm) return
        _state.update { it.copy(spm = clamped) }
        // 재생 중이라도 focus 상실 상태면 재개하지 않는다(통화 중 소리 부활 방지).
        if (_state.value.isPlaying && !focusLost) startTicking() // 새 간격 즉시 반영
    }

    fun nudgeSpm(delta: Int) = setSpm(_state.value.spm + delta)

    /** 사용자가 탭한 간격 평균으로 spm을 추정한다. */
    fun tapTempo() {
        val now = System.nanoTime()
        if (tapTimestamps.isNotEmpty() && now - tapTimestamps.last() > TAP_RESET_NANOS) {
            tapTimestamps.clear()
        }
        tapTimestamps.addLast(now)
        while (tapTimestamps.size > MAX_TAPS) tapTimestamps.removeFirst()

        if (tapTimestamps.size >= 2) {
            val span = tapTimestamps.last() - tapTimestamps.first()
            val avgIntervalNanos = span / (tapTimestamps.size - 1)
            if (avgIntervalNanos > 0) {
                setSpm((NANOS_PER_MINUTE / avgIntervalNanos).toInt())
            }
        }
    }

    private fun startTicking() {
        tickerJob?.cancel()
        val intervalNanos = NANOS_PER_MINUTE / _state.value.spm
        tickerJob = timer.ticks(intervalNanos)
            .onEach {
                soundEngine.play(SoundType.CLICK)
                _state.update { it.copy(pulseCount = it.pulseCount + 1) }
            }
            .launchIn(scope)
    }

    private fun stopTicking() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private companion object {
        const val NANOS_PER_MINUTE = 60_000_000_000L
        const val TAP_RESET_NANOS = 2_000_000_000L
        const val MAX_TAPS = 4
    }
}
