package com.aritxonly.bdfun.core.domain.audio

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class VoiceEnhanceDspTest {
    private val sampleRate = 48000

    private fun stereo(seconds: Double, frequency: Double, left: (Float) -> Float, right: (Float) -> Float): FloatArray {
        val frames = (sampleRate * seconds).toInt()
        val out = FloatArray(frames * 2)
        for (f in 0 until frames) {
            val s = sin(2.0 * PI * frequency * f / sampleRate).toFloat()
            out[f * 2] = left(s)
            out[f * 2 + 1] = right(s)
        }
        return out
    }

    private fun rms(samples: FloatArray, startFrame: Int): Double {
        var sum = 0.0
        var count = 0
        for (i in startFrame * 2 until samples.size) {
            sum += samples[i].toDouble() * samples[i]
            count++
        }
        return sqrt(sum / count)
    }

    private fun ratioAfterSettling(input: FloatArray, frequency: Double, left: (Float) -> Float, right: (Float) -> Float): Double {
        val copy = input.copyOf()
        VoiceEnhanceDsp(sampleRate, 2).process(copy, copy.size / 2)
        val settledFrame = (sampleRate * 0.3).toInt()
        val out = rms(copy, settledFrame)
        val src = FloatArray(copy.size)
        val frames = copy.size / 2
        for (f in 0 until frames) {
            val s = sin(2.0 * PI * frequency * f / sampleRate).toFloat()
            src[f * 2] = left(s)
            src[f * 2 + 1] = right(s)
        }
        return out / rms(src, settledFrame)
    }

    @Test fun sideChannelIsAttenuatedAndCenterIsKept() {
        val sideOnly = ratioAfterSettling(stereo(1.0, 1000.0, { it * 0.2f }, { -it * 0.2f }), 1000.0, { it * 0.2f }, { -it * 0.2f })
        assertTrue("纯侧向（反相）信号应被衰减，实际 $sideOnly", sideOnly < 0.7)
        val center = ratioAfterSettling(stereo(1.0, 1000.0, { it * 0.02f }, { it * 0.02f }), 1000.0, { it * 0.02f }, { it * 0.02f })
        assertTrue("中置小声应被略微提升，实际 $center", center > 1.05)
    }

    @Test fun presenceBandIsBoostedRelativeToLowMid() {
        val lowMid = ratioAfterSettling(stereo(1.0, 400.0, { it * 0.02f }, { it * 0.02f }), 400.0, { it * 0.02f }, { it * 0.02f })
        val presence = ratioAfterSettling(stereo(1.0, 2500.0, { it * 0.02f }, { it * 0.02f }), 2500.0, { it * 0.02f }, { it * 0.02f })
        assertTrue("2.5kHz 提升应高于 400Hz（presence=$presence, lowMid=$lowMid）", presence > lowMid + 0.15)
    }

    @Test fun rumbleBelowHighPassIsStronglyAttenuated() {
        val rumble = ratioAfterSettling(stereo(1.0, 50.0, { it * 0.05f }, { it * 0.05f }), 50.0, { it * 0.05f }, { it * 0.05f })
        assertTrue("50Hz 低频轰鸣应被高通压下去，实际 $rumble", rumble < 0.6)
    }

    @Test fun loudSignalIsCompressedWhileQuietSignalIsBoosted() {
        val quiet = ratioAfterSettling(stereo(1.0, 1000.0, { it * 0.02f }, { it * 0.02f }), 1000.0, { it * 0.02f }, { it * 0.02f })
        val loud = ratioAfterSettling(stereo(1.0, 1000.0, { it * 0.5f }, { it * 0.5f }), 1000.0, { it * 0.5f }, { it * 0.5f })
        assertTrue("小声应被补偿提升，实际 $quiet", quiet > 1.05)
        assertTrue("大声应被压缩，实际 $loud", loud < 0.6)
    }

    @Test fun monoInputIsProcessedInPlace() {
        val frames = sampleRate
        val mono = FloatArray(frames) { sin(2.0 * PI * 1000.0 * it / sampleRate).toFloat() * 0.02f }
        VoiceEnhanceDsp(sampleRate, 1).process(mono, frames)
        var peak = 0f
        for (s in mono) if (kotlin.math.abs(s) > peak) peak = kotlin.math.abs(s)
        assertTrue("单声道输出不应削波且应有提升，peak=$peak", peak in 0.02f..0.9f)
    }

    @Test fun limiterKeepsOutputBelowCeiling() {
        val samples = stereo(0.5, 1000.0, { it * 0.95f }, { it * 0.95f })
        VoiceEnhanceDsp(sampleRate, 2).process(samples, samples.size / 2)
        var peak = 0f
        for (s in samples) if (kotlin.math.abs(s) > peak) peak = kotlin.math.abs(s)
        assertTrue("输出峰值应被限制在 0.95 以下，实际 $peak", peak <= 0.951f)
    }
}
