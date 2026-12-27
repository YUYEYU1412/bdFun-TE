package com.aritxonly.bdfun.feature.article.application

import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.common.messageOr
import com.aritxonly.bdfun.core.domain.ArticleRepository
import com.aritxonly.bdfun.core.model.article.ArticleDetail
import com.aritxonly.bdfun.core.model.article.ArticleInteractionInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal data class ArticleInteractionState(
    val liked: Boolean = false, val likeCount: Long = 0L,
    val favorited: Boolean = false, val favoriteCount: Long = 0L,
    val shareCount: Long = 0L, val replyCount: Long = 0L,
    val likeBusy: Boolean = false, val favoriteBusy: Boolean = false,
    val repostBusy: Boolean = false,
)

internal data class ArticleUiState(
    val loading: Boolean = true,
    val detail: ArticleDetail? = null,
    val error: String? = null,
    val interaction: ArticleInteractionState = ArticleInteractionState(),
)

/** 专栏正文与互动状态：cv 文章与 opus 图文共用。 */
internal class ArticleStateHolder(
    private val repository: ArticleRepository,
    private val cvId: Long = 0L,
    private val opusId: String = "",
) {
    private val mutable = MutableStateFlow(ArticleUiState())
    val state = mutable.asStateFlow()
    private var closed = false
    private var loaded = false

    fun close() { closed = true }

    suspend fun load(force: Boolean = false) {
        if (closed || (loaded && !force)) return
        loaded = true
        mutable.value = ArticleUiState(loading = true)
        val result = if (opusId.isNotBlank()) repository.opus(opusId) else repository.detail(cvId)
        if (closed) return
        when (result) {
            is Outcome.Success -> {
                val detail = result.value
                if (detail == null) {
                    mutable.value = ArticleUiState(loading = false, error = "专栏不存在或已删除")
                    return
                }
                mutable.value = ArticleUiState(loading = false, detail = detail, interaction = initialInteraction(detail))
                loadInteraction(detail)
            }
            is Outcome.Failure -> mutable.value = ArticleUiState(loading = false, error = result.error.messageOr("专栏加载失败"))
        }
    }

    private fun initialInteraction(detail: ArticleDetail) = ArticleInteractionState(
        liked = detail.liked, likeCount = detail.stats.like,
        favoriteCount = detail.stats.favorite, shareCount = detail.stats.share,
        replyCount = detail.stats.reply,
    )

    private suspend fun loadInteraction(detail: ArticleDetail) {
        if (detail.commentType != 12 || detail.id <= 0L) return
        val info: ArticleInteractionInfo = repository.info(detail.id) ?: return
        if (closed || mutable.value.detail?.id != detail.id) return
        mutable.update { current ->
            current.copy(interaction = current.interaction.copy(
                liked = info.liked, likeCount = info.likeCount,
                favorited = info.favorited, favoriteCount = info.favoriteCount,
                shareCount = info.shareCount, replyCount = info.replyCount,
            ))
        }
    }

    suspend fun toggleLike(): String? {
        if (closed || mutable.value.interaction.likeBusy) return null
        val detail = mutable.value.detail ?: return null
        if (detail.opusId.isBlank()) return "无法点赞：缺少动态标识"
        val previous = mutable.value.interaction
        val next = !previous.liked
        mutable.update { it.copy(interaction = it.interaction.copy(
            liked = next, likeCount = (previous.likeCount + if (next) 1 else -1).coerceAtLeast(0), likeBusy = true)) }
        val ok = repository.like(detail.opusId, next)
        if (closed) return null
        if (!ok) {
            mutable.update { it.copy(interaction = it.interaction.copy(
                liked = previous.liked, likeCount = previous.likeCount, likeBusy = false)) }
            return if (next) "点赞失败" else "取消点赞失败"
        }
        mutable.update { it.copy(interaction = it.interaction.copy(likeBusy = false)) }
        return if (next) "点赞成功" else "已取消赞"
    }

    suspend fun toggleFavorite(): String? {
        if (closed || mutable.value.interaction.favoriteBusy) return null
        val detail = mutable.value.detail ?: return null
        val previous = mutable.value.interaction
        val next = !previous.favorited
        mutable.update { it.copy(interaction = it.interaction.copy(
            favorited = next, favoriteCount = (previous.favoriteCount + if (next) 1 else -1).coerceAtLeast(0), favoriteBusy = true)) }
        val ok = repository.favorite(detail, next)
        if (closed) return null
        if (!ok) {
            mutable.update { it.copy(interaction = it.interaction.copy(
                favorited = previous.favorited, favoriteCount = previous.favoriteCount, favoriteBusy = false)) }
            return if (next) "收藏失败" else "取消收藏失败"
        }
        mutable.update { it.copy(interaction = it.interaction.copy(favoriteBusy = false)) }
        return if (next) "已收藏" else "已取消收藏"
    }

    suspend fun repost(message: String): String? {
        if (closed || mutable.value.interaction.repostBusy) return null
        val detail = mutable.value.detail ?: return null
        if (detail.opusId.isBlank()) return "无法转发：缺少动态标识"
        mutable.update { it.copy(interaction = it.interaction.copy(repostBusy = true)) }
        val ok = repository.repost(detail.opusId, message)
        if (closed) return null
        mutable.update { it.copy(interaction = it.interaction.copy(
            repostBusy = false, shareCount = if (ok) it.interaction.shareCount + 1 else it.interaction.shareCount)) }
        return if (ok) null else "转发失败"
    }
}
