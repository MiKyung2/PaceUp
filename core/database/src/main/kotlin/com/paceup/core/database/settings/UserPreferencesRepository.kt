package com.paceup.core.database.settings

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** 시간 표시 방식(경과 ↔ 남음). */
enum class TimeDisplay { REMAINING, ELAPSED }

data class UserPreferences(
    val countdownSec: Int = 5,
    val segmentTimeDisplay: TimeDisplay = TimeDisplay.REMAINING,
    val overallTimeDisplay: TimeDisplay = TimeDisplay.ELAPSED,
    /** 메트로놈 클릭 볼륨(0..1). 다른 영상/음악 위에 얹을 때 줄일 수 있게 기본값을 낮춘다. */
    val metronomeVolume: Float = 0.7f,
    /** 페이스 알림음 볼륨(0..1). 놓치면 안 되는 신호라 기본 최대. */
    val paceCueVolume: Float = 1.0f,
)

/**
 * 사용자 설정 저장소(SharedPreferences 기반 @Singleton).
 *
 * 표시 방식·카운트다운 길이 등 단순 스칼라 설정만 보관하므로 DataStore 대신
 * SharedPreferences + 인메모리 StateFlow 로 단순하게 둔다(흔하고 검증된 패턴).
 */
@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(read())
    val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    fun setCountdownSec(seconds: Int) {
        prefs.edit().putInt(KEY_COUNTDOWN, seconds).apply()
        _preferences.value = _preferences.value.copy(countdownSec = seconds)
    }

    fun setSegmentTimeDisplay(display: TimeDisplay) {
        prefs.edit().putString(KEY_SEGMENT_DISPLAY, display.name).apply()
        _preferences.value = _preferences.value.copy(segmentTimeDisplay = display)
    }

    fun setOverallTimeDisplay(display: TimeDisplay) {
        prefs.edit().putString(KEY_OVERALL_DISPLAY, display.name).apply()
        _preferences.value = _preferences.value.copy(overallTimeDisplay = display)
    }

    fun setMetronomeVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        prefs.edit().putFloat(KEY_METRONOME_VOLUME, clamped).apply()
        _preferences.value = _preferences.value.copy(metronomeVolume = clamped)
    }

    fun setPaceCueVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        prefs.edit().putFloat(KEY_PACE_CUE_VOLUME, clamped).apply()
        _preferences.value = _preferences.value.copy(paceCueVolume = clamped)
    }

    private fun read(): UserPreferences = UserPreferences(
        countdownSec = prefs.getInt(KEY_COUNTDOWN, 5),
        segmentTimeDisplay = prefs.readDisplay(KEY_SEGMENT_DISPLAY, TimeDisplay.REMAINING),
        overallTimeDisplay = prefs.readDisplay(KEY_OVERALL_DISPLAY, TimeDisplay.ELAPSED),
        metronomeVolume = prefs.getFloat(KEY_METRONOME_VOLUME, 0.7f),
        paceCueVolume = prefs.getFloat(KEY_PACE_CUE_VOLUME, 1.0f),
    )

    private fun android.content.SharedPreferences.readDisplay(key: String, default: TimeDisplay): TimeDisplay =
        getString(key, null)?.let { runCatching { TimeDisplay.valueOf(it) }.getOrNull() } ?: default

    private companion object {
        const val PREFS_NAME = "paceup_settings"
        const val KEY_COUNTDOWN = "countdown_sec"
        const val KEY_SEGMENT_DISPLAY = "segment_time_display"
        const val KEY_OVERALL_DISPLAY = "overall_time_display"
        const val KEY_METRONOME_VOLUME = "metronome_volume"
        const val KEY_PACE_CUE_VOLUME = "pace_cue_volume"
    }
}
