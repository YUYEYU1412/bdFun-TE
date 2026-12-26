package com.aritxonly.bdfun.infra.playback.enhance

/**
 * 超分辨率着色器（GLSL ES 1.00，和 Media3 自带 effect 着色器同一套约定）。
 *
 * EASU / RCAS 算法来自 AMD FidelityFX Super Resolution 1.0（MIT License，Copyright (c) 2021
 * Advanced Micro Devices, Inc.），按 Media3 effect 的单纹理输入/输出模型改写：
 * - EASU：12 抽头边缘自适应空间放大（输出尺寸由 [FsrEasuShaderProgram] 的 configure 决定）；
 * - RCAS：3x3 邻域对比度自适应锐化，用来补回放大后的细节。
 *
 * 采样坐标沿用 Media3 的 `vTexSamplingCoord`（0..1，原点在纹理左下角），纹素中心在整数坐标上。
 */
internal object FsrShaders {
    /** 与 Media3 `vertex_shader_transformation_es2.glsl` 一致，aFramePosition 覆盖整个 NDC 矩形。 */
    const val VERTEX = """#version 100
attribute vec4 aFramePosition;
uniform mat4 uTransformationMatrix;
uniform mat4 uTexTransformationMatrix;
varying vec2 vTexSamplingCoord;
void main() {
  gl_Position = uTransformationMatrix * aFramePosition;
  vec4 texturePosition = vec4(aFramePosition.x * 0.5 + 0.5,
                              aFramePosition.y * 0.5 + 0.5, 0.0, 1.0);
  vTexSamplingCoord = (uTexTransformationMatrix * texturePosition).xy;
}
"""

    const val EASU_FRAGMENT = """#version 100
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform sampler2D uTexSampler;
uniform vec2 uInputSize;
uniform vec2 uOutputSize;
varying vec2 vTexSamplingCoord;

vec3 tap(vec2 base, vec2 offset, vec2 invInput) {
  return texture2D(uTexSampler, (base + offset + 0.5) * invInput).rgb;
}

float luma(vec3 c) {
  return c.b * 0.5 + (c.r * 0.5 + c.g);
}

float safeRcp(float x) {
  return 1.0 / max(x, 1e-5);
}

void accumTap(inout vec3 aC, inout float aW, vec2 off, vec2 dir, vec2 len2, float lob, float clp, vec3 c) {
  vec2 v;
  v.x = off.x * dir.x + off.y * dir.y;
  v.y = off.x * (-dir.y) + off.y * dir.x;
  v *= len2;
  float d2 = min(dot(v, v), clp);
  float wB = 0.4 * d2 - 1.0;
  float wA = lob * d2 - 1.0;
  wB *= wB;
  wA *= wA;
  wB = 1.5625 * wB - 0.5625;
  float w = wB * wA;
  aC += c * w;
  aW += w;
}

void easuSet(inout vec2 dir, inout float len, float w, float lA, float lB, float lC, float lD, float lE) {
  float dc = lD - lC;
  float cb = lC - lB;
  float lenX = safeRcp(max(abs(dc), abs(cb)));
  float dirX = lD - lB;
  dir.x += dirX * w;
  lenX = clamp(abs(dirX) * lenX, 0.0, 1.0);
  lenX *= lenX;
  len += lenX * w;
  float ec = lE - lC;
  float ca = lC - lA;
  float lenY = safeRcp(max(abs(ec), abs(ca)));
  float dirY = lE - lA;
  dir.y += dirY * w;
  lenY = clamp(abs(dirY) * lenY, 0.0, 1.0);
  lenY *= lenY;
  len += lenY * w;
}

void main() {
  vec2 invInput = 1.0 / uInputSize;
  vec2 ip = floor(vTexSamplingCoord * uOutputSize);
  vec2 pp = (ip + 0.5) * uInputSize / uOutputSize - 0.5;
  vec2 fp = floor(pp);
  pp -= fp;

  vec3 b = tap(fp, vec2(0.0, -1.0), invInput);
  vec3 c = tap(fp, vec2(1.0, -1.0), invInput);
  vec3 e = tap(fp, vec2(-1.0, 0.0), invInput);
  vec3 f = tap(fp, vec2(0.0, 0.0), invInput);
  vec3 g = tap(fp, vec2(1.0, 0.0), invInput);
  vec3 h = tap(fp, vec2(2.0, 0.0), invInput);
  vec3 i = tap(fp, vec2(-1.0, 1.0), invInput);
  vec3 j = tap(fp, vec2(0.0, 1.0), invInput);
  vec3 k = tap(fp, vec2(1.0, 1.0), invInput);
  vec3 l = tap(fp, vec2(2.0, 1.0), invInput);
  vec3 n = tap(fp, vec2(0.0, 2.0), invInput);
  vec3 o = tap(fp, vec2(1.0, 2.0), invInput);

  float bL = luma(b); float cL = luma(c);
  float eL = luma(e); float fL = luma(f); float gL = luma(g); float hL = luma(h);
  float iL = luma(i); float jL = luma(j); float kL = luma(k); float lL = luma(l);
  float nL = luma(n); float oL = luma(o);

  vec2 dir = vec2(0.0);
  float len = 0.0;
  easuSet(dir, len, (1.0 - pp.x) * (1.0 - pp.y), bL, eL, fL, gL, jL);
  easuSet(dir, len, pp.x * (1.0 - pp.y), cL, fL, gL, hL, kL);
  easuSet(dir, len, (1.0 - pp.x) * pp.y, fL, iL, jL, kL, nL);
  easuSet(dir, len, pp.x * pp.y, gL, jL, kL, lL, oL);

  vec2 dir2 = dir * dir;
  float dirR = dir2.x + dir2.y;
  bool zro = dirR < (1.0 / 32768.0);
  dirR = zro ? 1.0 : inversesqrt(dirR);
  dir.x = zro ? 1.0 : dir.x;
  dir *= dirR;
  len = len * 0.5;
  len *= len;
  float stretch = dot(dir, dir) * safeRcp(max(abs(dir.x), abs(dir.y)));
  vec2 len2 = vec2(1.0 + (stretch - 1.0) * len, 1.0 - 0.5 * len);
  float lob = 0.5 + (0.21 - 0.5) * len;
  float clp = safeRcp(lob);

  vec3 min4 = min(min(f, g), min(j, k));
  vec3 max4 = max(max(f, g), max(j, k));
  vec3 aC = vec3(0.0);
  float aW = 0.0;
  accumTap(aC, aW, vec2(0.0, -1.0) - pp, dir, len2, lob, clp, b);
  accumTap(aC, aW, vec2(1.0, -1.0) - pp, dir, len2, lob, clp, c);
  accumTap(aC, aW, vec2(-1.0, 1.0) - pp, dir, len2, lob, clp, i);
  accumTap(aC, aW, vec2(0.0, 1.0) - pp, dir, len2, lob, clp, j);
  accumTap(aC, aW, vec2(0.0, 0.0) - pp, dir, len2, lob, clp, f);
  accumTap(aC, aW, vec2(-1.0, 0.0) - pp, dir, len2, lob, clp, e);
  accumTap(aC, aW, vec2(1.0, 1.0) - pp, dir, len2, lob, clp, k);
  accumTap(aC, aW, vec2(2.0, 1.0) - pp, dir, len2, lob, clp, l);
  accumTap(aC, aW, vec2(2.0, 0.0) - pp, dir, len2, lob, clp, h);
  accumTap(aC, aW, vec2(1.0, 0.0) - pp, dir, len2, lob, clp, g);
  accumTap(aC, aW, vec2(1.0, 2.0) - pp, dir, len2, lob, clp, o);
  accumTap(aC, aW, vec2(0.0, 2.0) - pp, dir, len2, lob, clp, n);

  vec3 pix = min(max4, max(min4, aC * safeRcp(aW)));
  gl_FragColor = vec4(pix, 1.0);
}
"""

    const val RCAS_FRAGMENT = """#version 100
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform sampler2D uTexSampler;
uniform vec2 uInputSize;
uniform float uSharpness;
varying vec2 vTexSamplingCoord;

vec3 load(vec2 pos, vec2 invInput) {
  return texture2D(uTexSampler, (pos + 0.5) * invInput).rgb;
}

void main() {
  vec2 invInput = 1.0 / uInputSize;
  vec2 sp = floor(vTexSamplingCoord * uInputSize);
  vec3 b = load(sp + vec2(0.0, -1.0), invInput);
  vec3 d = load(sp + vec2(-1.0, 0.0), invInput);
  vec3 e = load(sp, invInput);
  vec3 f = load(sp + vec2(1.0, 0.0), invInput);
  vec3 h = load(sp + vec2(0.0, 1.0), invInput);

  vec3 mn4 = min(min(b, d), min(f, h));
  vec3 mx4 = max(max(b, d), max(f, h));
  vec3 hitMin = min(mn4, e) / max(4.0 * mx4, vec3(1e-5));
  vec3 hitMax = (1.0 - max(mx4, e)) / min(4.0 * mn4 - 4.0, vec3(-1e-5));
  vec3 lobeV = max(-hitMin, hitMax);
  // FSR_RCAS_LIMIT = 0.25 - 1/16：超过这个强度会出现不自然的光晕。
  float lobe = clamp(max(lobeV.r, max(lobeV.g, lobeV.b)), -0.1875, 0.0) * uSharpness;
  float rcpL = 1.0 / (4.0 * lobe + 1.0);
  vec3 pix = (lobe * (b + d + h + f) + e) * rcpL;
  gl_FragColor = vec4(pix, 1.0);
}
"""
}
