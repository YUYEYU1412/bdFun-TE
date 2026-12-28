package com.aritxonly.bdfun.feature.library.application

import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.domain.CinemaDiscoverRepository
import com.aritxonly.bdfun.core.domain.PgcDiscoverRepository
import com.aritxonly.bdfun.core.domain.SeasonFavoriteRepository
import com.aritxonly.bdfun.core.model.pgc.BangumiCard
import com.aritxonly.bdfun.core.model.pgc.CollectedSeason
import com.aritxonly.bdfun.core.model.pgc.CollectedSeasonPage
import com.aritxonly.bdfun.core.model.pgc.PgcFollowPage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class LibraryFollowStateHolderTest {
    private fun card(id: Long, title: String) = BangumiCard(seasonId = id, title = title, cover = "")
    private fun season(id: Long, title: String) = CollectedSeason(id = id, mid = 9, title = title, cover = "")

    private class AnimeSource : PgcDiscoverRepository {
        var pages = mutableMapOf<Int, PgcFollowPage>()
        override suspend fun following(page: Int): Outcome<PgcFollowPage> =
            Outcome.Success(pages[page] ?: PgcFollowPage())
        override suspend fun recommend(page: Int) = Outcome.Success(emptyList<BangumiCard>())
        override suspend fun timeline() = Outcome.Success(emptyList<BangumiCard>())
        override suspend fun seasonIntro(seasonId: Long) = Outcome.Success("")
    }

    private class CinemaSource : CinemaDiscoverRepository {
        var pages = mutableMapOf<Int, PgcFollowPage>()
        override suspend fun following(page: Int): Outcome<PgcFollowPage> =
            Outcome.Success(pages[page] ?: PgcFollowPage())
        override suspend fun recommend(page: Int) = Outcome.Success(emptyList<BangumiCard>())
        override suspend fun timeline() = Outcome.Success(emptyList<BangumiCard>())
        override suspend fun seasonIntro(seasonId: Long) = Outcome.Success("")
    }

    private class SeasonSource : SeasonFavoriteRepository {
        var pages = mutableMapOf<Int, CollectedSeasonPage>()
        override suspend fun collectedSeasons(page: Int): Outcome<CollectedSeasonPage> =
            Outcome.Success(pages[page] ?: CollectedSeasonPage())
    }

    private fun rowIds(state: LibraryFollowState) = state.visible.map { row ->
        when (row) {
            is FollowRow.Pgc -> row.card.seasonId
            is FollowRow.Collection -> row.season.id
        }
    }

    @Test fun refreshLoadsAllSourcesAndFilters() = runBlocking {
        val anime = AnimeSource().apply { pages[1] = PgcFollowPage(listOf(card(1, "番剧一")), 2) }
        val cinema = CinemaSource().apply { pages[1] = PgcFollowPage(listOf(card(11, "电影一")), 1) }
        val seasons = SeasonSource().apply { pages[1] = CollectedSeasonPage(listOf(season(21, "合集一")), 1, false) }
        val holder = LibraryFollowStateHolder(anime, cinema, seasons)
        holder.ensureLoaded()
        assertEquals(listOf(1L, 21L, 11L), rowIds(holder.state.value))
        holder.setFilter(FollowFilter.Anime)
        assertEquals(listOf(1L), rowIds(holder.state.value))
        holder.setFilter(FollowFilter.Cinema)
        assertEquals(listOf(11L), rowIds(holder.state.value))
        holder.setFilter(FollowFilter.Collection)
        assertEquals(listOf(21L), rowIds(holder.state.value))
    }

    @Test fun loadMoreAppendsNextPageOnlyForNeededSources() = runBlocking {
        val anime = AnimeSource().apply {
            pages[1] = PgcFollowPage(listOf(card(1, "番剧一")), 2)
            pages[2] = PgcFollowPage(listOf(card(2, "番剧二")), 2)
        }
        val cinema = CinemaSource().apply {
            pages[1] = PgcFollowPage(listOf(card(11, "电影一")), 1)
        }
        val holder = LibraryFollowStateHolder(anime, cinema, SeasonSource())
        holder.ensureLoaded()
        holder.setFilter(FollowFilter.Anime)
        holder.loadMore()
        assertEquals(listOf(1L, 2L), holder.state.value.anime.items.map { it.seasonId })
        assertEquals(2, holder.state.value.anime.page)
        assertEquals(1, holder.state.value.cinema.page)
    }

    @Test fun collectionFilterPagingUsesHasMore() = runBlocking {
        val anime = AnimeSource().apply { pages[1] = PgcFollowPage(listOf(card(1, "番剧一")), 2) }
        val seasons = SeasonSource().apply {
            pages[1] = CollectedSeasonPage(listOf(season(21, "合集一")), 2, true)
            pages[2] = CollectedSeasonPage(listOf(season(22, "合集二")), 2, false)
        }
        val holder = LibraryFollowStateHolder(anime, CinemaSource(), seasons)
        holder.ensureLoaded()
        holder.setFilter(FollowFilter.Collection)
        holder.loadMore()
        assertEquals(listOf(21L, 22L), holder.state.value.collections.items.map { it.id })
        assertEquals(2, holder.state.value.collections.page)
        assertFalse(holder.state.value.collections.more)
        assertEquals(1, holder.state.value.anime.page)
    }
}
