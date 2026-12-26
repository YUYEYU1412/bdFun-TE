package com.aritxonly.bdfun.core.domain.audio

import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.tan

/**
 * EBU R128 / ITU-R BS.1770-4 响度计。
 *
 * 链路：K-weighting（高架预滤波 + RLB 高通）→ 每 100ms 一个子块，4 个子块（400ms）组成一个测量块 →
 * 按通道加权能量换算 LUFS（`-0.691 + 10·log10(Σ G_ch · 均方值)`）。
 * - [momentaryLoudness]：最近 400ms 的瞬时响度，播放器的响度均衡处理器用它做动态增益；
 * - [integratedLoudness]：带绝对门限（-70 LUFS）与相对门限（-10 LU）的整体响度，用于测试/整段测量。
 *
 * 系数与门限算法对齐 libebur128（MIT）：48kHz 用标准表值，其他采样率按同一组模拟原型系数换算。
 */
class EbuR128Meter(val sampleRate: Int, val channelCount: Int) {
    private val preFilters: Array<BiquadFilter>
    private val rlbFilters: Array<BiquadFilter>
    private val subBlockFrames: Int
    /** 4 个 100ms 子块的各通道能量环形缓冲。 */
    private val ring = Array(channelCount) { DoubleArray(RingSize) }
    private val current = DoubleArray(channelCount)
    private var currentFrames = 0
    private var ringHead = 0
    private var filledSubBlocks = 0
    private var lastEnergy = 0.0
    private val blockEnergies = ArrayList<Double>()

    init {
        require(sampleRate > 0) { "sampleRate 必须为正" }
        require(channelCount > 0) { "channelCount 必须为正" }
        val (pre, rlb) = coefficients(sampleRate)
        preFilters = Array(channelCount) { BiquadFilter(pre.b0, pre.b1, pre.b2, pre.a1, pre.a2) }
        rlbFilters = Array(channelCount) { BiquadFilter(rlb.b0, rlb.b1, rlb.b2, rlb.a1, rlb.a2) }
        subBlockFrames = max(1, sampleRate / 10)
    }

    /** 输入交错排列的浮点样本（范围约 ±1）。 */
    fun process(interleaved: FloatArray, frames: Int) {
        var offset = 0
        var remaining = frames
        while (remaining > 0) {
            val chunk = min(remaining, subBlockFrames - currentFrames)
            for (f in 0 until chunk) {
                val base = (offset + f) * channelCount
                for (ch in 0 until channelCount) {
                    val weighted = rlbFilters[ch].process(preFilters[ch].process(interleaved[base + ch].toDouble()))
                    current[ch] += weighted * weighted
                }
            }
            currentFrames += chunk
            offset += chunk
            remaining -= chunk
            if (currentFrames == subBlockFrames) finishSubBlock()
        }
    }

    /** 最近 400ms 的瞬时响度（LUFS）；数据不足 400ms 或静音时为负无穷。 */
    fun momentaryLoudness(): Float =
        if (filledSubBlocks < RingSize) Float.NEGATIVE_INFINITY else loudnessOf(lastEnergy)

    /** 带绝对门限（-70 LUFS）与相对门限（-10 LU）的整体响度（LUFS）。 */
    fun integratedLoudness(): Float {
        if (blockEnergies.isEmpty()) return Float.NEGATIVE_INFINITY
        // loudness = -0.691 + 10·log10(E) → E = 10^((loudness + 0.691) / 10)
        val absThreshold = 10.0.pow((-70.0 + 0.691) / 10.0)
        var sum = 0.0
        var count = 0
        for (energy in blockEnergies) if (energy > absThreshold) {
            sum += energy
            count++
        }
        if (count == 0) return Float.NEGATIVE_INFINITY
        // 相对门限：比绝对门限内的平均能量低 10 LU（能量 ×0.1）。
        val relativeThreshold = (sum / count) * 0.1
        var gatedSum = 0.0
        var gatedCount = 0
        for (energy in blockEnergies) if (energy > absThreshold && energy > relativeThreshold) {
            gatedSum += energy
            gatedCount++
        }
        if (gatedCount == 0) return Float.NEGATIVE_INFINITY
        return loudnessOf(gatedSum / gatedCount)
    }

    fun reset() {
        preFilters.forEach(BiquadFilter::reset)
        rlbFilters.forEach(BiquadFilter::reset)
        ring.forEach { it.fill(0.0) }
        current.fill(0.0)
        currentFrames = 0
        ringHead = 0
        filledSubBlocks = 0
        lastEnergy = 0.0
        blockEnergies.clear()
    }

    private fun finishSubBlock() {
        ringHead = (ringHead + 1) % RingSize
        for (ch in 0 until channelCount) ring[ch][ringHead] = current[ch]
        current.fill(0.0)
        currentFrames = 0
        if (filledSubBlocks < RingSize) filledSubBlocks++
        if (filledSubBlocks == RingSize) {
            val frames = subBlockFrames.toDouble() * RingSize
            var energy = 0.0
            for (ch in 0 until channelCount) {
                var sum = 0.0
                for (k in 0 until RingSize) sum += ring[ch][k]
                energy += sum / frames
            }
            lastEnergy = energy
            blockEnergies += energy
        }
    }

    private fun loudnessOf(energy: Double): Float =
        if (energy <= 1e-12) Float.NEGATIVE_INFINITY else (-0.691 + 10.0 * log10(energy)).toFloat()

    private fun coefficients(sampleRate: Int): Pair<BiquadFilter, BiquadFilter> {
        if (sampleRate == 48000) {
            // ITU-R BS.1770-4 表 1/表 2 的 48kHz 标准系数。
            val pre = BiquadFilter(
                1.53512485958697, -2.69169618940638, 1.19839281085285, -1.69065929318241, 0.73248077421585,
            )
            val rlb = BiquadFilter(1.0, -2.0, 1.0, -1.99004745483398, 0.99007225036621)
            return pre to rlb
        }
        val k1 = tan(PI * 1681.974450955533 / sampleRate)
        val q1 = 0.7071752369554196
        val vh = 10.0.pow(3.999843853973347 / 20.0)
        val vb = vh.pow(0.4996667741545416)
        val a0 = 1.0 + k1 / q1 + k1 * k1
        val pre = BiquadFilter(
            b0 = (vh + vb * k1 / q1 + k1 * k1) / a0,
            b1 = 2.0 * (k1 * k1 - vh) / a0,
            b2 = (vh - vb * k1 / q1 + k1 * k1) / a0,
            a1 = 2.0 * (k1 * k1 - 1.0) / a0,
            a2 = (1.0 - k1 / q1 + k1 * k1) / a0,
        )
        val k2 = tan(PI * 38.13547087602444 / sampleRate)
        val q2 = 0.5003270373238773
        val d = 1.0 + k2 / q2 + k2 * k2
        val rlb = BiquadFilter(
            b0 = 1.0,
            b1 = -2.0,
            b2 = 1.0,
            a1 = 2.0 * (k2 * k2 - 1.0) / d,
            a2 = (1.0 - k2 / q2 + k2 * k2) / d,
        )
        return pre to rlb
    }

    private companion object {
        /** 400ms / 100ms = 4 个子块。 */
        const val RingSize = 4
    }
}
