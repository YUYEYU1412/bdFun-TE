package com.aritxonly.bdfun.core.domain.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class EbuR128MeterTest {
    private fun sine(
        sampleRate: Int, channels: Int, seconds: Double, frequency: Double, amplitude: Float,
        left: Float = amplitude, right: Float = amplitude,
    ): FloatArray {
        val frames = (sampleRate * seconds).toInt()
        val out = FloatArray(frames * channels)
        for (f in 0 until frames) {
            val t = f.toDouble() / sampleRate
            val s = sin(2.0 * PI * frequency * t).toFloat()
            if (channels == 1) {
                out[f] = s * left
            } else {
                out[f * channels] = s * left
                out[f * channels + 1] = s * right
            }
        }
        return out
    }

    private fun feed(meter: EbuR128Meter, samples: FloatArray, channels: Int) {
        meter.process(samples, samples.size / channels)
    }

    @Test fun mono1kSineAtMinus23DbfsReadsMinus23Lufs() {
        val meter = EbuR128Meter(48000, 1)
        // 峰值 0.1 → RMS ≈ -23 dBFS（EBU R128 参考电平）。
        feed(meter, sine(48000, 1, 2.0, 1000.0, 0.1f), 1)
        assertEquals(-23.0f, meter.integratedLoudness(), 0.4f)
        assertEquals(-23.0f, meter.momentaryLoudness(), 0.4f)
    }

    @Test fun stereoBothChannelsIsThreeLuLouderThanMono() {
        val meter = EbuR128Meter(48000, 2)
        feed(meter, sine(48000, 2, 2.0, 1000.0, 0.1f), 2)
        assertEquals(-20.0f, meter.integratedLoudness(), 0.4f)
    }

    @Test fun silenceAndTooShortInputAreNegativeInfinity() {
        val meter = EbuR128Meter(48000, 2)
        feed(meter, FloatArray(4800 * 2), 2)
        assertEquals(Float.NEGATIVE_INFINITY, meter.momentaryLoudness())
        assertEquals(Float.NEGATIVE_INFINITY, meter.integratedLoudness())
        // 只喂 100ms（不足 400ms）也不该给出瞬时响度。
        feed(meter, sine(48000, 2, 0.1, 1000.0, 0.1f), 2)
        assertEquals(Float.NEGATIVE_INFINITY, meter.momentaryLoudness())
    }

    @Test fun absoluteGateIgnoresSilenceAndRelativeGateIgnoresQuietBlocks() {
        val meter = EbuR128Meter(48000, 1)
        feed(meter, sine(48000, 1, 2.0, 1000.0, 0.1f), 1)   // -23 LUFS 段
        feed(meter, FloatArray(48000 * 2), 1)                // 静音段（绝对门限剔除）
        assertEquals(-23.0f, meter.integratedLoudness(), 0.5f)

        val gated = EbuR128Meter(48000, 1)
        feed(gated, sine(48000, 1, 2.0, 1000.0, 0.1f), 1)    // -23 LUFS
        feed(gated, sine(48000, 1, 2.0, 1000.0, 0.02f), 1)   // -37 LUFS（比前面低 14 LU，被相对门限剔除）
        assertEquals(-23.0f, gated.integratedLoudness(), 0.5f)
    }

    @Test fun kWeightingCoefficientsWorkAt44k1() {
        val meter = EbuR128Meter(44100, 1)
        feed(meter, sine(44100, 1, 2.0, 1000.0, 0.1f), 1)
        assertEquals(-23.0f, meter.integratedLoudness(), 0.5f)
    }

    @Test fun resetClearsMeasurementState() {
        val meter = EbuR128Meter(48000, 2)
        feed(meter, sine(48000, 2, 1.0, 1000.0, 0.1f), 2)
        assertTrue(meter.momentaryLoudness().isFinite())
        meter.reset()
        assertEquals(Float.NEGATIVE_INFINITY, meter.momentaryLoudness())
        assertEquals(Float.NEGATIVE_INFINITY, meter.integratedLoudness())
    }

    @Test fun loudnessMatchesPowerLawAcrossLevels() {
        fun measure(amplitude: Float): Float {
            val meter = EbuR128Meter(48000, 1)
            feed(meter, sine(48000, 1, 1.5, 1000.0, amplitude), 1)
            return meter.integratedLoudness()
        }
        val quiet = measure(0.05f)
        val loud = measure(0.1f)
        // 幅度翻倍 = +6.02 dB。
        assertEquals(6.02f, loud - quiet, 0.3f)
    }
}
