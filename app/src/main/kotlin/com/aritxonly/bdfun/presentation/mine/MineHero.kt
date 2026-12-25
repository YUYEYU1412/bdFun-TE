package com.aritxonly.bdfun.ui

import com.aritxonly.teakui.teakContainerShape
import com.aritxonly.teakui.theme.TeakUiStyle

import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.R
import com.aritxonly.bdfun.SpaceBanner
import com.aritxonly.bdfun.core.model.user.UserProfile
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun MineHero(profile: UserProfile?, navigation: MineNavigation, wide: Boolean = false) {
    val context = LocalContext.current
    val banner = remember(profile?.mid) { MineBannerStateHolder() }
    LaunchedEffect(banner, profile?.mid, profile?.banner, profile?.bannerFallbacks) {
        banner.load(context, profile, profile?.mid)
    }
    val height = if (wide) 208.dp else 250.dp
    val classic = TeakUiStyle.isClassic
    val shape: androidx.compose.ui.graphics.Shape =
        TeakUiStyle.design.cardShape(teakContainerShape(24.dp))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bannerAspect = maxWidth / height
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().then(
                if (wide && !classic) Modifier.clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) else Modifier,
            )) {
                // 头图只按图片自身比例裁切，不再套用收藏集装扮的裁切坐标：那套坐标是给竖长图用的，
                // 套到通栏头图上只会显示图片的一个角。
                val bannerLoading = banner.bitmap == null && !profile?.banner.isNullOrBlank()
                if (bannerLoading) {
                    // 头图还没回来：纯色底 + Miuix 默认加载动画，不再用扫光骨架。
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(bannerAspect)
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        MiuixLoadingRow(verticalPadding = 0.dp)
                    }
                } else if (banner.bitmap == null) {
                    // 没有头图时用透明占位图（正中主题粉 bdFun 字标），深浅色模式都不会露出白块，
                    // 同时保留原本的占位高度与「尚未登录」卡片位置。
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(bannerAspect),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.mine_banner_placeholder),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    SpaceBanner(banner.bitmap, aspect = bannerAspect)
                }
                if (banner.bitmap != null) {
                    Box(Modifier.fillMaxWidth().height(height).background(Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.18f)))))
                }
            }
            Box(Modifier.fillMaxWidth().padding(top = height - 30.dp)
                .padding(horizontal = if (wide || classic) 0.dp else 14.dp)) {
                if (profile != null) MineProfileCard(profile, shape, navigation)
                else MineGuest(shape, navigation.onLogin)
            }
        }
    }
}
