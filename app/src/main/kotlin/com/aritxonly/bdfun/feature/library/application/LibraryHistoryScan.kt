package com.aritxonly.bdfun.feature.library.application

import com.aritxonly.bdfun.core.common.AppError
import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.model.library.HistoryItem
import com.aritxonly.bdfun.core.model.library.HistoryPage

internal data class HistoryScanResult(
    val entries: List<HistoryItem>, val max: Long, val viewAt: Long,
    val business: String, val hasMore: Boolean, val error: AppError? = null,
)

/** 番剧/影视没有服务端 type 过滤：本地扫描到足够填满一屏的匹配项再一次性发布。 */
private const val HistoryScanLimit = 8
private const val HistoryMatchTarget = 12

internal suspend fun scanHistory(
    category: HistoryCategory,
    loadPage: suspend (type: String, max: Long, viewAt: Long, business: String) -> Outcome<HistoryPage>,
    enrich: suspend (List<HistoryItem>) -> List<HistoryItem>,
    isCurrent: () -> Boolean,
): HistoryScanResult {
    val type = category.historyApiType()
    val collected = ArrayList<HistoryItem>()
    var max = 0L
    var viewAt = 0L
    var business = ""
    var more = true
    var pages = 0
    var failure: AppError? = null
    while (pages < HistoryScanLimit) {
        val result = loadPage(type, max, viewAt, business)
        if (!isCurrent()) return HistoryScanResult(collected, max, viewAt, business, more)
        if (result is Outcome.Failure) {
            failure = result.error
            more = false
            break
        }
        val page = (result as Outcome.Success).value
        val items = if (pages == 0) enrich(page.items) else page.items
        val known = collected.mapTo(HashSet()) { it.id }
        collected += items.filter { known.add(it.id) }
        pages++
        max = page.max
        viewAt = page.viewAt
        business = page.business
        more = page.hasMore && page.items.isNotEmpty()
        if (!category.needsClientFilter) break
        if (collected.count { it.historyCategory() == category } >= HistoryMatchTarget) break
        if (!more) break
    }
    return HistoryScanResult(collected, max, viewAt, business, more, failure)
}
