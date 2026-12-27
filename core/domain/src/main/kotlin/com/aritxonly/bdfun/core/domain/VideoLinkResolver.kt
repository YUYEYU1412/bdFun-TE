package com.aritxonly.bdfun.core.domain

sealed interface VideoLinkResolution {
    data class Resolved(val bvid: String) : VideoLinkResolution
    data class Pgc(val seasonId: Long, val epId: Long) : VideoLinkResolution
    data class Live(val roomId: Long) : VideoLinkResolution
    data class Article(val cvId: Long) : VideoLinkResolution
    data class Opus(val opusId: String) : VideoLinkResolution
    data class Space(val mid: Long) : VideoLinkResolution
    data object Unresolved : VideoLinkResolution
}

/** 沿用外部入口的静默失败：不支持/重定向失败返回Unresolved，协程取消继续抛出。 */
fun interface VideoLinkResolver {
    suspend fun resolve(text: String): VideoLinkResolution
}
