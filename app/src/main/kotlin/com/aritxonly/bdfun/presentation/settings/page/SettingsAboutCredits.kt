package com.aritxonly.bdfun.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.aritxonly.bdfun.openInAppWebPage

/** 恢复原版「引用」页的开源致谢列表，按 Megurine 的 ArrowPreference 行排布。 */
internal data class AboutCredit(val title: String, val summary: String, val url: String)

internal val AboutCredits: List<AboutCredit> = listOf(
    AboutCredit("bdFun（原版）", "基于 QxTeak/bdFun 定制", "https://github.com/QxTeak/bdFun"),
    AboutCredit("AdaptiveTeakUI", "组件与主题基础", "https://github.com/QxTeak/AdaptiveTeakUI"),
    AboutCredit("Megurine TE", "关于页排版参考", "https://github.com/YUYEYU1412/Megurine-TE"),
    AboutCredit("Hyper-PiliPlus", "AritxOnly/Hyper-PiliPlus", "https://github.com/AritxOnly/Hyper-PiliPlus"),
    AboutCredit("Hyper-PiliPlus（fork）", "Mutx163/Hyper-PiliPlus", "https://github.com/Mutx163/Hyper-PiliPlus"),
    AboutCredit("HyperIsland", "1812z/HyperIsland", "https://github.com/1812z/HyperIsland"),
    AboutCredit("Miuix", "compose-miuix-ui/miuix", "https://github.com/compose-miuix-ui/miuix"),
    AboutCredit("AndroidLiquidGlass（Kyant0）", "Kyant0/AndroidLiquidGlass", "https://github.com/Kyant0/AndroidLiquidGlass"),
    AboutCredit("Shapes / Capsule（Kyant0）", "Kyant0/Shapes", "https://github.com/Kyant0/Shapes"),
    AboutCredit("PiliPlus", "bggRGjQaUbCoE/PiliPlus", "https://github.com/bggRGjQaUbCoE/PiliPlus"),
    AboutCredit("Guiyuan", "CHS-Haple/Guiyuan", "https://github.com/CHS-Haple/Guiyuan"),
    AboutCredit("BiliPai", "jay3-yy/BiliPai", "https://github.com/jay3-yy/BiliPai"),
    AboutCredit("bilibili-API-collect", "SocialSisterYi/bilibili-API-collect", "https://github.com/SocialSisterYi/bilibili-API-collect"),
    AboutCredit("BilibiliSponsorBlock", "BilibiliSponsorBlock/plugin", "https://github.com/BilibiliSponsorBlock/plugin"),
    AboutCredit("AndroidX / Jetpack Compose", "androidx/androidx", "https://github.com/androidx/androidx"),
    AboutCredit("Media3 / ExoPlayer", "androidx/media", "https://github.com/androidx/media"),
    AboutCredit("OkHttp", "square/okhttp", "https://github.com/square/okhttp"),
    AboutCredit("Coil", "coil-kt/coil", "https://github.com/coil-kt/coil"),
    AboutCredit("Kotlin / kotlinx.coroutines", "JetBrains/kotlin", "https://github.com/JetBrains/kotlin"),
    AboutCredit("ZXing", "zxing/zxing", "https://github.com/zxing/zxing"),
)

internal fun openAboutUrl(context: Context, url: String) {
    runCatching { openInAppWebPage(context, url) }.onFailure {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
}
