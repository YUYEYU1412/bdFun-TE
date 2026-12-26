package com.aritxonly.bdfun.infra.bili

import com.aritxonly.bdfun.core.model.video.AiConclusion
import com.aritxonly.bdfun.infra.bili.mapper.aiConclusionErrorMessage
import com.aritxonly.bdfun.infra.bili.mapper.mapAiConclusion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * AI 视频总结（`/x/web-interface/view/conclusion/get`，需 WBI 签名与登录态）。
 * 外层 `code != 0` 由 dataRequest 抛 BiliException；内层 `data.code != 0` 表示生成中或不支持。
 */
internal suspend fun BiliApiContext.aiConclusion(bvid: String, cid: Long, upMid: Long): AiConclusion = withContext(Dispatchers.IO) {
    val params = buildMap {
        put("bvid", bvid)
        put("cid", cid.toString())
        if (upMid > 0L) put("up_mid", upMid.toString())
    }
    val data = dataRequest("/x/web-interface/view/conclusion/get", params, signed = true)
    val code = data.optInt("code", 0)
    if (code != 0) throw BiliException(code, aiConclusionErrorMessage(code))
    val model = data.optJSONObject("model_result") ?: return@withContext AiConclusion()
    mapAiConclusion(model)
}
