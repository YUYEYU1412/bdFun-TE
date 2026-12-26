package com.aritxonly.bdfun.infra.bili

import org.json.JSONObject
import com.aritxonly.bdfun.core.domain.*
import com.aritxonly.bdfun.core.model.video.*
import com.aritxonly.bdfun.core.model.comment.*
import com.aritxonly.bdfun.core.model.user.*
import com.aritxonly.bdfun.core.model.feed.*
import com.aritxonly.bdfun.core.model.message.*
import com.aritxonly.bdfun.core.model.library.*
import com.aritxonly.bdfun.infra.bili.mapper.*
import com.aritxonly.bdfun.infra.bili.BILI_API as API
import com.aritxonly.bdfun.infra.bili.BILI_APP_KEY as APP_KEY
import com.aritxonly.bdfun.infra.bili.BILI_APP_SEC as APP_SEC

internal suspend fun BiliApiContext.dataRequest(
    path: String,
    params: Map<String, String>,
    signed: Boolean = false,
    base: String = API,
    method: String = "GET",
    referer: String? = null,
    userAgent: String? = null,
    headers: Map<String, String> = emptyMap(),
): JSONObject =
    requests.dataRequest(path, params, signed, base, method, referer, userAgent, headers)

internal suspend fun BiliApiContext.rawRequest(
    path: String,
    params: Map<String, String>,
    signed: Boolean = false,
    base: String = API,
    method: String = "GET",
    referer: String? = null,
    tolerateEmptyBody: Boolean = false,
    userAgent: String? = null,
    headers: Map<String, String> = emptyMap(),
): JSONObject =
    requests.rawRequest(path, params, signed, base, method, referer, tolerateEmptyBody, userAgent, headers)

internal suspend fun BiliApiContext.postRequest(
    path: String,
    params: Map<String, String>,
    tolerateEmptyBody: Boolean = true,
): JSONObject =
    requests.postRequest(path, params, tolerateEmptyBody)

/**
 * 给 app.bilibili.com 的接口补上 App 签名。
 * 规则：params 按 key 排序 → 拼成 a=b&c=d → 末尾接 appsec → MD5。
 * 网页的 WBI 签名在这类接口上无效，会直接返回 -400。
 */

internal fun BiliApiContext.signAppParams(
    params: MutableMap<String, String>,
    appKey: String = APP_KEY,
    appSec: String = APP_SEC,
    includeAccessKey: Boolean = true,
) {
    appSigner.sign(
        params, appKey, appSec,
        if (includeAccessKey) cookieJar.value("access_key") else null,
    )
}
