package com.aritxonly.bdfun.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.core.model.video.VideoDetail
import com.aritxonly.bdfun.core.model.video.VideoItem
import com.aritxonly.bdfun.core.model.video.VideoPage
import com.aritxonly.bdfun.core.model.pgc.BangumiRecommendSeason

/** 番剧详情尾部需要的状态与动作（打包传入，避免 videoDetailTail 参数过多）。 */
class PgcTailState(
    val related: List<BangumiRecommendSeason> = emptyList(),
    val onOpenSeason: (Long) -> Unit = {},
    val onSwitchSeason: (Long) -> Unit = {},
)

fun androidx.compose.foundation.lazy.LazyListScope.videoDetailTail(
    detail: VideoDetail?, metaReady: Boolean, currentCid: Long, error: String?, related: List<VideoItem>,
    textColor: Color,
    onPage: (VideoPage) -> Unit, onRelated: (VideoItem) -> Unit, slots: VideoDetailTailSlots,
    maxSheetHeight: androidx.compose.ui.unit.Dp,
    subscription: VideoCollectionSubscription? = null,
    pgc: PgcTailState = PgcTailState(),
) {
    videoDetailPages(detail, metaReady, currentCid, onPage, slots, maxSheetHeight)
    if (detail?.isPgc == true) {
        // 番剧/影视：原版 B 站样式的选集（版本标签 + 剧集卡片 + 展开面板）与 OP/ED/SP 模块。
        videoDetailPgcEpisodes(detail, metaReady, currentCid, onPage, maxSheetHeight, pgc.onSwitchSeason)
        videoDetailPgcModules(detail, metaReady, currentCid, onPage, slots.cover)
    } else {
        videoDetailCollection(detail, metaReady, currentCid, onPage, slots, maxSheetHeight, subscription)
    }
    if (error != null) {
        item(key = "error") {
            Text(
                text = error,
                modifier = Modifier.padding(16.dp),
                color = textColor,
                fontSize = 13.sp,
            )
        }
    }

    videoDetailPgcRelated(metaReady, pgc.related, pgc.onOpenSeason, slots.cover)
    videoDetailRelated(related, metaReady, onRelated, slots)
}
