package com.paceup.feature.metronome

import android.content.Context
import androidx.lifecycle.ViewModel
import com.paceup.core.database.settings.UserPreferencesRepository
import com.paceup.core.service.MetronomeEngine
import com.paceup.core.service.MetronomeState
import com.paceup.core.service.PlaybackService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.viewModelScope
import javax.inject.Inject

/**
 * 메트로놈 화면의 얇은 ViewModel.
 *
 * 재생 상태는 [MetronomeEngine](@Singleton)이 단일 소유하므로 그대로 노출하고,
 * play/stop은 [PlaybackService]를 통해 포그라운드 수명주기와 함께 처리한다.
 * spm 조정·탭템포는 화면 전용 동작이라 엔진을 직접 호출한다.
 */
@HiltViewModel
class MetronomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val engine: MetronomeEngine,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<MetronomeState> = engine.state

    /** 메트로놈 볼륨(0..1). 화면에서 빠르게 조절. 엔진 반영은 앱 단의 설정 옵저버가 담당. */
    val volume: StateFlow<Float> = preferencesRepository.preferences
        .map { it.metronomeVolume }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0.7f)

    fun setVolume(value: Float) = preferencesRepository.setMetronomeVolume(value)

    fun togglePlay() {
        if (engine.state.value.isPlaying) {
            PlaybackService.stop(context)
        } else {
            PlaybackService.play(context)
        }
    }

    fun setSpm(spm: Int) = engine.setSpm(spm)

    fun nudgeSpm(delta: Int) = engine.nudgeSpm(delta)

    fun tapTempo() = engine.tapTempo()
}
