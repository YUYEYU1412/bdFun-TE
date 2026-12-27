package com.aritxonly.bdfun.core.domain

import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.model.article.ArticleDetail
import com.aritxonly.bdfun.core.model.article.ArticleInteractionInfo

/** 专栏 / 图文正文。 */
interface ArticleRepository {
    suspend fun detail(cvId: Long): Outcome<ArticleDetail>
    /** 按 opus / 动态 id 取图文；B 站可能回退到 cv 文章，由实现内部处理。 */
    suspend fun opus(opusId: String): Outcome<ArticleDetail?> = Outcome.Success(null)
    /** 当前用户的点赞/收藏状态；未登录或失败返回 null。 */
    suspend fun info(cvId: Long): ArticleInteractionInfo? = null
    suspend fun like(opusId: String, liked: Boolean): Boolean = false
    suspend fun favorite(detail: ArticleDetail, saved: Boolean): Boolean = false
    suspend fun repost(opusId: String, message: String): Boolean = false
}
