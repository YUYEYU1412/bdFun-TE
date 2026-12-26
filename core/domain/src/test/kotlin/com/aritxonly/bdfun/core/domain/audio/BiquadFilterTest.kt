package com.aritxonly.bdfun.core.domain.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class BiquadFilterTest {
    private val sampleRate = 48000

    private fun measureGain(filter: BiquadFilter, frequency: Double): Double {
        val frames = sampleRate
        val x = DoubleArray(frames) { sin(2.0 * PI * frequency * it / sampleRate) }
        val y = DoubleArray(frames) { filter.process(x[it]) }
        // 跳过前 0.2s 的瞬态，只比较稳态 RMS。
        val start = (sampleRate * 0.2).toInt()
        var sx = 0.0
        var sy = 0.0
        for (i in start until frames) {
            sx += x[i] * x[i]
            sy += y[i] * y[i]
        }
        return sqrt(sy / (frames - start)) / sqrt(sx / (frames - start))
    }

    @Test fun highPassKeepsPassbandAndCutsLowFrequency() {
        val hp = BiquadFilter.highPass(sampleRate, 100.0)
        val at1k = measureGain(hp, 1000.0)
        val at50 = measureGain(BiquadFilter.highPass(sampleRate, 100.0), 50.0)
        assertEquals(1.0, at1k, 0.05)
        assertTrue("50Hz 应被明显衰减，实际 $at50", at50 < 0.35)
    }

    @Test fun peakingBoostsAroundCenterOnly() {
        val center = measureGain(BiquadFilter.peaking(sampleRate, 2500.0, 1.0, 4.0), 2500.0)
        val far = measureGain(BiquadFilter.peaking(sampleRate, 2500.0, 1.0, 4.0), 200.0)
        assertEquals(1.585, center, 0.08) // +4 dB
        assertEquals(1.0, far, 0.05)
    }

    @Test fun highShelfBoostsHighFrequencyOnly() {
        val high = measureGain(BiquadFilter.highShelf(sampleRate, 6000.0, 2.0), 12000.0)
        val low = measureGain(BiquadFilter.highShelf(sampleRate, 6000.0, 2.0), 300.0)
        assertEquals(1.259, high, 0.06) // +2 dB
        assertEquals(1.0, low, 0.05)
    }
}
