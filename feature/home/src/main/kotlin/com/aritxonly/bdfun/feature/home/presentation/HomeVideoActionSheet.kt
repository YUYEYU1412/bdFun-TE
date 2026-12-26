package com.aritxonly.bdfun.feature.home.presentation

import androidx.compose.runtime.Immutable

@Immutable
internal data class HomeActionSheetUiState(
    val title: String = "",
    val cover: String = "",
    val creator: String = "",
    val category: String = "",
    val hasCreator: Boolean = false,
    val categoryLoading: Boolean = false,
    val localCategoryOnly: Boolean = false,
    val busy: Boolean = false,
)

internal typealias HomeVideoAction = com.aritxonly.bdfun.feature.home.application.HomeVideoAction

internal data class HomeMenuItem(
    val label: String,
    val enabled: Boolean,
    val action: HomeVideoAction,
)

internal fun menuItems(state: HomeActionSheetUiState): List<HomeMenuItem> {
    val busy = state.busy
    val categoryLabel = state.category.ifBlank {
        if (state.categoryLoading) "分类加载中…" else "分类暂不可用"
    }
    return listOf(
        HomeMenuItem(if (busy) "正在处理…" else "添加至稍后再看", !busy, HomeVideoAction.WatchLater),
        HomeMenuItem("不感兴趣：当前视频", !busy, HomeVideoAction.HideVideo),
        HomeMenuItem("不感兴趣：UP 主", !busy && state.hasCreator, HomeVideoAction.HideCreator),
        HomeMenuItem("不感兴趣：$categoryLabel", !busy && state.category.isNotBlank(), HomeVideoAction.HideCategory),
    )
}
