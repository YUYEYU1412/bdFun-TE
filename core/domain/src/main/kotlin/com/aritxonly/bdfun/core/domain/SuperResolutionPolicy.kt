package com.aritxonly.bdfun.core.domain

import com.aritxonly.bdfun.core.model.video.SuperResolutionMode
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 一次超分渲染计划：输出纹理尺寸 + RCAS 锐化强度（stops）。
 *
 * [scale] <= 1 表示不放大（输入已经达到该档位的像素上限），只做 RCAS 锐化。
 */
data class SuperResolutionPlan(
    val outputWidth: Int,
    val outputHeight: Int,
    val scale: Float,
    val sharpnessStops: Float,
) {
    val upscales: Boolean get() = scale > 1.001f
}

/** 画质档最多输出到 1440p（2560x1440），效率档最多输出到 1080p（1920x1080）。 */
const val SUPER_RESOLUTION_QUALITY_MAX_PIXELS = 2560L * 1440L
const val SUPER_RESOLUTION_EFFICIENCY_MAX_PIXELS = 1920L * 1080L

private const val QUALITY_TARGET_SCALE = 2f
private const val EFFICIENCY_TARGET_SCALE = 1.5f
private const val QUALITY_SHARPNESS_STOPS = 0.2f
private const val EFFICIENCY_SHARPNESS_STOPS = 0.5f

/**
 * 按档位与输入分辨率计算超分计划。
 *
 * - 画质：目标 2 倍放大（720p → 1440p、1080p → 1440p），输出像素上限 1440p；超过上限时只放大到上限。
 * - 效率：目标 1.5 倍放大（720p → 1080p），输出像素上限 1080p；1080p 及以上只做 RCAS 锐化。
 * - 关闭 / 非法尺寸返回 null（不挂任何 GL 效果，零开销）。
 *
 * 上限压在 1440p 以内是为了在手机上稳住 60fps：EASU 每个输出像素要采 12 个纹素，
 * 4K 输出的纹理填充量是 1440p 的 2.25 倍，中端 GPU 会掉帧。
 */
fun superResolutionPlan(mode: SuperResolutionMode, width: Int, height: Int): SuperResolutionPlan? {
    if (mode == SuperResolutionMode.Off || width <= 0 || height <= 0) return null
    val target = when (mode) {
        SuperResolutionMode.Quality -> QUALITY_TARGET_SCALE
        SuperResolutionMode.Efficiency -> EFFICIENCY_TARGET_SCALE
        SuperResolutionMode.Off -> return null
    }
    val maxPixels = when (mode) {
        SuperResolutionMode.Quality -> SUPER_RESOLUTION_QUALITY_MAX_PIXELS
        SuperResolutionMode.Efficiency -> SUPER_RESOLUTION_EFFICIENCY_MAX_PIXELS
        SuperResolutionMode.Off -> return null
    }
    val pixels = width.toLong() * height
    val maxScale = sqrt(maxPixels.toDouble() / pixels).toFloat()
    val scale = min(target, maxScale).coerceAtLeast(1f)
    val outputWidth = (width * scale).roundToInt().coerceAtLeast(width)
    val outputHeight = (height * scale).roundToInt().coerceAtLeast(height)
    val sharpness = when (mode) {
        SuperResolutionMode.Quality -> QUALITY_SHARPNESS_STOPS
        SuperResolutionMode.Efficiency -> EFFICIENCY_SHARPNESS_STOPS
        SuperResolutionMode.Off -> return null
    }
    return SuperResolutionPlan(outputWidth, outputHeight, scale, sharpness)
}
