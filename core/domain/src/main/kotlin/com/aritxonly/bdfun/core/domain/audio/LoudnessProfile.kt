package com.aritxonly.bdfun.core.domain.audio

/**
 * 响度均衡档位（设置里的「响度均衡」下拉：关闭 / 标准 / 强）。
 *
 * 参数对齐 EBU R128 的常见目标：标准档 -16 LUFS、强档 -14 LUFS（接近流媒体平台的统一响度）；
 * 增益上下限防止对极小声/极响片段过度处理；[limiterCeilingDb] 是削波保护上限（-1 dBFS）。
 */
data class LoudnessProfile(
    val targetLufs: Float,
    val minGainDb: Float,
    val maxGainDb: Float,
    /** 需要把增益压下来时的收敛时间常数（毫秒）。 */
    val attackMs: Float,
    /** 需要把增益抬上去时的收敛时间常数（毫秒）。 */
    val releaseMs: Float,
    val limiterCeilingDb: Float = -1f,
) {
    val limiterCeilingLinear: Float get() = Math.pow(10.0, limiterCeilingDb / 20.0).toFloat()

    companion object {
        /** 1 = 标准：-16 LUFS，-12 ~ +9 dB，80ms / 500ms。 */
        val Standard = LoudnessProfile(
            targetLufs = -16f, minGainDb = -12f, maxGainDb = 9f, attackMs = 80f, releaseMs = 500f,
        )

        /** 2 = 强：-14 LUFS，-15 ~ +15 dB，更快的收敛（40ms / 300ms）。 */
        val Strong = LoudnessProfile(
            targetLufs = -14f, minGainDb = -15f, maxGainDb = 15f, attackMs = 40f, releaseMs = 300f,
        )

        /** 0 / 未知 → null（不挂处理器）。 */
        fun forMode(mode: Int): LoudnessProfile? = when (mode) {
            1 -> Standard
            2 -> Strong
            else -> null
        }
    }
}
