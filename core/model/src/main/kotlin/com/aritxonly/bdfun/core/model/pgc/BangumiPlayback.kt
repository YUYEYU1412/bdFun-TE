package com.aritxonly.bdfun.core.model.pgc

/** 番剧的一集。字段来自 `/pgc/view/web/season` 的 episodes / section。 */
data class BangumiEpisode(
    val epId: Long,
    val aid: Long,
    val cid: Long,
    /** 这一集对应的稿件 BV 号：站内播放复用它进视频详情页。 */
    val bvid: String = "",
    /** 接口短标题：正片是集数（如「1285」），花絮/OP 是短名（如「OP4」）。 */
    val title: String,
    val longTitle: String,
    val cover: String,
    val durationMs: Long,
    val stat: BangumiStat = BangumiStat(),
    /** 发布时间（epoch 秒）。 */
    val pubTime: Long = 0L,
    val meta: BangumiEpisodeMeta = BangumiEpisodeMeta(),
) {
    /** 分组标题：正片 / 预告 / 花絮…，来自 section.title。 */
    val sectionTitle: String get() = meta.sectionTitle
    /** 「第1话 云霄飞车杀人事件」这类展示名，接口未给时为空。 */
    val showTitle: String get() = meta.showTitle
    /** 会员 / 限免等角标文案；空串表示没有。 */
    val badge: String get() = meta.badge

    /** 选集按钮上显示的短名：优先接口的 show_title。 */
    val displayName: String get() = showTitle.ifBlank { if (longTitle.isBlank()) title else longTitle }
}

/** 单集的分组 / 展示名 / 角标（拆出来避免 BangumiEpisode 构造参数过多）。 */
data class BangumiEpisodeMeta(
    val sectionTitle: String = "正片",
    val showTitle: String = "",
    val badge: String = "",
)

/** 番剧统计；字段名来自 `/pgc/view/web/season` 的 stat 对象（单集 stat 也用同一形状）。 */
data class BangumiStat(
    val play: Long = 0L,
    val danmaku: Long = 0L,
    val like: Long = 0L,
    val coin: Long = 0L,
    val favorite: Long = 0L,
    val share: Long = 0L,
    val reply: Long = 0L,
)

/** 出品方信息（up_info）。 */
data class BangumiUpInfo(
    val mid: Long = 0L,
    val name: String = "",
    val avatar: String = "",
    val follower: Long = 0L,
    /** up_info.is_follow：是否已关注出品方账号（不是追番）。 */
    val isFollowed: Boolean = false,
)

/** 当前账号与这部番的关系（user_status）。 */
data class BangumiUserStatus(
    val followed: Boolean = false,
    /** 上次看到哪一集；未登录/未看过为 0。 */
    val lastEpId: Long = 0L,
)

/** 番剧的一个模块（OP / ED / SP / 花絮 …），来自 `/pgc/view/web/season` 的 section。 */
data class BangumiSection(
    val title: String,
    val episodes: List<BangumiEpisode> = emptyList(),
)

/** 同一部番的其他版本（TV 版 / 中配版 / 剧场版 …），来自 season 接口的 seasons。 */
data class BangumiSeasonRef(
    val seasonId: Long,
    val title: String,
    val cover: String = "",
    val badge: String = "",
    val indexShow: String = "",
)

/** 番剧详情页底部的「番剧推荐」一项，来自 `/pgc/web/recommend/related/recommend` 的 season。 */
data class BangumiRecommendSeason(
    val seasonId: Long,
    val title: String,
    val cover: String,
    val badge: String = "",
    val indexShow: String = "",
    val rating: String = "",
    val seasonType: Int = 0,
)

/** 一部番剧的基本信息 + 全部剧集。 */
data class BangumiSeason(
    val seasonId: Long,
    val title: String,
    val cover: String,
    /** 评分文本，如 9.5；无评分是空串。 */
    val rating: String,
    val evaluate: String,
    val subtitle: String,
    /** 全部剧集：正片在前（共 [mainEpisodeCount] 集），后面是 section 里的花絮/预告等。 */
    val episodes: List<BangumiEpisode>,
    /** 1 番剧 / 2 电影 / 3 纪录片 / 4 国创 / 5 电视剧 / 7 综艺。 */
    val type: Int = 0,
    val stat: BangumiStat = BangumiStat(),
    val up: BangumiUpInfo = BangumiUpInfo(),
    val userStatus: BangumiUserStatus = BangumiUserStatus(),
    val meta: BangumiSeasonMeta = BangumiSeasonMeta(),
) {
    /** 正片集数；[episodes] 里前 [mainEpisodeCount] 条是正片，其余来自 section。 */
    val mainEpisodeCount: Int get() = meta.mainEpisodeCount
    /** OP / ED / SP / 花絮等模块；正片为空时这些就是全部内容。 */
    val sections: List<BangumiSection> get() = meta.sections
    /** 同一部番的其他版本（TV 版 / 中配版 …）。 */
    val seasons: List<BangumiSeasonRef> get() = meta.seasons
    /** 更新信息：new_ep.title（如「1285」）、new_ep.desc（如「每周六19:30更新」）。 */
    val newEpTitle: String get() = meta.newEpTitle
    val newEpDesc: String get() = meta.newEpDesc
    /** publish.is_finish == 1 表示已完结。 */
    val isFinished: Boolean get() = meta.isFinished
    /** 开播时间文案，如「2020年04月30日19:00」。 */
    val pubTimeShow: String get() = meta.pubTimeShow
    /** 系列追番文案，如「944.3万系列追番」。 */
    val followText: String get() = meta.followText
}

/** 番剧详情的扩展字段（更新信息、版本列表、OP 等模块），单独成组控制构造参数数量。 */
data class BangumiSeasonMeta(
    /** 正片集数；[episodes] 里前 [mainEpisodeCount] 条是正片，其余来自 section。 */
    val mainEpisodeCount: Int = 0,
    /** OP / ED / SP / 花絮等模块；正片为空时这些就是全部内容。 */
    val sections: List<BangumiSection> = emptyList(),
    /** 同一部番的其他版本（TV 版 / 中配版 …）。 */
    val seasons: List<BangumiSeasonRef> = emptyList(),
    /** 更新信息：new_ep.title（如「1285」）、new_ep.desc（如「每周六19:30更新」）。 */
    val newEpTitle: String = "",
    val newEpDesc: String = "",
    /** publish.is_finish == 1 表示已完结。 */
    val isFinished: Boolean = false,
    /** 开播时间文案，如「2020年04月30日19:00」。 */
    val pubTimeShow: String = "",
    /** 系列追番文案，如「944.3万系列追番」。 */
    val followText: String = "",
)
