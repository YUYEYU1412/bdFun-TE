package com.aritxonly.bdfun.core.model.article

/** 专栏搜索结果条目（search_type=article）。 */
data class SearchArticleItem(
    val id: Long,
    val title: String,
    val cover: String = "",
    val author: String = "",
    val mid: Long = 0L,
    val view: Long = 0L,
    val reply: Long = 0L,
    val like: Long = 0L,
    val pubTime: Long = 0L,
    val desc: String = "",
    val categoryName: String = "",
)
