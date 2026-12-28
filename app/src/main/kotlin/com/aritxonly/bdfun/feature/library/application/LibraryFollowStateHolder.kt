package com.aritxonly.bdfun.feature.library.application

import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.common.messageOr
import com.aritxonly.bdfun.core.domain.CinemaDiscoverRepository
import com.aritxonly.bdfun.core.domain.PgcDiscoverRepository
import com.aritxonly.bdfun.core.domain.SeasonFavoriteRepository
import com.aritxonly.bdfun.core.model.pgc.BangumiCard
import com.aritxonly.bdfun.core.model.pgc.CollectedSeason
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 追更页分类：全部 = 追番 + 追剧 + 合集。 */
enum class FollowFilter(val label: String) { All("全部"), Anime("追番"), Cinema("追剧"), Collection("合集") }

/** 追更列表的一行：追番/追剧卡片或收藏的合集。 */
sealed interface FollowRow {
    data class Pgc(val card: BangumiCard) : FollowRow
    data class Collection(val season: CollectedSeason) : FollowRow
}

/** 追更里的一路数据（追番 / 追剧 / 合集）：已加载条目、已拉页数、是否还有下一页。 */
data class FollowSource<T>(
    val items: List<T> = emptyList(),
    val page: Int = 0,
    val more: Boolean = true,
)

data class LibraryFollowState(
    val filter: FollowFilter = FollowFilter.All,
    val anime: FollowSource<BangumiCard> = FollowSource(),
    val cinema: FollowSource<BangumiCard> = FollowSource(),
    val collections: FollowSource<CollectedSeason> = FollowSource(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val loaded: Boolean = false,
) {
    val visible: List<FollowRow>
        get() = when (filter) {
            FollowFilter.Anime -> anime.items.map(FollowRow::Pgc)
            FollowFilter.Cinema -> cinema.items.map(FollowRow::Pgc)
            FollowFilter.Collection -> collections.items.map(FollowRow::Collection)
            FollowFilter.All -> interleave(
                interleave(anime.items, cinema.items).map(FollowRow::Pgc),
                collections.items.map(FollowRow::Collection),
            )
        }

    val canLoadMore: Boolean
        get() = when (filter) {
            FollowFilter.Anime -> anime.more
            FollowFilter.Cinema -> cinema.more
            FollowFilter.Collection -> collections.more
            FollowFilter.All -> anime.more || cinema.more || collections.more
        }
}

private fun <T> interleave(first: List<T>, second: List<T>): List<T> {
    val out = ArrayList<T>(first.size + second.size)
    val max = maxOf(first.size, second.size)
    for (i in 0 until max) {
        first.getOrNull(i)?.let(out::add)
        second.getOrNull(i)?.let(out::add)
    }
    return out
}

/** 追更页：分别拉取「追番（type=1）」「追剧（type=2）」与收藏的合集，客户端按分类筛选。 */
internal class LibraryFollowStateHolder(
    private val anime: PgcDiscoverRepository,
    private val cinema: CinemaDiscoverRepository,
    private val seasons: SeasonFavoriteRepository,
) {
    private val mutable = MutableStateFlow(LibraryFollowState())
    val state = mutable.asStateFlow()

    fun setFilter(filter: FollowFilter) {
        mutable.update { it.copy(filter = filter) }
    }

    suspend fun ensureLoaded() {
        val current = state.value
        if (!current.loaded && !current.loading) refresh()
    }

    suspend fun refresh() {
        if (state.value.loading) return
        mutable.update { it.copy(loading = true, error = null) }
        try {
            val animeResult = anime.following(1)
            val cinemaResult = cinema.following(1)
            val seasonResult = seasons.collectedSeasons(1)
            val animePage = (animeResult as? Outcome.Success)?.value
            val cinemaPage = (cinemaResult as? Outcome.Success)?.value
            val seasonPage = (seasonResult as? Outcome.Success)?.value
            if (animePage == null && cinemaPage == null && seasonPage == null) {
                val error = ((animeResult as? Outcome.Failure)?.error
                    ?: (cinemaResult as? Outcome.Failure)?.error
                    ?: (seasonResult as? Outcome.Failure)?.error)?.messageOr("追更列表加载失败")
                mutable.update { it.copy(error = error, loaded = true) }
                return
            }
            mutable.update {
                it.copy(
                    anime = FollowSource(animePage?.cards.orEmpty(), if (animePage != null) 1 else 0,
                        hasMore(animePage?.cards.orEmpty(), animePage?.total ?: 0)),
                    cinema = FollowSource(cinemaPage?.cards.orEmpty(), if (cinemaPage != null) 1 else 0,
                        hasMore(cinemaPage?.cards.orEmpty(), cinemaPage?.total ?: 0)),
                    collections = FollowSource(seasonPage?.items.orEmpty(), if (seasonPage != null) 1 else 0,
                        seasonPage?.hasMore ?: false),
                    loaded = true,
                )
            }
        } finally {
            mutable.update { it.copy(loading = false) }
        }
    }

    suspend fun loadMore() {
        val current = state.value
        if (current.loading || current.loadingMore) return
        val needAnime = current.filter != FollowFilter.Cinema && current.filter != FollowFilter.Collection && current.anime.more
        val needCinema = current.filter != FollowFilter.Anime && current.filter != FollowFilter.Collection && current.cinema.more
        val needSeasons = current.filter != FollowFilter.Anime && current.filter != FollowFilter.Cinema && current.collections.more
        if (!needAnime && !needCinema && !needSeasons) return
        mutable.update { it.copy(loadingMore = true, error = null) }
        try {
            val nextAnime = if (needAnime) anime.following(current.anime.page + 1) else null
            val nextCinema = if (needCinema) cinema.following(current.cinema.page + 1) else null
            val nextSeasons = if (needSeasons) seasons.collectedSeasons(current.collections.page + 1) else null
            val animePage = (nextAnime as? Outcome.Success)?.value
            val cinemaPage = (nextCinema as? Outcome.Success)?.value
            val seasonPage = (nextSeasons as? Outcome.Success)?.value
            mutable.update { state ->
                state.copy(
                    anime = animePage?.let { page ->
                        val items = (state.anime.items + page.cards).distinctBy { it.seasonId }
                        state.anime.copy(items = items, page = state.anime.page + 1, more = hasMore(items, page.total))
                    } ?: state.anime,
                    cinema = cinemaPage?.let { page ->
                        val items = (state.cinema.items + page.cards).distinctBy { it.seasonId }
                        state.cinema.copy(items = items, page = state.cinema.page + 1, more = hasMore(items, page.total))
                    } ?: state.cinema,
                    collections = seasonPage?.let { page ->
                        val items = (state.collections.items + page.items).distinctBy { it.id }
                        state.collections.copy(items = items, page = state.collections.page + 1, more = page.hasMore)
                    } ?: state.collections,
                )
            }
        } finally {
            mutable.update { it.copy(loadingMore = false) }
        }
    }

    private fun <T> hasMore(items: List<T>, total: Int): Boolean {
        if (items.isEmpty()) return false
        return if (total > 0) items.size < total else items.size >= FollowPageSize
    }

    private companion object {
        const val FollowPageSize = 15
    }
}
