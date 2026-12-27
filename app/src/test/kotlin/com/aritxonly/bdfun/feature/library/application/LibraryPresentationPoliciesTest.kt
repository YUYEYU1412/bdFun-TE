package com.aritxonly.bdfun.feature.library.application

import com.aritxonly.bdfun.core.model.library.HistoryItem
import com.aritxonly.bdfun.core.model.library.HistoryItemSource
import org.junit.Assert.*
import org.junit.Test

class LibraryPresentationPoliciesTest {
    @Test fun searchDraftDoesNotCommitUntilSubmitAndSubmitReturnsUntrimmedText() {
        val h=LibrarySearchStateHolder(); h.changeDraft("  CAT  ")
        assertFalse(h.state.value.committed); assertEquals("  CAT  ",h.submit()); assertTrue(h.state.value.committed)
        h.changeDraft("dog"); assertFalse(h.state.value.submitted)
        h.clearInput(); assertEquals(LibrarySearchState(),h.state.value)
    }
    @Test fun historySelectionAndClearKeepOriginalSubmittedFlagRules() {
        val h=LibrarySearchStateHolder(); assertEquals("cat",h.chooseHistory("cat"))
        assertTrue(h.state.value.committed); h.clearHistoryDraft()
        assertTrue(h.state.value.submitted); assertFalse(h.state.value.committed)
        h.chooseHistory(" "); assertFalse(h.state.value.committed); assertNull(h.submit())
    }
    @Test fun historyProjectionRetainsOriginalQueueDefaultsAndCounts() {
        val history=HistoryItem(bvid="BV1",title="title",cover="cover",author="UP",viewedAt=456,progress=9,duration=100,
            metrics=com.aritxonly.bdfun.core.model.library.HistoryVideoMetrics(play=42, danmaku=7),
            source=com.aritxonly.bdfun.core.model.library.HistoryItemSource(aid=123,cid=345))
        val video=history.toVideoItem()
        assertEquals("BV1",video.bvid); assertEquals(123L,video.aid); assertEquals("UP",video.ownerName)
        assertEquals("",video.ownerFace); assertEquals(0L,video.ownerMid)
        assertEquals(42L,video.play); assertEquals(7L,video.danmaku); assertEquals(100,video.duration); assertEquals(456L,video.pubdate)
        assertEquals(345L, video.cid)
    }
    @Test fun historyCategoriesAndBadgesCoverArticleLiveAndPgcTypes() {
        fun entry(business: String, badge: String = "", live: Int = 0, kid: Long = 0, aid: Long = 0, cid: Long = 0, ep: Long = 0, title: String = "标题", showTitle: String = "") =
            HistoryItem("", title, "", "UP", 0, 0, 0, source = HistoryItemSource(
                aid = aid, cid = cid, business = business, epId = ep, historyKid = kid, liveStatus = live, badge = badge, showTitle = showTitle))
        val article = entry("article", aid = 11)
        assertEquals(HistoryCategory.Article, article.historyCategory())
        assertEquals("专栏", article.historyCoverBadge())
        assertEquals("11_0_0", article.id)
        val articleList = entry("article-list", aid = 22, cid = 33)
        assertEquals(HistoryCategory.Article, articleList.historyCategory())
        assertEquals("22_33_0", articleList.id)
        val live = entry("live", live = 1, aid = 44)
        assertEquals(HistoryCategory.Live, live.historyCategory())
        assertEquals("直播中", live.historyCoverBadge())
        assertEquals("未开播", entry("live", live = 0, aid = 44).historyCoverBadge())
        assertEquals(HistoryCategory.Bangumi, entry("pgc", badge = "国创", aid = 55, ep = 66).historyCategory())
        assertEquals("国创", entry("pgc", badge = "国创", aid = 55, ep = 66).historyCoverBadge())
        assertEquals(HistoryCategory.Cinema, entry("pgc", badge = "电影", aid = 55).historyCategory())
        assertEquals(HistoryCategory.Cinema, entry("cheese", aid = 55).historyCategory())
        assertEquals(HistoryCategory.Video, entry("archive").historyCategory())
        assertNull(entry("archive").historyCoverBadge())
        val pgcVideo = entry("pgc", badge = "番剧", aid = 55, ep = 66, title = "百妖谱", showTitle = "第8话 庆忌(下)").toVideoItem()
        assertEquals("百妖谱 · 第8话 庆忌(下)", pgcVideo.title)
        assertEquals(66L, pgcVideo.recommendationEpisodeId)
        assertEquals("55_0_66", pgcVideo.rowKey)
    }
}
