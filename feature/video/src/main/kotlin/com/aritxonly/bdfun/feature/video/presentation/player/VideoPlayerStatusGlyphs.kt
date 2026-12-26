package com.aritxonly.bdfun.ui

import com.aritxonly.teakui.icons.AdaptiveTeakUIIcons.Companion.current as teakIcons
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aritxonly.teakui.icons.AppGlyph

fun describeMediaUrl(url: String?): String {
    if (url.isNullOrBlank()) return "none"
    return runCatching {
        val uri = android.net.Uri.parse(url)
        "${uri.host}${uri.path}"
    }.getOrDefault("invalid")
}

/** Fullscreen lock glyph: shackle closed when locked, open when unlocked. */
@Composable
fun LockGlyph(locked: Boolean) {
    AppGlyph(if (locked) teakIcons.Lock else teakIcons.Unlock, Color.White, size = 23.dp)
}

internal fun sponsorCategoryLabel(category: String): String =
    com.aritxonly.bdfun.core.model.video.SponsorCategory.fromKey(category)?.shortTitle ?: "片段"
