package com.aritxonly.bdfun.core.domain.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 二阶 IIR（biquad）滤波器，RBJ Audio EQ Cookbook 系数，转置直接 II 型、双精度状态。
 *
 * 系数按 a0 归一化（a0 = 1），所以每采样只需要 5 次乘加，适合放进 Media3 的音频处理器链。
 */
class BiquadFilter(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a1: Double,
    val a2: Double,
) {
    private var z1 = 0.0
    private var z2 = 0.0

    fun process(x: Double): Double {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    fun process(x: Float): Float = process(x.toDouble()).toFloat()

    fun reset() {
        z1 = 0.0
        z2 = 0.0
    }

    companion object {
        private const val DEFAULT_Q = 0.7071067811865476

        /** 二阶高通（默认 Butterworth Q）。 */
        fun highPass(sampleRate: Int, frequency: Double, q: Double = DEFAULT_Q): BiquadFilter {
            val w0 = 2.0 * PI * frequency / sampleRate
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            return BiquadFilter(
                b0 = ((1.0 + cosW) / 2.0) / a0,
                b1 = (-(1.0 + cosW)) / a0,
                b2 = ((1.0 + cosW) / 2.0) / a0,
                a1 = (-2.0 * cosW) / a0,
                a2 = (1.0 - alpha) / a0,
            )
        }

        /** 峰值均衡：在 [frequency] 处提升/衰减 [gainDb]。 */
        fun peaking(sampleRate: Int, frequency: Double, q: Double, gainDb: Double): BiquadFilter {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * frequency / sampleRate
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha / a
            return BiquadFilter(
                b0 = (1.0 + alpha * a) / a0,
                b1 = (-2.0 * cosW) / a0,
                b2 = (1.0 - alpha * a) / a0,
                a1 = (-2.0 * cosW) / a0,
                a2 = (1.0 - alpha / a) / a0,
            )
        }

        /** 高架均衡：在 [frequency] 以上整体提升/衰减 [gainDb]。 */
        fun highShelf(sampleRate: Int, frequency: Double, gainDb: Double, slope: Double = 1.0): BiquadFilter {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * frequency / sampleRate
            val cosW = cos(w0)
            val alpha = sin(w0) / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
            val a0 = (a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha
            return BiquadFilter(
                b0 = (a * ((a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha)) / a0,
                b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW)) / a0,
                b2 = (a * ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha)) / a0,
                a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW)) / a0,
                a2 = ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha) / a0,
            )
        }
    }
}
