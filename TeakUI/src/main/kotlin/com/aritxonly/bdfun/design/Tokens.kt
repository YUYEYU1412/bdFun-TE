package com.aritxonly.bdfun.design

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 圆角档位：新代码只从这几档取，避免再散出 12 种裸 dp。 */
object TeakRadius {
    val xs: Dp = 6.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    /** 胶囊形：按足够大的圆角处理。 */
    val full: Dp = 999.dp
}

/** 间距档位（4dp 网格）。 */
object TeakSpacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
}

/** 文字档位：对应现有正文/辅助/标题三档，新代码不再写裸 sp。 */
object TeakTextSize {
    val caption: TextUnit = 11.sp
    val footnote: TextUnit = 12.sp
    val body: TextUnit = 13.sp
    val bodyLarge: TextUnit = 14.sp
    val title: TextUnit = 15.sp
    val headline: TextUnit = 16.sp
}
