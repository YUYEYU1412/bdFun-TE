package com.aritxonly.bdfun.core.model.article

/** 专栏 / 图文作者。 */
data class ArticleAuthor(
    val mid: Long = 0L,
    val name: String = "",
    val face: String = "",
    val vip: Boolean = false,
)

data class ArticleStats(
    val view: Long = 0L,
    val like: Long = 0L,
    val reply: Long = 0L,
    val favorite: Long = 0L,
    val coin: Long = 0L,
    val share: Long = 0L,
)

/** 行内文本片段：保留加粗、斜体、颜色、字号与链接。 */
data class ArticleSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    /** ARGB 颜色值；null 表示跟随主题正文颜色。 */
    val color: Long? = null,
    val link: String = "",
    val sizeSp: Float? = null,
)

/** 专栏正文块：只保留可稳定原生渲染的常见类型。 */
sealed interface ArticleBlock {
    data class Text(val spans: List<ArticleSpan>) : ArticleBlock
    data class Heading(val spans: List<ArticleSpan>, val level: Int = 1) : ArticleBlock
    data class Image(val url: String, val aspectRatio: Float? = null) : ArticleBlock
    data class Quote(val spans: List<ArticleSpan>) : ArticleBlock
    data class Code(val content: String) : ArticleBlock
    data class ListItem(val spans: List<ArticleSpan>, val marker: String = "·") : ArticleBlock
    data object Divider : ArticleBlock
    data class LinkCard(
        val title: String, val desc: String = "", val cover: String = "", val url: String = "",
    ) : ArticleBlock
}

data class ArticleDetail(
    val id: Long,
    val title: String,
    val author: ArticleAuthor = ArticleAuthor(),
    val publishTime: Long = 0L,
    val cover: String = "",
    val blocks: List<ArticleBlock> = emptyList(),
    val stats: ArticleStats = ArticleStats(),
    val opusId: String = "",
    val summary: String = "",
    /** 评论区类型：专栏文章 type=12，动态 opus type=11。 */
    val commentType: Int = 12,
    val commentOid: String = "",
    val liked: Boolean = false,
)

/** `/x/article/viewinfo` 返回的当前用户互动状态与计数。 */
data class ArticleInteractionInfo(
    val liked: Boolean = false,
    val likeCount: Long = 0L,
    val favorited: Boolean = false,
    val favoriteCount: Long = 0L,
    val shareCount: Long = 0L,
    val replyCount: Long = 0L,
)
