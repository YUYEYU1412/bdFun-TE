package com.aritxonly.bdfun.core.model.pgc

/** 追更「合集」分类：用户收藏的合集（`/x/v3/fav/folder/collected/list` 里 type=21 的条目）。 */
data class CollectedSeason(
    val id: Long,
    /** 合集作者的 mid，进合集页要用。 */
    val mid: Long,
    val title: String,
    val cover: String,
    /** 合集内视频数量，列表里显示「N个内容」。 */
    val count: Int = 0,
    val upperName: String = "",
)

data class CollectedSeasonPage(
    val items: List<CollectedSeason> = emptyList(),
    val total: Int = 0,
    val hasMore: Boolean = false,
)
