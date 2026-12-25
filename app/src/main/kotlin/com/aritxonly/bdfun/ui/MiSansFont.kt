package com.aritxonly.bdfun.ui

import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import java.io.File

/**
 * 直接加载 HyperOS 系统自带的 MiSans 可变字体，让 Compose 页面文字
 * 与澎湃系统设置、Megurine TE 的观感一致；非澎湃设备自动回退到系统无衬线字体。
 */
val MiSansFontFamily: FontFamily by lazy {
    val file = File("/system/fonts/MiSansVF.ttf")
    if (file.exists()) {
        runCatching {
            // MiSansVF.ttf 是可变字体：同时注册 Normal / Bold 字重，
            // Android Typeface.Builder 会按 weight 设置 wght 轴，避免 Bold 退化成细体。
            FontFamily(
                Font(file, FontWeight.Normal, FontStyle.Normal),
                Font(file, FontWeight.Bold, FontStyle.Normal),
            )
        }.getOrDefault(FontFamily.SansSerif)
    } else {
        FontFamily.SansSerif
    }
}

/** 主页与所有独立 Activity 共用的 MiSans 字体注入点，保证全局文字观感一致。 */
@Composable
fun ProvideMiSansFont(content: @Composable () -> Unit) {
    ProvideTextStyle(TextStyle(fontFamily = MiSansFontFamily), content = content)
}
