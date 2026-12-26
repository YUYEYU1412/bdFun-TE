package com.aritxonly.bdfun.core.model.video

/** 弹幕的发送者/展示标记与智能云屏蔽权重；单独成组，避免 [DanmakuItem] 构造参数超过 12 个。 */
data class DanmakuTraits(
    /** 自己刚发送的弹幕：渲染时加圆角底。 */
    val self: Boolean = false,
    /** 会员渐变彩色弹幕。 */
    val vipColor: Boolean = false,
    /** UP 主身份弹幕。 */
    val upIdentity: Boolean = false,
    /**
     * 智能云屏蔽权重：来自分段接口的 `weight` 字段（实测 8..11，越高越"优质"）。
     * 设置里的「智能云屏蔽 N 级」会隐藏 `weight < N` 的弹幕；XML 兜底接口没有该字段，按 [DANMAKU_WEIGHT_MAX] 处理。
     */
    val weight: Int = 0,
)

/** 智能云屏蔽等级上限（与 PiliPlus 的 0..11 档一致）；XML 兜底弹幕没有权重，按此值视为不被过滤。 */
const val DANMAKU_WEIGHT_MAX = 11

data class DanmakuItem(
    val timeMs: Long,
    val mode: Int,
    val color: Int,
    val size: Float,
    val text: String,
    /** 服务端弹幕 id，用于热门弹幕去重 / 点赞。 */
    val id: Long = 0L,
    /** 服务端点赞数（分段弹幕接口 like 字段）。 */
    val likeCount: Long = 0L,
    /** 服务端合并的重复弹幕数量（count 字段）。 */
    val count: Int = 0,
    val userHash: String = "",
    val traits: DanmakuTraits = DanmakuTraits(),
) {
    val self: Boolean get() = traits.self
    val vipColor: Boolean get() = traits.vipColor
    val upIdentity: Boolean get() = traits.upIdentity
    val weight: Int get() = traits.weight
}
