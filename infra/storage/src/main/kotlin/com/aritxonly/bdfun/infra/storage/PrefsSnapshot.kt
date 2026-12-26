package com.aritxonly.bdfun.infra.storage

import org.json.JSONArray
import org.json.JSONObject

/**
 * 一组 SharedPreferences 的类型化快照：按类型分桶保存，导入时逐桶写回，
 * 避免 JSON 数字丢失 int/float/long 区别导致 `getFloat` 读回时抛 ClassCastException。
 */
data class PrefsSnapshot(
    val bools: Map<String, Boolean> = emptyMap(),
    val ints: Map<String, Int> = emptyMap(),
    val longs: Map<String, Long> = emptyMap(),
    val floats: Map<String, Float> = emptyMap(),
    val strings: Map<String, String> = emptyMap(),
    val stringSets: Map<String, Set<String>> = emptyMap(),
) {
    val size: Int
        get() = bools.size + ints.size + longs.size + floats.size + strings.size + stringSets.size

    fun toJson(): JSONObject = JSONObject().apply {
        put("bools", JSONObject().apply { bools.forEach { (key, value) -> put(key, value) } })
        put("ints", JSONObject().apply { ints.forEach { (key, value) -> put(key, value) } })
        put("longs", JSONObject().apply { longs.forEach { (key, value) -> put(key, value) } })
        put("floats", JSONObject().apply { floats.forEach { (key, value) -> put(key, value.toDouble()) } })
        put("strings", JSONObject().apply { strings.forEach { (key, value) -> put(key, value) } })
        put("stringSets", JSONObject().apply {
            stringSets.forEach { (key, value) -> put(key, JSONArray(value.sorted())) }
        })
    }

    companion object {
        fun fromJson(json: JSONObject): PrefsSnapshot = PrefsSnapshot(
            bools = json.optJSONObject("bools").let { obj ->
                obj?.keys()?.asSequence()?.associateWith { obj.optBoolean(it) }.orEmpty()
            },
            ints = json.optJSONObject("ints").let { obj ->
                obj?.keys()?.asSequence()?.associateWith { obj.optInt(it) }.orEmpty()
            },
            longs = json.optJSONObject("longs").let { obj ->
                obj?.keys()?.asSequence()?.associateWith { obj.optLong(it) }.orEmpty()
            },
            floats = json.optJSONObject("floats").let { obj ->
                obj?.keys()?.asSequence()?.associateWith { obj.optDouble(it, 0.0).toFloat() }.orEmpty()
            },
            strings = json.optJSONObject("strings").let { obj ->
                obj?.keys()?.asSequence()?.associateWith { obj.optString(it) }.orEmpty()
            },
            stringSets = json.optJSONObject("stringSets").let { obj ->
                obj?.keys()?.asSequence()?.associateWith { key ->
                    val array = obj.optJSONArray(key) ?: JSONArray()
                    (0 until array.length()).mapNotNull { index -> array.optString(index).takeIf { it.isNotEmpty() } }.toSet()
                }.orEmpty()
            },
        )
    }
}
