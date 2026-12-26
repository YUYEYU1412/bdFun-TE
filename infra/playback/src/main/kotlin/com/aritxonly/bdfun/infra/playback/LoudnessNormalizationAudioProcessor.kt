@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.aritxonly.bdfun.infra.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.aritxonly.bdfun.core.domain.audio.EbuR128Meter
import com.aritxonly.bdfun.core.domain.audio.LoudnessProfile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

/**
 * 响度均衡（EBU R128）：用 [EbuR128Meter] 测最近 400ms 的瞬时响度（LUFS），
 * 向 [LoudnessProfile.targetLufs] 平滑收敛增益（压下来走 attack、抬上去走 release），
 * 最后过一级峰值限制器（上限 [LoudnessProfile.limiterCeilingDb]）。
 *
 * 取代原来按 RMS 估计的 AGC：K-weighting + 400ms 块更贴近人耳感知响度，
 * 对白/音乐/爆炸声的响度差异不会被线性平均误判。
 * 只在「响度均衡」选择标准/强档时注入音频处理器链，关闭档不经过这里。
 */
internal class LoudnessNormalizationAudioProcessor(
    private val profile: LoudnessProfile,
) : AudioProcessor {
    private var inputAudioFormat: AudioFormat = AudioFormat.NOT_SET
    private var outputAudioFormat: AudioFormat = AudioFormat.NOT_SET
    private var buffer: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    private var samples = FloatArray(0)
    private var meter: EbuR128Meter? = null
    private var channels = 0
    private var sampleRate = 0
    private var gain = 1f
    private var limiterGain = 1f
    private var limiterReleaseCoef = 1f
    private var inputEnded = false
    private var configured = false

    override fun configure(inputAudioFormat: AudioFormat): AudioFormat {
        val encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        this.inputAudioFormat = inputAudioFormat
        outputAudioFormat = inputAudioFormat
        channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        sampleRate = inputAudioFormat.sampleRate
        meter = EbuR128Meter(sampleRate, channels)
        limiterReleaseCoef = (1.0 - exp(-1.0 / (LIMITER_RELEASE_MS / 1000.0 * sampleRate))).toFloat()
        configured = true
        return outputAudioFormat
    }

    override fun isActive(): Boolean = configured

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return
        val bytesPerSample = if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val sampleCount = remaining / bytesPerSample
        if (sampleCount <= 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        if (samples.size < sampleCount) samples = FloatArray(sampleCount)
        decode(inputBuffer, sampleCount)
        inputBuffer.position(inputBuffer.limit())
        updateGain(sampleCount / channels)
        ensureBufferCapacity(sampleCount * bytesPerSample)
        encode(sampleCount)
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
        meter?.reset()
        limiterGain = 1f
        // 换曲/跳转保留当前增益，减少重新收敛的突兀感；响度计清零后按新内容重新测量。
    }

    override fun reset() {
        flush()
        configured = false
        gain = 1f
    }

    private fun decode(source: ByteBuffer, sampleCount: Int) {
        val start = source.position()
        if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            for (i in 0 until sampleCount) samples[i] = source.getFloat(start + i * 4)
        } else {
            for (i in 0 until sampleCount) samples[i] = source.getShort(start + i * 2) / 32768f
        }
    }

    private fun updateGain(frames: Int) {
        val currentMeter = meter ?: return
        if (frames <= 0) return
        currentMeter.process(samples, frames)
        val loudness = currentMeter.momentaryLoudness()
        if (!loudness.isFinite() || loudness <= -70f) return
        val desiredDb = (profile.targetLufs - loudness).coerceIn(profile.minGainDb, profile.maxGainDb)
        val desired = 10f.pow(desiredDb / 20f)
        val blockMs = frames * 1000f / sampleRate
        val timeMs = if (desired < gain) profile.attackMs else profile.releaseMs
        val coef = 1f - exp(-blockMs / timeMs)
        gain += (desired - gain) * coef
    }

    private fun encode(sampleCount: Int) {
        val ceiling = profile.limiterCeilingLinear
        if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            for (i in 0 until sampleCount) buffer.putFloat(limit(samples[i] * gain, ceiling))
        } else {
            for (i in 0 until sampleCount) {
                val limited = limit(samples[i] * gain, ceiling)
                buffer.putShort((limited * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            }
        }
    }

    private fun limit(sample: Float, ceiling: Float): Float {
        val peak = abs(sample)
        val target = if (peak > ceiling) ceiling / peak else 1f
        limiterGain = if (target < limiterGain) target else limiterGain + (target - limiterGain) * limiterReleaseCoef
        return sample * limiterGain
    }

    private fun ensureBufferCapacity(size: Int) {
        if (buffer.capacity() < size) {
            // ExoPlayer 传入/期望的是 native-order PCM；新分配的 direct buffer 默认 BIG_ENDIAN。
            buffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        } else {
            buffer.clear()
        }
    }

    private companion object {
        const val LIMITER_RELEASE_MS = 60.0
    }
}
