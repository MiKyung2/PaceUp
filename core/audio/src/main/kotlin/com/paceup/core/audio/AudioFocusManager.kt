package com.paceup.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.core.content.getSystemService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/** AudioFocus 변화에 대응해 재생 측이 처리할 단일 이벤트. */
enum class AudioFocusEvent {
    /** 일시적/영구 상실 → 재생을 멈춰야 함(전화 수신 등). */
    PAUSE,

    /** 포커스 회복 → 재생을 재개할 수 있음. */
    RESUME,
}

/**
 * AudioFocus 요청/해제를 한 곳에서 관리하고, 상실/회복을 [events]로 단일화해 흘려보낸다.
 *
 * `GAIN_TRANSIENT_MAY_DUCK`으로 요청하므로 배경 음악은 자동으로 덕킹(살짝 줄어듦)되고,
 * 전화처럼 더 높은 우선순위가 끼어들면 우리 쪽이 일시 상실(PAUSE)을 받는다.
 */
@Singleton
class AudioFocusManager @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val audioManager: AudioManager? = context.getSystemService()

    private val _events = MutableSharedFlow<AudioFocusEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<AudioFocusEvent> = _events.asSharedFlow()

    private val listener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            -> _events.tryEmit(AudioFocusEvent.PAUSE)

            AudioManager.AUDIOFOCUS_GAIN -> _events.tryEmit(AudioFocusEvent.RESUME)

            // LOSS_TRANSIENT_CAN_DUCK: 우리는 신호음이라 줄이지 않고 그대로 둔다.
            else -> Unit
        }
    }

    private val focusRequest: AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setOnAudioFocusChangeListener(listener)
            .build()

    /** 포커스를 요청한다. 성공하면 true. */
    fun requestFocus(): Boolean {
        val result = audioManager?.requestAudioFocus(focusRequest)
            ?: return false
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    /** 포커스를 반납한다. 재생을 멈출 때 호출한다. */
    fun abandonFocus() {
        audioManager?.abandonAudioFocusRequest(focusRequest)
    }
}
