@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.aritxonly.bdfun.infra.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.aritxonly.bdfun.core.domain.audio.VoiceEnhanceDsp
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 人声增强：把 PCM 解成 float 交给 [VoiceEnhanceDsp]（中置提取 + 人声频段 EQ + 轻度压缩 + 峰值限制），
 * 再按原编码写回。只支持单声道/立体声，其他声道数 [isActive] 为 false，Media3 会整条旁路。
 */
internal class VoiceEnhanceAudioProcessor : AudioProcessor {
    private var inputAudioFormat: AudioFormat = AudioFormat.NOT_SET
    private var outputAudioFormat: AudioFormat = AudioFormat.NOT_SET
    private var buffer: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    private var samples = FloatArray(0)
    private var dsp: VoiceEnhanceDsp? = null
    private var inputEnded = false

    override fun configure(inputAudioFormat: AudioFormat): AudioFormat {
        val encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        this.inputAudioFormat = inputAudioFormat
        outputAudioFormat = inputAudioFormat
        dsp = if (inputAudioFormat.channelCount in 1..2) {
            VoiceEnhanceDsp(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        } else {
            null
        }
        return outputAudioFormat
    }

    override fun isActive(): Boolean = dsp != null

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return
        val engine = dsp
        val bytesPerSample = if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val sampleCount = remaining / bytesPerSample
        if (engine == null || sampleCount <= 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        if (samples.size < sampleCount) samples = FloatArray(sampleCount)
        val start = inputBuffer.position()
        if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            for (i in 0 until sampleCount) samples[i] = inputBuffer.getFloat(start + i * 4)
        } else {
            for (i in 0 until sampleCount) samples[i] = inputBuffer.getShort(start + i * 2) / 32768f
        }
        inputBuffer.position(inputBuffer.limit())
        engine.process(samples, sampleCount / inputAudioFormat.channelCount)
        ensureBufferCapacity(sampleCount * bytesPerSample)
        if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            for (i in 0 until sampleCount) buffer.putFloat(samples[i])
        } else {
            for (i in 0 until sampleCount) {
                val value = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                buffer.putShort(value.toShort())
            }
        }
        buffer.flip()
    }

    override fun getOutput(): ByteBuffer = buffer

    override fun isEnded(): Boolean = inputEnded && !buffer.hasRemaining()

    override fun queueEndOfStream() {
        inputEnded = true
    }

    override fun flush() {
        buffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
        inputEnded = false
        dsp?.reset()
    }

    override fun reset() {
        flush()
        dsp = null
    }

    private fun ensureBufferCapacity(size: Int) {
        if (buffer.capacity() < size) {
            buffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        } else {
            buffer.clear()
        }
    }
}
