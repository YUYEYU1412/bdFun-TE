package com.aritxonly.bdfun.core.domain

import com.aritxonly.bdfun.core.model.video.SponsorCategory
import com.aritxonly.bdfun.core.model.video.SponsorCategoryAction
import com.aritxonly.bdfun.core.model.video.SponsorSegment
import kotlin.random.Random

/** 空降助手默认服务器（BilibiliSponsorBlock 镜像，与 PiliPlus 一致）。 */
const val DEFAULT_SPONSOR_SERVER = "https://bsb.prts.cc"

/** 空降助手模式：0 关闭 / 1 提示 / 2 自动跳过；旧布尔配置迁移后只会落在 0 或 1。 */
enum class SponsorSkipAction { Off, Prompt, Auto }

fun sponsorSkipAction(mode: Int): SponsorSkipAction = when (mode) {
    0 -> SponsorSkipAction.Off
    2 -> SponsorSkipAction.Auto
    else -> SponsorSkipAction.Prompt
}

/** 片段最终处理方式：全局模式、类别设置与最短时长共同决定。 */
enum class SponsorSegmentAction { Ignore, ShowOnly, Prompt, SkipAlways, SkipOnce }

/** 当前播放位置命中的空降片段。 */
data class SponsorSegmentMatch(val segment: SponsorSegment, val action: SponsorSegmentAction)

/** 空降助手完整设置的播放器侧只读快照。 */
data class SponsorBlockConfig(
    val mode: Int = 0,
    val categoryActions: Map<SponsorCategory, SponsorCategoryAction> = emptyMap(),
    val minDurationMs: Long = 0L,
    val showToast: Boolean = true,
    val track: Boolean = true,
    val server: String = DEFAULT_SPONSOR_SERVER,
    val categoryColors: Map<SponsorCategory, Long> = emptyMap(),
)

/** 规范化服务器地址：去掉首尾空白与末尾斜杠，空串回退默认服务器。 */
fun normalizeSponsorServer(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    return if (trimmed.isEmpty()) DEFAULT_SPONSOR_SERVER else trimmed
}

/** 固定顺序解码 12 个类别的处理方式（每类一位数字，缺失或非法按「跟随全局」）。 */
fun parseSponsorCategoryActions(raw: String): Map<SponsorCategory, SponsorCategoryAction> =
    SponsorCategory.entries.associateWith { category ->
        SponsorCategoryAction.fromCode(raw.getOrNull(category.ordinal)?.digitToIntOrNull() ?: 0)
    }

fun encodeSponsorCategoryActions(actions: Map<SponsorCategory, SponsorCategoryAction>): String =
    SponsorCategory.entries.joinToString("") { (actions[it] ?: SponsorCategoryAction.FollowGlobal).code.toString() }

/** 固定顺序解码 12 个类别的自定义颜色（6 位十六进制，逗号分隔）；空串或非法项回退类别默认色。 */
fun parseSponsorCategoryColors(raw: String): Map<SponsorCategory, Long> {
    val parts = raw.split(',')
    return SponsorCategory.entries.associateWith { category ->
        val hex = parts.getOrNull(category.ordinal)?.trim().orEmpty()
        val rgb = if (hex.length == 6) hex.toLongOrNull(16) else null
        if (rgb != null) 0xFF000000L or rgb else category.defaultColor
    }
}

fun encodeSponsorCategoryColors(colors: Map<SponsorCategory, Long>): String =
    SponsorCategory.entries.joinToString(",") { category ->
        String.format("%06X", (colors[category] ?: category.defaultColor) and 0xFFFFFFL)
    }

/** 类别实际颜色：没有自定义时用类别默认色。 */
fun sponsorCategoryColor(category: SponsorCategory?, colors: Map<SponsorCategory, Long>): Long =
    category?.let { colors[it] ?: it.defaultColor } ?: 0xFFFFFFFFL

/** 随机生成 32 位十六进制的空降助手用户 ID（与 PiliPlus 的「随机」按钮一致）。 */
fun randomSponsorUserId(random: Random = Random.Default): String =
    buildString(32) { repeat(32) { append("0123456789abcdef"[random.nextInt(16)]) } }

/** 把持久化设置折算成播放器使用的配置快照。 */
fun SponsorSettings.sponsorBlockConfig(): SponsorBlockConfig = SponsorBlockConfig(
    mode = sponsorSkipMode,
    categoryActions = parseSponsorCategoryActions(sponsorCategoryActions),
    minDurationMs = (sponsorMinDurationSec.coerceAtLeast(0f) * 1000f).toLong(),
    showToast = sponsorShowToast,
    track = sponsorTrack,
    server = normalizeSponsorServer(sponsorServer),
    categoryColors = parseSponsorCategoryColors(sponsorCategoryColors),
)

/** 单个片段的最终处理方式；过短或起止非法的片段退化为「仅显示」。 */
fun sponsorSegmentAction(
    segment: SponsorSegment, mode: Int,
    actions: Map<SponsorCategory, SponsorCategoryAction>, minDurationMs: Long,
): SponsorSegmentAction {
    val skip = sponsorSkipAction(mode)
    if (skip == SponsorSkipAction.Off) return SponsorSegmentAction.Ignore
    val categoryAction = SponsorCategory.fromKey(segment.category)?.let { actions[it] }
        ?: SponsorCategoryAction.FollowGlobal
    if (categoryAction == SponsorCategoryAction.Disabled) return SponsorSegmentAction.Ignore
    if (segment.endMs <= segment.startMs || segment.endMs - segment.startMs < minDurationMs) {
        return SponsorSegmentAction.ShowOnly
    }
    return when (categoryAction) {
        SponsorCategoryAction.AlwaysSkip -> SponsorSegmentAction.SkipAlways
        SponsorCategoryAction.SkipOnce -> SponsorSegmentAction.SkipOnce
        SponsorCategoryAction.ManualSkip -> SponsorSegmentAction.Prompt
        SponsorCategoryAction.ShowOnly -> SponsorSegmentAction.ShowOnly
        SponsorCategoryAction.Disabled -> SponsorSegmentAction.Ignore
        SponsorCategoryAction.FollowGlobal ->
            if (skip == SponsorSkipAction.Auto) SponsorSegmentAction.SkipOnce else SponsorSegmentAction.Prompt
    }
}

/** 进度条上需要显示圆点的片段：剔除禁用类别（关闭时为空）。 */
fun sponsorVisibleSegments(
    segments: List<SponsorSegment>, mode: Int,
    actions: Map<SponsorCategory, SponsorCategoryAction>,
): List<SponsorSegment> {
    if (sponsorSkipAction(mode) == SponsorSkipAction.Off) return emptyList()
    return segments.filter { segment ->
        val categoryAction = SponsorCategory.fromKey(segment.category)?.let { actions[it] }
            ?: SponsorCategoryAction.FollowGlobal
        categoryAction != SponsorCategoryAction.Disabled
    }
}

/**
 * 当前播放位置命中的片段：沿用接口顺序与左闭右开区间。
 * 手动关闭过（[dismissed]）或已「跳过一次」（[skippedOnce]，本次视频内不再自动跳）的片段不再命中。
 */
fun activeSponsorSegment(
    segments: List<SponsorSegment>, positionMs: Long, mode: Int,
    actions: Map<SponsorCategory, SponsorCategoryAction>, minDurationMs: Long,
    dismissed: Set<String>, skippedOnce: Set<String>,
): SponsorSegmentMatch? {
    if (sponsorSkipAction(mode) == SponsorSkipAction.Off) return null
    val segment = segments.firstOrNull {
        positionMs >= it.startMs && positionMs < it.endMs && it.uuid !in dismissed
    } ?: return null
    val action = sponsorSegmentAction(segment, mode, actions, minDurationMs)
    if (action == SponsorSegmentAction.SkipOnce && segment.uuid in skippedOnce) return null
    return SponsorSegmentMatch(segment, action)
}
