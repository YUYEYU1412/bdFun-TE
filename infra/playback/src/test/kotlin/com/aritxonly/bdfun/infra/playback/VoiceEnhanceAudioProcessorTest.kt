@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.aritxonly.bdfun.infra.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class VoiceEnhanceAudioProcessorTest {
    private val sampleRate = 48_000

    private fun processor(encoding: Int = C.ENCODING_PCM_FLOAT, channels: Int = 2) =
        VoiceEnhanceAudioProcessor().apply {
            configure(AudioProcessor.AudioFormat(sampleRate, channels, encoding))
        }

    private fun stereo(seconds: Double, amplitude: Float, invertRight: Boolean = false): FloatArray {
        val frames = (sampleRate * seconds).toInt()
        return FloatArray(frames * 2) { i ->
            val s = (sin(2.0 * PI * 1000.0 * (i / 2) / sampleRate) * amplitude).toFloat()
            if (i % 2 == 1 && invertRight) -s else s
        }
    }

    private fun encode(samples: FloatArray, encoding: Int): ByteBuffer {
        val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        return ByteBuffer.allocateDirect(samples.size * bytesPerSample).order(ByteOrder.nativeOrder()).apply {
            for (s in samples) {
                if (encoding == C.ENCODING_PCM_FLOAT) putFloat(s) else putShort((s * 32767f).toInt().toShort())
            }
            flip()
        }
    }

    private fun run(
        processor: VoiceEnhanceAudioProcessor, samples: FloatArray, encoding: Int = C.ENCODING_PCM_FLOAT,
    ): FloatArray {
        processor.queueInput(encode(samples, encoding))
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

    private fun rms(samples: FloatArray, fromIndex: Int = 0): Double {
        var sum = 0.0
        var count = 0
        for (i in fromIndex until samples.size) {
            sum += samples[i].toDouble() * samples[i]
            count++
        }
        return sqrt(sum / count.coerceAtLeast(1))
    }

    @Test fun sideSignalIsAttenuatedWhileCenterIsKept() {
        val processor = processor()
        val side = stereo(0.6, 0.2f, invertRight = true)
        val out = run(processor, side)
        val settled = (sampleRate * 0.3).toInt() * 2
        val ratio = rms(out, settled) / rms(side, settled)
        assertTrue("反相信号（纯侧向）应被衰减，ratio=$ratio", ratio < 0.7)
    }

    @Test fun pcm16InputRoundTripsAndStaysWithinCeiling() {
        val processor = processor(C.ENCODING_PCM_16BIT)
        val input = stereo(0.5, 0.5f)
        val out = run(processor, input, C.ENCODING_PCM_16BIT)
        assertTrue(out.isNotEmpty())
        val peak = out.maxOfOrNull { abs(it) } ?: 0f
        assertTrue("输出峰值应限制在 0.95 以下，peak=$peak", peak <= 0.951f)
    }

    @Test fun multichannelFormatIsBypassed() {
        val processor = processor(C.ENCODING_PCM_FLOAT, channels = 6)
        assertFalse("超过立体声的声道数应旁路", processor.isActive())
    }

    @Test fun stereoFormatIsActive() {
        assertTrue(processor().isActive())
    }

    @Test(expected = AudioProcessor.UnhandledAudioFormatException::class)
    fun unsupportedEncodingIsRejected() {
        processor(C.ENCODING_PCM_8BIT)
    }
}
