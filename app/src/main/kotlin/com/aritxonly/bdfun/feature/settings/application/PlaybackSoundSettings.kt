package com.aritxonly.bdfun.feature.settings.application

import com.aritxonly.bdfun.core.domain.SettingsPreferences
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * 声音相关设置：响度均衡档位（EBU R128）与人声增强。
 *
 * 单独放一个文件，避免 PlaybackSettingsStateHolder 继续变长（尺寸审计有 400 行门槛）。
 * 旧的 `loudness_eq` 布尔开关只做一次迁移读取：true → 标准（1），false/缺省 → 关闭（0）。
 */
internal class PlaybackSoundSettings(
    prefs: SettingsPreferences,
    intCell: (String, Int) -> SettingsCell<Int>,
    boolCell: (String, Boolean) -> SettingsCell<Boolean>,
) {
    private val loudnessEqModeCell = intCell(
        "loudnessEqModeState",
        prefs.getInt("loudness_eq_mode", if (prefs.getBoolean("loudness_eq", false)) 1 else 0),
    )
    private val voiceEnhanceCell = boolCell("voiceEnhanceState", prefs.getBoolean("voice_enhance", false))

    val loudnessEqMode: ReadWriteProperty<Any?, Int> = object : ReadWriteProperty<Any?, Int> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): Int = loudnessEqModeCell.value.coerceIn(0, 2)

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
            val normalized = value.coerceIn(0, 2)
            loudnessEqModeCell.value = normalized
            prefs.edit().putInt("loudness_eq_mode", normalized).apply()
        }
    }

    val voiceEnhance: ReadWriteProperty<Any?, Boolean> = object : ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): Boolean = voiceEnhanceCell.value

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
            voiceEnhanceCell.value = value
            prefs.edit().putBoolean("voice_enhance", value).apply()
        }
    }
}
