package com.aritxonly.bdfun.feature.article.application

import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.domain.ArticleRepository
import com.aritxonly.bdfun.core.model.article.ArticleAuthor
import com.aritxonly.bdfun.core.model.article.ArticleDetail
import com.aritxonly.bdfun.core.model.article.ArticleInteractionInfo
import com.aritxonly.bdfun.core.model.article.ArticleStats
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ArticleStateHolderTest {
    private class Fake : ArticleRepository {
        var detail = ArticleDetail(
            id = 100L, title = "标题", author = ArticleAuthor(7, "UP", ""),
            stats = ArticleStats(view = 10, like = 3, reply = 4, favorite = 2, share = 1),
            opusId = "9001", commentType = 12, commentOid = "100",
        )
        var info: ArticleInteractionInfo? = ArticleInteractionInfo(
            liked = false, likeCount = 3, favorited = false, favoriteCount = 2, shareCount = 1, replyCount = 4,
        )
        var likeResult = true
        var favoriteResult = true
        var repostResult = true
        val calls = mutableListOf<String>()
        override suspend fun detail(cvId: Long): Outcome<ArticleDetail> {
            calls += "detail:$cvId"; return Outcome.Success(detail)
        }
        override suspend fun opus(opusId: String): Outcome<ArticleDetail?> {
            calls += "opus:$opusId"; return Outcome.Success(detail)
        }
        override suspend fun info(cvId: Long): ArticleInteractionInfo? { calls += "info:$cvId"; return info }
        override suspend fun like(opusId: String, liked: Boolean): Boolean {
            calls += "like:$opusId:$liked"; return likeResult
        }
        override suspend fun favorite(detail: ArticleDetail, saved: Boolean): Boolean {
            calls += "favorite:${detail.id}:$saved"; return favoriteResult
        }
        override suspend fun repost(opusId: String, message: String): Boolean {
            calls += "repost:$opusId:$message"; return repostResult
        }
    }

    @Test fun loadPublishesDetailThenMergesInteractionInfo() = runBlocking {
        val fake = Fake()
        fake.info = ArticleInteractionInfo(
            liked = true, likeCount = 30, favorited = true, favoriteCount = 20, shareCount = 11, replyCount = 40,
        )
        val holder = ArticleStateHolder(fake, cvId = 100L)
        holder.load()
        val state = holder.state.value
        assertEquals(100L, state.detail?.id)
        assertEquals(listOf("detail:100", "info:100"), fake.calls)
        assertTrue(state.interaction.liked)
        assertEquals(30L, state.interaction.likeCount)
        assertTrue(state.interaction.favorited)
        assertEquals(20L, state.interaction.favoriteCount)
        assertEquals(11L, state.interaction.shareCount)
        assertEquals(40L, state.interaction.replyCount)
        holder.load()
        assertEquals(2, fake.calls.size)
    }

    @Test fun likeAndFavoriteUpdateOptimisticallyAndRollBackOnFailure() = runBlocking {
        val fake = Fake()
        val holder = ArticleStateHolder(fake, cvId = 100L)
        holder.load()
        assertEquals("点赞成功", holder.toggleLike())
        assertTrue(holder.state.value.interaction.liked)
        assertEquals(4L, holder.state.value.interaction.likeCount)
        fake.likeResult = false
        assertEquals("取消点赞失败", holder.toggleLike())
        assertTrue(holder.state.value.interaction.liked)
        assertEquals(4L, holder.state.value.interaction.likeCount)
        assertEquals("已收藏", holder.toggleFavorite())
        assertTrue(holder.state.value.interaction.favorited)
        assertEquals(3L, holder.state.value.interaction.favoriteCount)
        fake.favoriteResult = false
        assertEquals("取消收藏失败", holder.toggleFavorite())
        assertTrue(holder.state.value.interaction.favorited)
        assertEquals(3L, holder.state.value.interaction.favoriteCount)
        assertTrue(fake.calls.contains("like:9001:true"))
        assertTrue(fake.calls.contains("favorite:100:true"))
    }

    @Test fun repostIncrementsShareCountAndReportsFailure() = runBlocking {
        val fake = Fake()
        val holder = ArticleStateHolder(fake, cvId = 100L)
        holder.load()
        assertNull(holder.repost("转发一下"))
        assertEquals(2L, holder.state.value.interaction.shareCount)
        assertFalse(holder.state.value.interaction.repostBusy)
        fake.repostResult = false
        assertEquals("转发失败", holder.repost("失败"))
        assertEquals(2L, holder.state.value.interaction.shareCount)
        assertTrue(fake.calls.contains("repost:9001:转发一下"))
    }

    @Test fun opusOnlyDetailUsesOpusLoaderAndSkipsCvInfo() = runBlocking {
        val fake = Fake()
        fake.detail = fake.detail.copy(id = 55L, commentType = 11, commentOid = "9001", opusId = "9001", liked = true)
        val holder = ArticleStateHolder(fake, opusId = "9001")
        holder.load()
        assertEquals(listOf("opus:9001"), fake.calls)
        assertEquals("9001", holder.state.value.detail?.commentOid)
        assertTrue(holder.state.value.interaction.liked)
    }
}
