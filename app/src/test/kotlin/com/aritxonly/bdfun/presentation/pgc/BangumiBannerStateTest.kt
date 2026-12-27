package com.aritxonly.bdfun.presentation.pgc

import com.aritxonly.bdfun.core.common.AppError
import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.domain.PgcDiscoverRepository
import com.aritxonly.bdfun.core.model.home.HomeBanner
import com.aritxonly.bdfun.core.model.pgc.BangumiCard
import com.aritxonly.bdfun.core.model.pgc.BangumiTimelineDay
import com.aritxonly.bdfun.core.model.pgc.BangumiTimelineEpisode
import com.aritxonly.bdfun.core.model.pgc.PgcFollowPage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BangumiBannerStateTest {
    private class Fake : PgcDiscoverRepository {
        var bannerResult: Outcome<List<HomeBanner>> = Outcome.Success(emptyList())
        var timelineDayResult: Outcome<List<BangumiTimelineDay>> = Outcome.Success(emptyList())
        override suspend fun banners() = bannerResult
        override suspend fun following(page: Int): Outcome<PgcFollowPage> = Outcome.Success(PgcFollowPage())
        override suspend fun recommend(page: Int): Outcome<List<BangumiCard>> = Outcome.Success(emptyList())
        override suspend fun timeline(): Outcome<List<BangumiCard>> = Outcome.Success(emptyList())
        override suspend fun timelineDays() = timelineDayResult
        override suspend fun seasonIntro(seasonId: Long): Outcome<String> = Outcome.Success("")
    }

    @Test fun successfulRefreshReplacesBannerAndFailureFallsBack() = runBlocking {
        val source = Fake()
        val state = BangumiPageStateHolder(source)
        val banner = HomeBanner("image", null, "title", null, "https://example.com")
        source.bannerResult = Outcome.Success(listOf(banner))
        state.ensureLoaded()
        assertEquals(listOf(banner), state.banners)
        source.bannerResult = Outcome.Failure(AppError.Network("offline"))
        state.refresh()
        assertTrue(state.banners.isEmpty())
        source.bannerResult = Outcome.Success(listOf(banner.copy(title = "new")))
        state.refresh()
        assertEquals("new", state.banners.single().title)
    }

    @Test fun timelineDaysDefaultsToTodayAndSelectionSurvivesRefresh() = runBlocking {
        val source = Fake()
        val state = BangumiPageStateHolder(source)
        val episode = BangumiTimelineEpisode(1001, 11, "新番 A", "https://example.com/a.png", "第3话", "19:00")
        val yesterday = BangumiTimelineDay("12-26", 6, isToday = false, episodes = listOf(episode))
        val today = BangumiTimelineDay("12-27", 7, isToday = true, episodes = listOf(episode.copy(episodeId = 12)))
        source.timelineDayResult = Outcome.Success(listOf(yesterday, today))
        state.ensureLoaded()
        assertEquals(listOf(yesterday, today), state.timelineDays)
        // 默认停在「今天」
        assertEquals(today.key, state.selectedDay)
        // 用户切到别的日期后，刷新数据仍保留用户的选择
        state.selectDay(yesterday.key)
        assertEquals(yesterday.key, state.selectedDay)
        source.timelineDayResult = Outcome.Success(listOf(yesterday, today))
        state.refresh()
        assertEquals(yesterday.key, state.selectedDay)
        // 数据里没有今天时退回第一天
        source.timelineDayResult = Outcome.Success(listOf(yesterday.copy(isToday = false), today.copy(isToday = false)))
        state.refresh()
        assertEquals(yesterday.key, state.selectedDay)
    }
}
