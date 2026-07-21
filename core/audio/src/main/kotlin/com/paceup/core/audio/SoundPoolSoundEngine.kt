package com.paceup.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SoundPool 기반 저지연 사운드 엔진.
 *
 * 초기화 시 각 [SoundType]을 WAV로 합성([ToneWavWriter])해 캐시에 굽고
 * SoundPool에 미리 로드한다. 로드는 비동기이므로 완료 전 [play]는 무시한다.
 */
@Singleton
class SoundPoolSoundEngine @Inject constructor(
    @ApplicationContext context: Context,
) : SoundEngine {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                // 음악(USAGE_MEDIA) 위에 얹되, 신호음 성격(SONIFICATION)으로 표시
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    /** SoundType → SoundPool sampleId */
    private val sampleIds = ConcurrentHashMap<SoundType, Int>()

    /** SoundType → 재생 볼륨(0..1). 미설정 시 [DEFAULT_VOLUME]. */
    private val volumes = ConcurrentHashMap<SoundType, Float>()

    /** 로드 완료된 sampleId 집합 */
    private val loadedSamples = ConcurrentHashMap.newKeySet<Int>()

    override val isReady: Boolean
        get() = loadedSamples.size == SoundType.entries.size

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedSamples.add(sampleId)
            }
        }
        val cacheDir = context.cacheDir
        // WAV 합성/로드는 디스크 IO 라 실패할 수 있다. 한 종류가 실패해도
        // 앱(DI 그래프 생성)이 크래시하지 않도록 개별 방어하고, 실패한 소리만 조용히 빠진다.
        // (play() 는 로드 완료된 샘플만 재생하므로 안전하다. isReady 로 준비 여부 확인 가능.)
        SoundType.entries.forEach { type ->
            runCatching {
                val file = synthesizeIfNeeded(cacheDir, type)
                soundPool.load(file.absolutePath, PRIORITY)
            }.onSuccess { sampleId ->
                sampleIds[type] = sampleId
            }.onFailure { e ->
                Log.e(TAG, "사운드 초기화 실패: $type", e)
            }
        }
    }

    override fun play(sound: SoundType) {
        val sampleId = sampleIds[sound] ?: return
        if (sampleId !in loadedSamples) return
        val volume = volumes[sound] ?: DEFAULT_VOLUME
        soundPool.play(sampleId, volume, volume, PRIORITY, NO_LOOP, PLAYBACK_RATE)
    }

    override fun setVolume(sound: SoundType, volume: Float) {
        volumes[sound] = volume.coerceIn(0f, 1f)
    }

    override fun release() {
        soundPool.release()
        sampleIds.clear()
        loadedSamples.clear()
    }

    private fun synthesizeIfNeeded(cacheDir: File, type: SoundType): File {
        val file = File(cacheDir, "tone_${type.name.lowercase()}.wav")
        if (!file.exists()) {
            ToneWavWriter.write(file, type.frequencyHz, type.durationMs)
        }
        return file
    }

    private companion object {
        const val TAG = "SoundPoolSoundEngine"
        const val MAX_STREAMS = 4
        const val PRIORITY = 1
        const val NO_LOOP = 0
        const val DEFAULT_VOLUME = 1.0f
        const val PLAYBACK_RATE = 1.0f
    }
}
