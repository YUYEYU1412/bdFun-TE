package com.aritxonly.bdfun

import androidx.compose.ui.graphics.Color
import com.aritxonly.bdfun.design.BdFunPalette

internal fun appPageBackground(dark: Boolean): Color = BdFunPalette.pageBackground(dark)

/** bdFun TE：固定 AC 粉品牌色。 */
internal val BrandPink: Color get() = BdFunPalette.AcPink
internal val BrandPinkDeep: Color get() = BdFunPalette.AcPinkDeep

internal fun hyperLightColors() = com.aritxonly.bdfun.design.hyperLightColors(BrandPink)
internal fun hyperDarkColors() = com.aritxonly.bdfun.design.hyperDarkColors(BrandPink, BrandPinkDeep)
internal fun appMaterialColors(dark: Boolean) =
    com.aritxonly.bdfun.design.appMaterialColors(dark, BrandPink, BrandPinkDeep)
