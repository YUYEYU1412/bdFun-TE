package com.aritxonly.bdfun.core.model.video

data class VideoEpisode(
    val bvid: String,
    val aid: Long,
    val cid: Long,
    val title: String,
    val cover: String,
    val duration: Int,
    val play: Long = 0L,
    val danmaku: Long = 0L,
    val pubdate: Long = 0L,
    /** PGC 剧集的 ep_id；UGC 合集单集为 0。换集与评论区都以它为准。 */
    val epId: Long = 0L,
    /** PGC 选集卡片的短标题 / 分集标题 / 角标；UGC 合集为空。 */
    val label: VideoEpisodeLabel = VideoEpisodeLabel(),
) {
    /** PGC 选集卡片第一行的短标题（如「第 1248 话」「OP4」）；UGC 合集为空。 */
    val shortTitle: String get() = label.shortTitle
    /** PGC 选集卡片第二行的分集标题（long_title）；UGC 合集为空。 */
    val subtitle: String get() = label.subtitle
    /** 会员 / 限免等角标文案；空串表示没有。 */
    val badge: String get() = label.badge
}

/** PGC 选集卡片用到的三段文案。 */
data class VideoEpisodeLabel(
    val shortTitle: String = "",
    val subtitle: String = "",
    val badge: String = "",
)
