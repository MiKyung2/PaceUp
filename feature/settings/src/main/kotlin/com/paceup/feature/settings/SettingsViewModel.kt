package com.paceup.feature.settings

import androidx.lifecycle.ViewModel
import com.paceup.core.audio.SoundEngine
import com.paceup.core.audio.SoundType
import com.paceup.core.database.settings.TimeDisplay
import com.paceup.core.database.settings.UserPreferences
import com.paceup.core.database.settings.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val soundEngine: SoundEngine,
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences

    fun setCountdown(seconds: Int) = preferencesRepository.setCountdownSec(seconds)

    fun setSegmentDisplay(display: TimeDisplay) = preferencesRepository.setSegmentTimeDisplay(display)

    fun setOverallDisplay(display: TimeDisplay) = preferencesRepository.setOverallTimeDisplay(display)

    fun setMetronomeVolume(volume: Float) {
        preferencesRepository.setMetronomeVolume(volume)
        soundEngine.setVolume(SoundType.CLICK, volume) // 미리듣기가 즉시 반영되도록 직접도 갱신
    }

    fun setPaceCueVolume(volume: Float) {
        preferencesRepository.setPaceCueVolume(volume)
        soundEngine.setVolume(SoundType.PACE_CUE, volume)
    }

    fun previewClick() = soundEngine.play(SoundType.CLICK)

    fun previewPaceCue() = soundEngine.play(SoundType.PACE_CUE)
}
