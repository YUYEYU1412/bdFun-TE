package com.aritxonly.bdfun.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import com.aritxonly.teakui.navigation.TeakChip
import com.aritxonly.teakui.navigation.TeakSlidingChipRow

@Composable
internal fun MessageSessionTabs(ui: MessageSessionsPresentationStateHolder) {
    val chips = remember { listOf(TeakChip(0, "全部"), TeakChip(1, "我关注的人")) }
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        TeakSlidingChipRow(
            chips = chips, selectedKey = ui.tabIndex,
            onSelect = { ui.tabIndex = it.key as Int },
            contentStartPadding = 0.dp, verticalPadding = 6.dp,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
