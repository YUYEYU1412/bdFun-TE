/*
 * bdFun TE 检查更新页：对齐 Megurine TE CheckUpdateScreen 的版式与滑动过渡
 * （无更新态 ↔ 新版本卡片 / 更新日志 / 下载进度）。
 */
package com.aritxonly.bdfun.presentation.update

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.R
import com.aritxonly.bdfun.core.domain.update.releaseNoteLines
import com.aritxonly.bdfun.design.BdFunPalette
import com.aritxonly.bdfun.ui.SettingsAboutAuroraBackground
import kotlin.math.sqrt
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun TeakUpdatePage(
    current: String,
    checking: Boolean,
    result: TeakUpdateResult?,
    lastInfo: TeakUpdateInfo?,
    downloading: Boolean,
    progress: Float,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    animationsEnabled: Boolean = true,
) {
    val scheme = MiuixTheme.colorScheme
    val available = result is TeakUpdateResult.Available
    val dark = scheme.surface.luminance() < 0.5f
    val transition by animateFloatAsState(
        targetValue = if (available) 1f else 0f,
        animationSpec = if (animationsEnabled) {
            spring(
                dampingRatio = 32.31f / (2f * sqrt(322.2f)),
                stiffness = 322.2f,
            )
        } else {
            spring(dampingRatio = 1f, stiffness = 1000f)
        },
        label = "teakUpdateTransition",
    )
    val titleAlpha by animateFloatAsState(
        targetValue = if (available) 1f else 0f,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "teakUpdateTitleAlpha",
    )

    Box(Modifier.fillMaxSize().background(scheme.surface)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val areaWidth = maxWidth
            val horizontalPadding = if (areaWidth > 600.dp) 40.dp else 24.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = -areaWidth.toPx() * transition }
                    .padding(horizontal = horizontalPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.bdfun_about_mark),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(BdFunPalette.AcPink),
                            modifier = Modifier
                                .size(44.dp)
                                .offset(y = 2.dp),
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = "bdFun TE",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onBackground,
                        )
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(
                        text = when {
                            checking -> "正在检查更新..."
                            result is TeakUpdateResult.Failed -> "检查更新失败"
                            else -> "$current | 已经是最新版本"
                        },
                        fontSize = 14.sp,
                        color = scheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                    )
                    if (result is TeakUpdateResult.Failed) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = result.message,
                            fontSize = 12.sp,
                            color = scheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Button(
                    onClick = onCheck,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    enabled = !checking,
                    colors = ButtonDefaults.buttonColors(),
                ) { Text(text = "检查更新") }
                Spacer(Modifier.height(16.dp))
            }

            val info = lastInfo
            if (info != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = areaWidth.toPx() * (1f - transition)
                            alpha = titleAlpha
                        }
                        .padding(horizontal = horizontalPadding),
                ) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TeakUpdateCard(
                            info = info,
                            dark = dark,
                            animationsEnabled = animationsEnabled,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onDownload,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        enabled = !downloading,
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(
                            text = if (downloading) {
                                "下载更新 ${(progress * 100).toInt()}%"
                            } else {
                                "下载更新"
                            },
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun TeakUpdateCard(
    info: TeakUpdateInfo,
    dark: Boolean,
    animationsEnabled: Boolean,
) {
    val scheme = MiuixTheme.colorScheme
    val cardText = if (dark) Color.White else scheme.onSurface
    var showNotes by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(516.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(scheme.surface),
    ) {
        SettingsAboutAuroraBackground(Modifier.fillMaxSize(), animationsEnabled = false)
        Crossfade(
            targetState = showNotes,
            animationSpec = tween(240, easing = FastOutSlowInEasing),
            label = "teakUpdateCardState",
        ) { notesVisible ->
            if (notesVisible) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                ) {
                    Text(
                        text = "更新日志",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = cardText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    val lines = remember(info.notes) { releaseNoteLines(info.notes) }
                    if (lines.isEmpty()) {
                        Text("此版本暂无更新日志", color = cardText)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            lines.forEach { Text(it, color = cardText) }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.bdfun_about_mark),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(cardText),
                        modifier = Modifier.size(112.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "bdFun TE ${info.version}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = cardText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    val releaseType = if (info.isPrerelease) "测试版" else "正式版"
                    val sizeText = if (info.apkSizeBytes > 0L) {
                        "$releaseType | %.1f MB".format(info.apkSizeBytes / (1024f * 1024f))
                    } else {
                        releaseType
                    }
                    Text(
                        text = sizeText,
                        fontSize = 14.sp,
                        color = cardText.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            TeakNotesButton(onClick = { showNotes = true }, tint = cardText, dark = dark)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "点击查看更新日志",
                                fontSize = 14.sp,
                                color = cardText.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeakNotesButton(onClick: () -> Unit, tint: Color, dark: Boolean) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
        label = "teakNotesButtonScale",
    )
    val circleColor = if (dark) Color.Black else Color.White
    Box(
        modifier = Modifier
            .size(72.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                    onTap = { onClick() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .clip(CircleShape)
                .background(circleColor.copy(alpha = 0.5f))
                .blur(12.dp),
        )
        Icon(
            imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(SymbolWeights.Demibold),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = tint,
        )
    }
}
