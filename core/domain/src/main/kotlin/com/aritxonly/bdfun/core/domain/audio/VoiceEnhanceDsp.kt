package com.aritxonly.bdfun.core.domain.audio

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/**
 * 人声/对白增强 DSP（简单版 dialogue enhancement，不依赖模型文件）：
 *
 * 1. 中置提取：M/S 分解，中置（对白/人声）保留并略提升，侧向（环境声/宽声场）衰减；
 * 2. 人声频段 EQ（只作用在中置）：100Hz 高通去掉低频轰鸣，2.5kHz +4dB 提清晰度，6kHz 高架 +2dB；
 * 3. 轻度压缩（只作用在中置）：-24 dBFS 阈值、3:1、5ms/150ms，配 +1.5 dB 补偿增益；
 * 4. 输出峰值限制：瞬时压到 0.95 以下，避免叠加提升后削波。
 *
 * 只支持单声道与立体声；其他声道数由调用方旁路。
 */
class VoiceEnhanceDsp(val sampleRate: Int, val channelCount: Int) {
    private val highPass = BiquadFilter.highPass(sampleRate, HIGH_PASS_HZ)
    private val presence = BiquadFilter.peaking(sampleRate, PRESENCE_HZ, PRESENCE_Q, PRESENCE_GAIN_DB)
    private val air = BiquadFilter.highShelf(sampleRate, AIR_HZ, AIR_GAIN_DB)

    private val attackCoef = 1.0 - exp(-1.0 / (ATTACK_MS / 1000.0 * sampleRate))
    private val releaseCoef = 1.0 - exp(-1.0 / (RELEASE_MS / 1000.0 * sampleRate))
    private val gainSmoothCoef = 1.0 - exp(-1.0 / (GAIN_SMOOTH_MS / 1000.0 * sampleRate))
    private val limiterReleaseCoef = 1.0 - exp(-1.0 / (LIMITER_RELEASE_MS / 1000.0 * sampleRate))
    private var envelope = 0.0
    private var gainDb = 0.0
    private var limiterGain = 1.0

    init {
        require(sampleRate > 0) { "sampleRate 必须为正" }
        require(channelCount in 1..2) { "只支持单声道/立体声" }
    }

    /** 原地处理交错排列的浮点样本（范围约 ±1）。 */
    fun process(interleaved: FloatArray, frames: Int) {
        for (frame in 0 until frames) {
            val base = frame * channelCount
            val left = interleaved[base].toDouble()
            val right = if (channelCount == 2) interleaved[base + 1].toDouble() else left
            val mid = (left + right) * 0.5
            val side = (left - right) * 0.5
            val voiced = air.process(presence.process(highPass.process(mid)))
            val gain = compressorGain(voiced)
            val outMid = voiced * gain * MID_BOOST
            val outSide = side * SIDE_GAIN
            var outLeft = outMid + outSide
            var outRight = outMid - outSide
            val peak = max(abs(outLeft), abs(outRight))
            val target = if (peak > CEILING) CEILING / peak else 1.0
            limiterGain = if (target < limiterGain) target else limiterGain + (target - limiterGain) * limiterReleaseCoef
            outLeft *= limiterGain
            outRight *= limiterGain
            if (channelCount == 2) {
                interleaved[base] = outLeft.toFloat()
                interleaved[base + 1] = outRight.toFloat()
            } else {
                interleaved[base] = outLeft.toFloat()
            }
        }
    }

    fun reset() {
        highPass.reset()
        presence.reset()
        air.reset()
        envelope = 0.0
        gainDb = 0.0
        limiterGain = 1.0
    }

    private fun compressorGain(sample: Double): Double {
        val level = abs(sample)
        envelope = if (level > envelope) {
            envelope + (level - envelope) * attackCoef
        } else {
            envelope + (level - envelope) * releaseCoef
        }
        val levelDb = 20.0 * log10(envelope.coerceAtLeast(1e-6))
        val targetDb = if (levelDb > THRESHOLD_DB) (THRESHOLD_DB - levelDb) * (1.0 - 1.0 / RATIO) else 0.0
        gainDb += (targetDb - gainDb) * gainSmoothCoef
        return 10.0.pow((gainDb + MAKEUP_DB) / 20.0)
    }

    private companion object {
        const val HIGH_PASS_HZ = 100.0
        const val PRESENCE_HZ = 2500.0
        const val PRESENCE_Q = 1.0
        const val PRESENCE_GAIN_DB = 4.0
        const val AIR_HZ = 6000.0
        const val AIR_GAIN_DB = 2.0
        const val SIDE_GAIN = 0.55
        const val MID_BOOST = 1.15
        const val THRESHOLD_DB = -24.0
        const val RATIO = 3.0
        const val MAKEUP_DB = 1.5
        const val ATTACK_MS = 5.0
        const val RELEASE_MS = 150.0
        const val GAIN_SMOOTH_MS = 15.0
        const val LIMITER_RELEASE_MS = 50.0
        const val CEILING = 0.95
    }
}
