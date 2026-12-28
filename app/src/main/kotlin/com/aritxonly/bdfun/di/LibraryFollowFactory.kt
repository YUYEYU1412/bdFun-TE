package com.aritxonly.bdfun.di

import com.aritxonly.bdfun.feature.library.application.LibraryFollowStateHolder
import com.aritxonly.bdfun.infra.bili.BiliBackend
import com.aritxonly.bdfun.infra.bili.BiliCinemaDiscoverRepository
import com.aritxonly.bdfun.infra.bili.BiliPgcDiscoverRepository
import com.aritxonly.bdfun.infra.bili.BiliSeasonFavoriteRepository

internal fun libraryFollowStateHolder(api: BiliBackend) =
    LibraryFollowStateHolder(
        BiliPgcDiscoverRepository(api),
        BiliCinemaDiscoverRepository(api),
        BiliSeasonFavoriteRepository(api),
    )
