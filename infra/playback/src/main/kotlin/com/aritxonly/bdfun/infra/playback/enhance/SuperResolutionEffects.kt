package com.aritxonly.bdfun.infra.playback.enhance

import android.content.Context
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.aritxonly.bdfun.core.domain.SuperResolutionPlan
import com.aritxonly.bdfun.core.domain.superResolutionPlan
import com.aritxonly.bdfun.core.model.video.SuperResolutionMode
import kotlin.math.pow

/**
 * 超分辨率视频效果（挂在 `ExoPlayer.setVideoEffects` 上）。
 *
 * 两段 GL 着色器串在 Media3 的 effect 管线里：
 * 1. [FsrEasuEffect]：FSR 1.0 EASU 边缘自适应放大，输出尺寸由 [superResolutionPlan] 决定
 *    （已经达到该档位像素上限的输入只做拷贝，不再放大）；
 * 2. [FsrRcasEffect]：FSR 1.0 RCAS 对比度自适应锐化，补回放大后的边缘细节。
 *
 * 关闭档返回空列表：不调用 `setVideoEffects`，完全走原来的解码直出路径。
 */
@OptIn(UnstableApi::class)
fun superResolutionEffects(mode: SuperResolutionMode): List<Effect> {
    if (mode == SuperResolutionMode.Off) return emptyList()
    return listOf(FsrEasuEffect(mode), FsrRcasEffect(mode))
}

@OptIn(UnstableApi::class)
private class FsrEasuEffect(private val mode: SuperResolutionMode) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        FsrEasuShaderProgram(mode, useHdr)
}

@OptIn(UnstableApi::class)
private class FsrRcasEffect(private val mode: SuperResolutionMode) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        FsrRcasShaderProgram(mode, useHdr)
}

/** EASU：按 [superResolutionPlan] 把输入放大到目标尺寸；不需要放大时原样拷贝。 */
@OptIn(UnstableApi::class)
private class FsrEasuShaderProgram(
    private val mode: SuperResolutionMode,
    useHdr: Boolean,
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {
    private val program = createProgram(FsrShaders.EASU_FRAGMENT)
    private var inputWidth = 0
    private var inputHeight = 0
    private var plan: SuperResolutionPlan? = null

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        this.inputWidth = inputWidth
        this.inputHeight = inputHeight
        val next = superResolutionPlan(mode, inputWidth, inputHeight)
        plan = next
        if (next == null || !next.upscales) return Size(inputWidth, inputHeight)
        return Size(next.outputWidth, next.outputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val next = plan ?: return
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            program.setFloatsUniform("uInputSize", floatArrayOf(inputWidth.toFloat(), inputHeight.toFloat()))
            program.setFloatsUniform("uOutputSize", floatArrayOf(next.outputWidth.toFloat(), next.outputHeight.toFloat()))
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, /* first= */ 0, /* count= */ 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }
}

/** RCAS：保持输入尺寸不变，只做对比度自适应锐化。 */
@OptIn(UnstableApi::class)
private class FsrRcasShaderProgram(
    private val mode: SuperResolutionMode,
    useHdr: Boolean,
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {
    private val program = createProgram(FsrShaders.RCAS_FRAGMENT)
    private var inputWidth = 0
    private var inputHeight = 0
    private var sharpness = 1f

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        this.inputWidth = inputWidth
        this.inputHeight = inputHeight
        // FSR 的 sharpness 是「halving 档数」：0 = 最强，数值越大越弱。
        sharpness = 2.0.pow(-(superResolutionPlan(mode, inputWidth, inputHeight)?.sharpnessStops ?: 0.5f).toDouble()).toFloat()
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            program.setFloatsUniform("uInputSize", floatArrayOf(inputWidth.toFloat(), inputHeight.toFloat()))
            program.setFloatUniform("uSharpness", sharpness)
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, /* first= */ 0, /* count= */ 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }
}

@OptIn(UnstableApi::class)
private fun createProgram(fragmentShader: String): GlProgram {
    val program = try {
        GlProgram(FsrShaders.VERTEX, fragmentShader)
    } catch (e: GlUtil.GlException) {
        throw VideoFrameProcessingException(e)
    }
    program.setBufferAttribute(
        "aFramePosition",
        GlUtil.getNormalizedCoordinateBounds(),
        GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
    )
    val identity = GlUtil.create4x4IdentityMatrix()
    program.setFloatsUniform("uTransformationMatrix", identity)
    program.setFloatsUniform("uTexTransformationMatrix", identity)
    return program
}
