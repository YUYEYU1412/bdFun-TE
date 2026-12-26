/*
 * 关于页布局对齐 Megurine TE `AboutAppScreen`：
 * 极光背景 + 固定渐隐身份头（白色 bdFun 字母字标 / 30sp Bold 软件名 / 14sp 版本）
 * + SmallTitle 与 20dp 玻璃卡片 + ArrowPreference 分区。
 */
package com.aritxonly.bdfun.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.BuildConfig
import com.aritxonly.bdfun.R
import com.aritxonly.bdfun.core.model.settings.SettingValue
import com.aritxonly.bdfun.feature.settings.application.IndexedSettingsStateHolder
import com.aritxonly.teakui.chrome.TeakChromeDefaults
import com.aritxonly.teakui.chrome.TrackTeakPageScroll
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsAboutContent(
    session: SettingsBrowserSession,
    values: Map<String, SettingValue>,
    runtime: SettingsPageRuntime,
    controller: IndexedSettingsStateHolder,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val horizontalPadding = if (session.wide) 24.dp else 16.dp
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + TeakChromeDefaults.ContentTopPadding
    val auroraBackdrop = rememberLayerBackdrop()
    val aboutAdvanced = remember { isRuntimeShaderSupported() }
    val aboutLogoBlend = rememberAboutLogoBlend()
    val listState = rememberLazyListState()
    if (!session.navigation.searching) TrackTeakPageScroll(listState)
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerSpace = if (headerHeightPx > 0) with(density) { headerHeightPx.toDp() } else 264.dp
    // 在上一版 70.dp 基础上再收紧 23dp（约 70px @520dpi，含图标放大带来的位移补偿）。
    val collapseSpace = headerSpace + 47.dp
    val scrollProgress = rememberAboutScrollProgress(listState, with(density) { topInset.roundToPx() })

    Box(modifier) {
        Box(Modifier.matchParentSize().layerBackdrop(auroraBackdrop)) {
            SettingsAboutAuroraBackground(Modifier.fillMaxSize(), runtime.settings.animationsEnabled)
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = topInset, bottom = bottomAboutPadding()),
            modifier = Modifier.fillMaxSize(),
        ) {
            aboutTopSections(context, auroraBackdrop, horizontalPadding, collapseSpace)
            aboutBottomSections(context, runtime, auroraBackdrop, horizontalPadding)
        }
        // 身份头固定悬浮，随列表滚动按阶段淡出缩小，对齐 Megurine 的 overlay。
        AboutIdentityHeader(
            scrollProgress = scrollProgress, topInset = topInset, aboutAdvanced = aboutAdvanced,
            auroraBackdrop = auroraBackdrop, aboutLogoBlend = aboutLogoBlend,
            onHeaderSize = { headerHeightPx = it.height },
        )
    }
}

@Composable
private fun rememberAboutScrollProgress(
    listState: androidx.compose.foundation.lazy.LazyListState, topPaddingPx: Int,
): Float {
    val progress by remember(listState, topPaddingPx) {
        derivedStateOf {
            val info = listState.layoutInfo
            val spacer = info.visibleItemsInfo.firstOrNull { it.key == "logoSpacer" }
            if (spacer != null && spacer.size > 0) {
                val scrolled = topPaddingPx - spacer.offset
                (scrolled.toFloat() / spacer.size).coerceIn(0f, 1f)
            } else if (listState.firstVisibleItemIndex >= 1) 1f else 0f
        }
    }
    return progress
}

private fun LazyListScope.aboutTopSections(
    context: Context, auroraBackdrop: Backdrop, horizontalPadding: Dp, collapseSpace: Dp,
) {
    item(key = "logoSpacer") { Spacer(Modifier.height(collapseSpace)) }
    item { AboutProjectSection(context, auroraBackdrop, horizontalPadding) }
    item {
        Spacer(Modifier.height(12.dp))
        AboutFrameworkSection(context, auroraBackdrop, horizontalPadding)
    }
}

private fun LazyListScope.aboutBottomSections(
    context: Context, runtime: SettingsPageRuntime, auroraBackdrop: Backdrop, horizontalPadding: Dp,
) {
    item {
        Spacer(Modifier.height(12.dp))
        AboutCreditsSection(context, auroraBackdrop, horizontalPadding)
    }
    if (BuildConfig.DEBUG) {
        item {
            Spacer(Modifier.height(12.dp))
            AboutDebugSection(runtime, auroraBackdrop, horizontalPadding)
        }
    }
    item { AboutFooterMark(horizontalPadding) }
}

@Composable
private fun AboutProjectSection(context: Context, auroraBackdrop: Backdrop, horizontalPadding: Dp) {
    AboutSection("项目", auroraBackdrop, horizontalPadding) {
        ArrowPreference(
            title = "开源许可",
            summary = "GPL-3.0 License",
            onClick = { openAboutUrl(context, "https://www.gnu.org/licenses/gpl-3.0.en.html") },
        )
        ArrowPreference(
            title = "项目主页",
            onClick = { openAboutUrl(context, "https://github.com/YUYEYU1412/bdFun-TE") },
        )
    }
}

@Composable
private fun AboutFrameworkSection(context: Context, auroraBackdrop: Backdrop, horizontalPadding: Dp) {
    AboutSection("框架", auroraBackdrop, horizontalPadding) {
        ArrowPreference(
            title = "Compose Miuix",
            summary = "界面基础框架",
            onClick = { openAboutUrl(context, "https://compose-miuix-ui.github.io/miuix/") },
        )
        ArrowPreference(
            title = "AndroidX Media3",
            summary = "音视频播放框架",
            onClick = { openAboutUrl(context, "https://developer.android.com/media/media3") },
        )
        ArrowPreference(
            title = "OkHttp3",
            summary = "网络连接框架",
            onClick = { openAboutUrl(context, "https://okhttp.org/") },
        )
    }
}

@Composable
private fun AboutCreditsSection(context: Context, auroraBackdrop: Backdrop, horizontalPadding: Dp) {
    AboutSection("致谢", auroraBackdrop, horizontalPadding) {
        AboutCredits.forEach { credit ->
            ArrowPreference(
                title = credit.title,
                summary = credit.summary,
                onClick = { openAboutUrl(context, credit.url) },
            )
        }
    }
}

@Composable
private fun AboutDebugSection(
    runtime: SettingsPageRuntime, auroraBackdrop: Backdrop, horizontalPadding: Dp,
) {
    AboutSection("调试", auroraBackdrop, horizontalPadding) {
        ArrowPreference(
            title = "日志抓取",
            onClick = { runtime.navigation.onAbout(SettingsDestination.Logs) },
        )
    }
}

@Composable
private fun AboutFooterMark(horizontalPadding: Dp) {
    val scheme = MiuixTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .padding(top = 28.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.bdfun_about_mark),
            contentDescription = null,
            modifier = Modifier.width(200.dp),
            colorFilter = ColorFilter.tint(scheme.onBackground),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "基于 bdFun 定制的 MIUIX 风格版本",
            modifier = Modifier.fillMaxWidth(),
            color = scheme.onBackgroundVariant,
            style = MiuixTheme.textStyles.subtitle,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AboutIdentityHeader(
    scrollProgress: Float,
    topInset: Dp,
    aboutAdvanced: Boolean,
    auroraBackdrop: Backdrop,
    aboutLogoBlend: List<BlendColorEntry>,
    onHeaderSize: (androidx.compose.ui.unit.IntSize) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Box(Modifier.fillMaxSize().padding(top = topInset)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged(onHeaderSize)
                .padding(top = 92.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .width(200.dp)
                    .height(108.dp)
                    .graphicsLayer {
                        val iconProgress = ((scrollProgress - 0.35f) / 0.15f).coerceIn(0f, 1f)
                        alpha = 1f - iconProgress
                        scaleX = 1f - iconProgress * 0.05f
                        scaleY = 1f - iconProgress * 0.05f
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.bdfun_about_mark),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(com.aritxonly.bdfun.design.BdFunPalette.AcPink),
                    modifier = Modifier.width(188.dp),
                )
            }
            Text(
                text = "bdFun TE",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 5.dp)
                    .graphicsLayer {
                        val titleProgress = ((scrollProgress - 0.20f) / 0.15f).coerceIn(0f, 1f)
                        alpha = 1f - titleProgress
                        scaleX = 1f - titleProgress * 0.05f
                        scaleY = 1f - titleProgress * 0.05f
                    }
                    .then(
                        if (aboutAdvanced) {
                            Modifier.textureBlur(
                                backdrop = auroraBackdrop,
                                shape = RoundedCornerShape(16.dp),
                                blurRadius = 150f,
                                colors = BlurDefaults.blurColors(blendColors = aboutLogoBlend),
                                contentBlendMode = BlendMode.DstIn,
                            )
                        } else {
                            Modifier
                        },
                    ),
            )
            Text(
                text = "版本 ${BuildConfig.VERSION_NAME}",
                fontSize = 14.sp,
                color = scheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val versionProgress = ((scrollProgress - 0.05f) / 0.15f).coerceIn(0f, 1f)
                        alpha = 1f - versionProgress
                        scaleX = 1f - versionProgress * 0.05f
                        scaleY = 1f - versionProgress * 0.05f
                    },
            )
        }
    }
}

/** 标题柔光材质色板，与 Megurine `AboutScreens.rememberLogoBlend()` 一致。 */
@Composable
private fun rememberAboutLogoBlend(): List<BlendColorEntry> {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    return remember(isDark) {
        if (isDark) {
            listOf(
                BlendColorEntry(Color(0xE6A1A1A1), BlurBlendMode.ColorDodge),
                BlendColorEntry(Color(0x4DE6E6E6), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xFF1AF500), BlurBlendMode.Lab),
            )
        } else {
            listOf(
                BlendColorEntry(Color(0xCC4A4A4A), BlurBlendMode.ColorBurn),
                BlendColorEntry(Color(0xFF4F4F4F), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xFF1AF200), BlurBlendMode.Lab),
            )
        }
    }
}

@Composable
internal fun bottomAboutPadding(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        com.aritxonly.bdfun.design.BottomDockMetrics.FixedBottomInset + 60.dp

@Composable
internal fun AboutSection(
    title: String,
    backdrop: Backdrop,
    horizontalPadding: Dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val advanced = remember { isRuntimeShaderSupported() }
    val shape = RoundedCornerShape(20.dp)
    val tint = scheme.surfaceContainer.copy(alpha = 0.55f)

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)) {
        SmallTitle(text = title, modifier = Modifier.offset(x = (-15).dp))
        Card(
            cornerRadius = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (advanced) {
                        Modifier.drawBackdrop(
                            backdrop = backdrop,
                            shape = { shape },
                            effects = { blur(40f) },
                            onDrawSurface = { drawRect(color = tint) },
                        )
                    } else {
                        Modifier.background(color = tint, shape = shape)
                    },
                ),
            insideMargin = PaddingValues(0.dp),
            colors = CardDefaults.defaultColors(
                color = Color.Transparent,
                contentColor = scheme.onSurfaceContainer,
            ),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}
