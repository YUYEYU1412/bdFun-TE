package com.aritxonly.bdfun.ui

import android.content.Context
import android.content.res.Configuration
import com.aritxonly.bdfun.AppGraph

/**
 * 小米《全局自由窗口适配说明》§8：应用可通过状态栏/导航栏颜色调整小窗上下操作杆的底色。
 * 沉浸模式下这两者是透明的，导致系统小窗的三枚按钮「能点但看不见」；
 * 自由小窗下给一个与页面接近但不透明的底色，按钮图标即可正常显示。
 */
internal object FreeformWindowColors {
    fun systemBarColor(context: Context): Int {
        val dark = runCatching {
            when (AppGraph.settings.darkMode) {
                1 -> false
                2 -> true
                else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
            }
        }.getOrDefault(true)
        return if (dark) 0xFF1F1F23.toInt() else 0xFFEAEAEE.toInt()
    }
}
