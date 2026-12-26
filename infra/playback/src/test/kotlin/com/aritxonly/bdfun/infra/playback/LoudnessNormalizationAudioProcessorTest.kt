@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.aritxonly.bdfun.infra.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import com.aritxonly.bdfun.core.domain.audio.LoudnessProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class LoudnessNormalizationAudioProcessorTest {
    private val sampleRate = 48_000

    private fun processor(mode: Int, encoding: Int = C.ENCODING_PCM_FLOAT, channels: Int = 1) =
        LoudnessNormalizationAudioProcessor(LoudnessProfile.forMode(mode)!!).apply {
            configure(AudioProcessor.AudioFormat(sampleRate, channels, encoding))
        }

    private fun sine(frames: Int, amplitude: Float, frequency: Double = 1000.0): FloatArray =
        FloatArray(frames) { (sin(2.0 * PI * frequency * it / sampleRate) * amplitude).toFloat() }

    private fun encode(samples: FloatArray, encoding: Int): ByteBuffer {
        val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        return ByteBuffer.allocateDirect(samples.size * bytesPerSample).order(ByteOrder.nativeOrder()).apply {
            for (s in samples) {
                if (encoding == C.ENCODING_PCM_FLOAT) putFloat(s) else putShort((s * 32767f).toInt().toShort())
            }
            flip()
        }
    }

    private fun runBlock(
        processor: LoudnessNormalizationAudioProcessor, block: FloatArray, encoding: Int = C.ENCODING_PCM_FLOAT,
    ): FloatArray {
        processor.queueInput(encode(block, encoding))
        val out = processor.getOutput()
        val start = out.position()
        val remaining = out.remaining()
        val result = if (encoding == C.ENCODING_PCM_FLOAT) {
            FloatArray(remaining / 4) { out.getFloat(start + it * 4) }
        } else {
            FloatArray(remaining / 2) { out.getShort(start + it * 2) / 32767f }
        }
        out.position(out.limit())
        return result
    }

    private fun rms(samples: FloatArray): Double = sqrt(samples.sumOf { it.toDouble() * it } / samples.size.coerceAtLeast(1))

    private fun peak(samples: FloatArray): Float = samples.maxOfOrNull { abs(it) } ?: 0f

    @Test fun quietInputIsBoostedTowardTargetLoudness() {
        val processor = processor(1)
        val block = sine(4800, 0.036f) // RMS ≈ -36 dBFS，远低于 -16 LUFS 目标
        var last = FloatArray(0)
        repeat(12) { last = runBlock(processor, block) }
        val ratio = rms(last) / rms(block)
        assertTrue("小声应被提升，ratio=$ratio", ratio > 1.4)
    }

    @Test fun loudInputIsAttenuatedAndLimitedBelowCeiling() {
        val processor = processor(2) // 强档 -14 LUFS
        val block = sine(4800, 0.8f)
        var last = FloatArray(0)
        repeat(14) { last = runBlock(processor, block) }
        assertTrue("峰值不得超过 -1 dBFS 上限，peak=${peak(last)}", peak(last) <= 0.892f)
        assertTrue("大声应被压低，ratio=${rms(last) / rms(block)}", rms(last) < rms(block) * 0.6)
    }

    @Test fun pcm16OutputStaysClampedWithoutWrapping() {
        val processor = processor(2, C.ENCODING_PCM_16BIT)
        val block = sine(4800, 0.95f)
        repeat(12) { runBlock(processor, block, C.ENCODING_PCM_16BIT) }
        val out = runBlock(processor, block, C.ENCODING_PCM_16BIT)
        assertTrue(out.isNotEmpty())
        assertTrue("16bit 输出不应超过上限且不能回绕，peak=${peak(out)}", peak(out) <= 0.892f)
    }

    @Test fun stereoOutputKeepsBothChannelsWithinCeiling() {
        val processor = processor(2, C.ENCODING_PCM_FLOAT, channels = 2)
        val mono = sine(4800, 0.8f)
        val stereo = FloatArray(mono.size * 2) { i -> mono[i / 2] }
        var last = FloatArray(0)
        repeat(14) { last = runBlock(processor, stereo) }
        assertTrue("立体声两声道都要受限制，peak=${peak(last)}", peak(last) <= 0.892f)
        assertTrue(last.size == stereo.size)
    }

    @Test fun silentInputLeavesGainUntouchedAndOutputZero() {
        val processor = processor(1)
        val silence = FloatArray(4800)
        repeat(10) { runBlock(processor, silence) }
        val out = runBlock(processor, silence)
        assertTrue(out.all { it == 0f })
    }

    @Test fun flushResetsMeasurementButKeepsConfigured() {
        val processor = processor(1)
        val block = sine(4800, 0.036f)
        repeat(8) { runBlock(processor, block) }
        assertTrue(processor.isActive())
        processor.flush()
        // flush 后第一块按原增益直出（响度计清零，需重新攒满 400ms 才会更新增益）。
        val out = runBlock(processor, block)
        assertEquals(block.size, out.size)
    }

    @Test(expected = AudioProcessor.UnhandledAudioFormatException::class)
    fun unsupportedEncodingIsRejected() {
        processor(1, C.ENCODING_PCM_8BIT)
    }

    @Test fun modesHaveDistinctTargetsAndOffModeHasNoProfile() {
        assertEquals(null, LoudnessProfile.forMode(0))
        // 强档目标响度更高（-14 > -16 LUFS）、增益范围更宽。
        assertTrue(LoudnessProfile.forMode(2)!!.targetLufs > LoudnessProfile.forMode(1)!!.targetLufs)
        assertTrue(LoudnessProfile.forMode(2)!!.maxGainDb > LoudnessProfile.forMode(1)!!.maxGainDb)
    }
}
