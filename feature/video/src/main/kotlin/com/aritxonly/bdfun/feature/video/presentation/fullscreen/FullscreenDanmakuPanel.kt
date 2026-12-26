package com.aritxonly.bdfun.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal fun DanmakuPanel(
    info: FullscreenPlayerInfo,
    onClose: () -> Unit,
    settingsContent: @Composable (List<com.aritxonly.bdfun.core.model.video.DanmakuItem>) -> Unit,
) {

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            settingsContent(info.danmakuItems)
        }
    }
}
