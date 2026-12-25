package com.aritxonly.bdfun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.core.model.settings.SettingsEntry
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Background
import top.yukonga.miuix.kmp.icon.symbol.BankCards
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.SystemUpdate
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector

/**
 * 对齐 Megurine TE 的 `SettingsBadge` 规格：
 * 28.dp 纯色圆角方块（7.5.dp 圆角）+ 22.4.dp 白色 HyperOS 符号 + 8.dp 文字间距。
 * 色板直接采用 Megurine `AppColors.Badge*` 澎湃亮色系。
 */
@Composable
internal fun SettingsCategoryIcon(entry: SettingsEntry) {
    SettingsCategoryIcon(iconName = entry.icon, color = entry.color)
}

@Composable
internal fun SettingsCategoryIcon(iconName: String, color: String) {
    val symbol: VariableSymbol = when (iconName) {
        "Background" -> MiuixIcons.Symbol.Background
        "Play" -> MiuixIcons.Symbol.Play
        "Messages" -> MiuixIcons.Symbol.Messages
        "Home" -> MiuixIcons.Symbol.HomeScreen
        "ContactsCircle" -> MiuixIcons.Symbol.ContactsCircle
        "Info" -> MiuixIcons.Symbol.Info
        "BankCards" -> MiuixIcons.Symbol.BankCards
        "SystemUpdate" -> MiuixIcons.Symbol.SystemUpdate
        else -> MiuixIcons.Symbol.Background
    }
    val glyph = remember(symbol) { symbol.toImageVector() }
    val tint = when (iconName) {
        "Background" -> BadgePurple
        "Play" -> BadgeBlue
        "Messages" -> BadgeGreen
        "Home" -> BadgePink
        "ContactsCircle" -> BadgeOrange
        "Info" -> BadgeGray
        "BankCards" -> BadgeYellow
        "SystemUpdate" -> BadgePurple
        else -> runCatching {
            Color(0xFF000000L or color.removePrefix("#").toLong(16))
        }.getOrDefault(BadgeGray)
    }
    Box(
        modifier = Modifier
            .padding(end = 8.dp)
            .size(28.dp)
            .background(tint, RoundedCornerShape(7.5.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = glyph,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.4.dp),
        )
    }
}

// Megurine TE AppColors.Badge*
private val BadgeBlue = Color(0xFF4980F7)
private val BadgeGreen = Color(0xFF61CB51)
private val BadgeYellow = Color(0xFFF5BF45)
private val BadgeOrange = Color(0xFFED722E)
private val BadgeGray = Color(0xFF8F9CAD)
private val BadgePurple = Color(0xFF7468F0)
private val BadgePink = Color(0xFFED678A)
