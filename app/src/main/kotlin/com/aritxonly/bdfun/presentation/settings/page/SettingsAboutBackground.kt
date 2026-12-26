/*
 * 关于页极光背景，对齐 Megurine TE 的 AuroraBackground 实现：
 * RuntimeShader 驱动的 4 光斑柔和渐变 + 缓慢色板轮转 + 深浅主题插值。
 */
package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.design.Motion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import top.yukonga.miuix.kmp.material.RuntimeShader
import top.yukonga.miuix.kmp.material.asBrush
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val AURORA_FRAG = """
    uniform vec2 uResolution;
    uniform float uAnimTime;
    uniform vec4 uBound;
    uniform float uTranslateY;
    uniform vec3 uPoints[4];
    uniform vec2 uPointsAnim[4];
    uniform vec4 uColors[4];
    uniform float uAlphaMulti;
    uniform float uNoiseScale;
    uniform float uPointRadiusMulti;
    uniform float uSaturateOffset;
    uniform float uLightOffset;

    vec3 rgb2hsv(vec3 c) {
        vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
        vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
        vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
        float d = q.x - min(q.w, q.y);
        float e = 1.0e-10;
        return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
    }

    vec3 hsv2rgb(vec3 c) {
        vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
        vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
        return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
    }

    float hash(vec2 p) {
        vec3 p3 = fract(vec3(p.xyx) * 0.13);
        p3 += dot(p3, p3.yzx + 3.333);
        return fract((p3.x + p3.y) * p3.z);
    }

    float perlin(vec2 x) {
        vec2 i = floor(x); vec2 f = fract(x);
        float a = hash(i); float b = hash(i + vec2(1.0, 0.0));
        float c = hash(i + vec2(0.0, 1.0)); float d = hash(i + vec2(1.0, 1.0));
        vec2 u = f * f * (3.0 - 2.0 * f);
        return mix(a, b, u.x) + (c - a) * u.y * (1.0 - u.x) + (d - b) * u.x * u.y;
    }

    float gradientNoise(in vec2 uv) {
        return fract(52.9829189 * fract(dot(uv, vec2(0.06711056, 0.00583715))));
    }

    vec4 main(vec2 fragCoord) {
        vec2 vUv = fragCoord / uResolution;
        vUv.y = 1.0 - vUv.y;
        vec2 uv = vUv;
        uv -= vec2(0.0, uTranslateY);
        uv.xy -= uBound.xy;
        uv.xy /= uBound.zw;
        vec4 color = vec4(0.0);
        float noiseValue = perlin(vUv * uNoiseScale + vec2(-uAnimTime, -uAnimTime));
        for (int i = 0; i < 4; i++) {
            vec4 pointColor = uColors[i];
            pointColor.rgb *= pointColor.a;
            vec2 point = uPointsAnim[i];
            float rad = uPoints[i].z * uPointRadiusMulti;
            float d = distance(uv, point);
            float pct = smoothstep(rad, 0.0, d);
            color.rgb = mix(color.rgb, pointColor.rgb, pct);
            color.a = mix(color.a, pointColor.a, pct);
        }
        float oppositeNoise = smoothstep(0.0, 1.0, noiseValue);
        color.rgb /= color.a;
        vec3 hsv = rgb2hsv(color.rgb);
        hsv.y = mix(hsv.y, 0.0, oppositeNoise * uSaturateOffset);
        color.rgb = hsv2rgb(hsv);
        color.rgb += oppositeNoise * uLightOffset;
        color.a = clamp(color.a, 0.0, 1.0);
        color.a *= uAlphaMulti;
        color += (10.0 / 255.0) * gradientNoise(fragCoord.xy) - (5.0 / 255.0);
        return vec4(color.rgb * color.a, color.a);
    }
"""

@Composable
internal fun SettingsAboutAuroraBackground(
    modifier: Modifier = Modifier,
    animationsEnabled: Boolean = true,
) {
    val surface = MiuixTheme.colorScheme.surface
    val darkTarget = if (surface.luminance() < 0.5f) 1f else 0f
    val mix by animateFloatAsState(
        targetValue = darkTarget,
        animationSpec = Motion.tween(420, easing = FastOutSlowInEasing),
        label = "aboutAuroraDarkMix",
    )

    val colorStage = remember { Animatable(0f) }
    LaunchedEffect(animationsEnabled) {
        if (animationsEnabled) animateAboutAuroraColorStage(colorStage, mix)
    }

    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animationsEnabled) {
        if (animationsEnabled) tickAboutAuroraClock(clock)
    }

    val shader = remember { RuntimeShader(AURORA_FRAG) }
    val brush = remember(shader) { shader.asBrush() }
    val colors = remember { FloatArray(16) }
    val pointsAnim = remember { FloatArray(8) }
    val bound = remember { FloatArray(4) }
    val resolution = remember { FloatArray(2) }

    Canvas(modifier = modifier) {
        drawRect(surface)
        drawAboutAurora(shader, brush, colorStage.value, clock.floatValue, mix,
            colors, pointsAnim, bound, resolution)
    }
}

private suspend fun CoroutineScope.animateAboutAuroraColorStage(
    colorStage: Animatable<Float, AnimationVector1D>, mix: Float,
) {
    var target = floor(colorStage.value) + 1f
    while (isActive) {
        val period = AboutAuroraPresets.Light.colorInterpPeriod +
            (AboutAuroraPresets.Dark.colorInterpPeriod - AboutAuroraPresets.Light.colorInterpPeriod) * mix
        delay((period * 500).toLong())
        colorStage.animateTo(target, Motion.spring(dampingRatio = 0.9f, stiffness = 35f))
        target += 1f
    }
}

private suspend fun CoroutineScope.tickAboutAuroraClock(clock: MutableState<Float>) {
    val origin = withFrameNanos { it }
    var last = origin
    val minDelta = 1_000_000_000L / 60L
    while (isActive) {
        val now = withFrameNanos { it }
        if (now - last < minDelta) continue
        last = now
        clock.value = (now - origin) / 1_000_000_000f
    }
}

private fun DrawScope.drawAboutAurora(
    shader: RuntimeShader, brush: androidx.compose.ui.graphics.Brush,
    stage: Float, time: Float, mix: Float,
    colors: FloatArray, pointsAnim: FloatArray, bound: FloatArray, resolution: FloatArray,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    blendAboutAuroraPalette(AboutAuroraPresets.Light, AboutAuroraPresets.Dark, stage, mix, colors)
    val points = AboutAuroraPresets.Light.points
    val offset = AboutAuroraPresets.Light.pointOffset +
        (AboutAuroraPresets.Dark.pointOffset - AboutAuroraPresets.Light.pointOffset) * mix
    for (i in 0 until 4) {
        val srcX = points[i * 3]
        val srcY = points[i * 3 + 1]
        val animX = srcX + sin(time + srcY) * offset
        val animY = srcY + cos(time + animX) * offset
        pointsAnim[i * 2] = animX
        pointsAnim[i * 2 + 1] = animY
    }

    val heightRatio = 0.8f
    if (w <= h) {
        bound[0] = 0f; bound[1] = 1f - heightRatio; bound[2] = 1f; bound[3] = heightRatio
    } else {
        val aspect = w / h
        val centerY = 1f - heightRatio / 2f
        bound[0] = 0f; bound[1] = centerY - aspect / 2f; bound[2] = 1f; bound[3] = aspect
    }
    resolution[0] = w
    resolution[1] = h

    shader.setFloatUniform("uResolution", resolution)
    shader.setFloatUniform("uBound", bound)
    shader.setFloatUniform("uColors", colors)
    shader.setFloatUniform("uPoints", points)
    shader.setFloatUniform("uPointsAnim", pointsAnim)
    shader.setFloatUniform("uAnimTime", time)
    shader.setFloatUniform("uTranslateY", 0f)
    shader.setFloatUniform("uNoiseScale", 1.5f)
    shader.setFloatUniform("uPointRadiusMulti", 1f)
    shader.setFloatUniform("uAlphaMulti", 1f)
    shader.setFloatUniform("uLightOffset", 0.1f * (1f - mix))
    shader.setFloatUniform("uSaturateOffset", 0.2f + (0.17f - 0.2f) * mix)
    drawRect(brush)
}

private class AboutAuroraPreset(
    val points: FloatArray,
    val colors1: FloatArray,
    val colors2: FloatArray,
    val colors3: FloatArray,
    val colorInterpPeriod: Float,
    val pointOffset: Float,
)

private object AboutAuroraPresets {
    val Light = AboutAuroraPreset(
        points = floatArrayOf(0.8f, 0.2f, 1.0f, 0.8f, 0.9f, 1.0f, 0.2f, 0.9f, 1.0f, 0.2f, 0.2f, 1.0f),
        colors1 = floatArrayOf(
            1.0f, 0.9f, 0.94f, 1.0f, 1.0f, 0.84f, 0.89f, 1.0f, 0.97f, 0.73f, 0.82f, 1.0f, 0.64f, 0.65f, 0.98f, 1.0f,
        ),
        colors2 = floatArrayOf(
            0.58f, 0.74f, 1.0f, 1.0f, 1.0f, 0.9f, 0.93f, 1.0f, 0.74f, 0.76f, 1.0f, 1.0f, 0.97f, 0.77f, 0.84f, 1.0f,
        ),
        colors3 = floatArrayOf(
            0.98f, 0.86f, 0.9f, 1.0f, 0.6f, 0.73f, 0.98f, 1.0f, 0.92f, 0.93f, 1.0f, 1.0f, 0.56f, 0.69f, 1.0f, 1.0f,
        ),
        colorInterpPeriod = 5.0f,
        pointOffset = 0.2f,
    )

    val Dark = AboutAuroraPreset(
        points = floatArrayOf(0.8f, 0.2f, 1.0f, 0.8f, 0.9f, 1.0f, 0.2f, 0.9f, 1.0f, 0.2f, 0.2f, 1.0f),
        colors1 = floatArrayOf(
            0.2f, 0.06f, 0.88f, 0.4f, 0.3f, 0.14f, 0.55f, 0.5f, 0.0f, 0.64f, 0.96f, 0.5f, 0.11f, 0.16f, 0.83f, 0.4f,
        ),
        colors2 = floatArrayOf(
            0.07f, 0.15f, 0.79f, 0.5f, 0.62f, 0.21f, 0.67f, 0.5f, 0.06f, 0.25f, 0.84f, 0.5f, 0.0f, 0.2f, 0.78f, 0.5f,
        ),
        colors3 = floatArrayOf(
            0.58f, 0.3f, 0.74f, 0.4f, 0.27f, 0.18f, 0.6f, 0.5f, 0.66f, 0.26f, 0.62f, 0.5f, 0.12f, 0.16f, 0.7f, 0.6f,
        ),
        colorInterpPeriod = 8.0f,
        pointOffset = 0.4f,
    )
}

private fun aboutAuroraPalette(preset: AboutAuroraPreset, index: Int): FloatArray = when (index.mod(4)) {
    1 -> preset.colors1
    3 -> preset.colors3
    else -> preset.colors2
}

private fun blendAboutAuroraPalette(
    light: AboutAuroraPreset,
    dark: AboutAuroraPreset,
    stage: Float,
    mix: Float,
    out: FloatArray,
) {
    val base = floor(stage).toInt()
    val fraction = stage - base
    val lightStart = aboutAuroraPalette(light, base)
    val lightEnd = aboutAuroraPalette(light, base + 1)
    val darkStart = aboutAuroraPalette(dark, base)
    val darkEnd = aboutAuroraPalette(dark, base + 1)
    for (i in 0 until 16) {
        val l = lightStart[i] + (lightEnd[i] - lightStart[i]) * fraction
        val d = darkStart[i] + (darkEnd[i] - darkStart[i]) * fraction
        out[i] = l + (d - l) * mix
    }
}
