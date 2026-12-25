package com.aritxonly.bdfun.presentation.common

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

// 与底部 Dock / 分段指示器统一：轻微过冲再回弹，横划仍交给 HorizontalPager。
internal val PageClickSpec = spring<Float>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow,
    visibilityThreshold = 0.001f,
)
