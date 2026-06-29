package com.paceup.core.audio

import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * 짧은 사인파 톤을 16-bit PCM mono WAV 파일로 합성한다.
 * 음원 에셋 없이 메트로놈 클릭/페이스 알림음을 만들기 위한 용도.
 *
 * 앞뒤로 짧은 페이드를 줘서 클릭 노이즈(파형 급변)를 없앤다.
 */
internal object ToneWavWriter {
    private const val SAMPLE_RATE = 44_100
    private const val BITS_PER_SAMPLE = 16
    private const val CHANNELS = 1
    private const val AMPLITUDE = 0.8 // 클리핑 방지용 헤드룸

    fun write(file: File, frequencyHz: Double, durationMs: Int, fadeMs: Int = 5) {
        val totalSamples = SAMPLE_RATE * durationMs / 1000
        val fadeSamples = (SAMPLE_RATE * fadeMs / 1000).coerceAtLeast(1)
        val pcm = ByteArray(totalSamples * 2)

        for (i in 0 until totalSamples) {
            val angle = 2.0 * PI * i * frequencyHz / SAMPLE_RATE
            val envelope = min(
                i.toDouble() / fadeSamples,
                (totalSamples - i).toDouble() / fadeSamples,
            ).coerceIn(0.0, 1.0)
            val sample = (sin(angle) * envelope * AMPLITUDE * Short.MAX_VALUE).toInt()
            pcm[i * 2] = (sample and 0xFF).toByte()
            pcm[i * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
        }

        FileOutputStream(file).use { out ->
            out.write(wavHeader(pcm.size))
            out.write(pcm)
        }
    }

    private fun wavHeader(dataSize: Int): ByteArray {
        val byteRate = SAMPLE_RATE * CHANNELS * BITS_PER_SAMPLE / 8
        val blockAlign = CHANNELS * BITS_PER_SAMPLE / 8
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize) // 전체 파일 크기 - 8
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // fmt 청크 크기 (PCM)
            putShort(1) // 오디오 포맷 = PCM
            putShort(CHANNELS.toShort())
            putInt(SAMPLE_RATE)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(BITS_PER_SAMPLE.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()
    }
}
