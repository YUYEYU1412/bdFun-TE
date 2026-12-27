package com.aritxonly.bdfun.infra.bili

import com.aritxonly.bdfun.core.domain.ArticleRepository
import com.aritxonly.bdfun.core.model.article.ArticleDetail

class BiliArticleRepository(private val backend: BiliBackend) : ArticleRepository {
    override suspend fun detail(cvId: Long) = biliOutcome<ArticleDetail> {
        backend.articleDetail(cvId) ?: throw BiliException(-404, "专栏不存在或已删除")
    }
    override suspend fun opus(opusId: String) = biliOutcome { backend.opusArticle(opusId) }
    override suspend fun info(cvId: Long) = backend.articleInfo(cvId)
    override suspend fun like(opusId: String, liked: Boolean) =
        opusId.isNotBlank() && backend.likeFeed(opusId, liked)
    override suspend fun favorite(detail: ArticleDetail, saved: Boolean) = when {
        detail.commentType == 12 && detail.id > 0L -> backend.articleFavorite(detail.id, saved)
        detail.opusId.isNotBlank() -> backend.communityAction(detail.opusId, if (saved) 3 else 4)
        else -> false
    }
    override suspend fun repost(opusId: String, message: String) = opusId.isNotBlank() &&
        biliOutcome { backend.repostDynamic(opusId, message); true }.let { it is com.aritxonly.bdfun.core.common.Outcome.Success && it.value }
}
