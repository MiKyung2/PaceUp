package com.paceup.core.audio

/**
 * 저지연 사운드 엔진. 메트로놈 클릭과 구간 경계 알림음을 즉시 재생한다.
 * 구현은 SoundPool 기반([SoundPoolSoundEngine])이며, 인터페이스를 통해
 * 추후 AudioTrack 정밀 스케줄 구현으로 교체할 수 있다.
 */
interface SoundEngine {
    /** 엔진이 초기화되어 재생 가능한 상태인지. 미리듣기/재생 전 확인용. */
    val isReady: Boolean

    /** 지정한 사운드를 즉시 재생한다(미리듣기 겸용). */
    fun play(sound: SoundType)

    /**
     * 사운드 종류별 재생 볼륨(0..1)을 설정한다. 기본 1.0.
     * 메트로놈([SoundType.CLICK])과 페이스 알림음([SoundType.PACE_CUE])을 독립 조절한다.
     */
    fun setVolume(sound: SoundType, volume: Float)

    /** 리소스 해제. 더 이상 재생하지 않을 때 호출한다. */
    fun release()
}

/** 서로 구별되는 2종 사운드. */
enum class SoundType(
    val frequencyHz: Double,
    val durationMs: Int,
) {
    /** 메트로놈 클릭(짧고 높은 톤). */
    CLICK(frequencyHz = 1_000.0, durationMs = 40),

    /** 구간 경계 페이스 알림음(조금 길고 낮은 톤). */
    PACE_CUE(frequencyHz = 1_600.0, durationMs = 90),
}
