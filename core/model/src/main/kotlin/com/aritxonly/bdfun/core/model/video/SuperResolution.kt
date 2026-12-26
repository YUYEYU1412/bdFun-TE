package com.aritxonly.bdfun.core.model.video

/**
 * 超分辨率档位（对齐 PiliPlus 的 禁用 / 效率 / 画质）。
 *
 * [level] 是设置存储用的整数；[label] 是界面文案。
 */
enum class SuperResolutionMode(val level: Int, val label: String) {
    Off(0, "关闭"),
    Efficiency(1, "效率"),
    Quality(2, "画质"),
    ;

    companion object {
        fun fromLevel(level: Int): SuperResolutionMode = entries.firstOrNull { it.level == level } ?: Off
    }
}
