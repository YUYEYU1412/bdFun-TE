package com.aritxonly.bdfun.feature.settings.application

import com.aritxonly.bdfun.core.domain.DEFAULT_SPONSOR_SERVER
import com.aritxonly.bdfun.core.domain.SearchHistoryCodec
import com.aritxonly.bdfun.core.domain.SettingsPreferences
import com.aritxonly.bdfun.core.domain.SponsorSettings

/** 空降助手完整设置：模式、类别处理方式、最短时长、提示、统计、用户 ID、服务器与类别颜色。 */
internal class SponsorSettingsStateHolder(
    prefs: SettingsPreferences,
    values: SettingsValuesStateHolder,
    floats: FloatSettingsWriter,
    codec: SearchHistoryCodec,
) : SettingsGroupStateHolder(prefs, values, floats, codec), SponsorSettings {
    private val sponsorSkipModeState = stateCell("sponsorSkipModeState", prefs.getInt("sponsor_skip_mode", 1))
    private val sponsorCategoryActionsState =
        stateCell("sponsorCategoryActionsState", prefs.getString("sponsor_category_actions", "").orEmpty())
    private val sponsorMinDurationState =
        stateCell("sponsorMinDurationState", prefs.getFloat("sponsor_min_duration_sec", 0f))
    private val sponsorShowToastState = stateCell("sponsorShowToastState", prefs.getBoolean("sponsor_show_toast", true))
    private val sponsorTrackState = stateCell("sponsorTrackState", prefs.getBoolean("sponsor_track", true))
    private val sponsorUserIdState = stateCell("sponsorUserIdState", prefs.getString("sponsor_user_id", "").orEmpty())
    private val sponsorServerState =
        stateCell("sponsorServerState", prefs.getString("sponsor_server", DEFAULT_SPONSOR_SERVER)?.takeIf { it.isNotBlank() } ?: DEFAULT_SPONSOR_SERVER)
    private val sponsorCategoryColorsState =
        stateCell("sponsorCategoryColorsState", prefs.getString("sponsor_category_colors", "").orEmpty())

    override var sponsorSkipMode: Int
        get() = sponsorSkipModeState.value.coerceIn(0, 2)
        set(value) {
            sponsorSkipModeState.value = value.coerceIn(0, 2)
            prefs.edit().putInt("sponsor_skip_mode", sponsorSkipModeState.value).apply()
        }

    override var sponsorCategoryActions: String
        get() = sponsorCategoryActionsState.value
        set(value) {
            sponsorCategoryActionsState.value = value
            prefs.edit().putString("sponsor_category_actions", value).apply()
        }

    override var sponsorMinDurationSec: Float
        get() = sponsorMinDurationState.value.coerceIn(0f, 600f)
        set(value) {
            sponsorMinDurationState.value = value.coerceIn(0f, 600f)
            prefs.edit().putFloat("sponsor_min_duration_sec", sponsorMinDurationState.value).apply()
        }

    override var sponsorShowToast: Boolean
        get() = sponsorShowToastState.value
        set(value) {
            sponsorShowToastState.value = value
            prefs.edit().putBoolean("sponsor_show_toast", value).apply()
        }

    override var sponsorTrack: Boolean
        get() = sponsorTrackState.value
        set(value) {
            sponsorTrackState.value = value
            prefs.edit().putBoolean("sponsor_track", value).apply()
        }

    override var sponsorUserId: String
        get() = sponsorUserIdState.value
        set(value) {
            sponsorUserIdState.value = value
            prefs.edit().putString("sponsor_user_id", value).apply()
        }

    override var sponsorServer: String
        get() = sponsorServerState.value
        set(value) {
            sponsorServerState.value = value
            prefs.edit().putString("sponsor_server", value).apply()
        }

    override var sponsorCategoryColors: String
        get() = sponsorCategoryColorsState.value
        set(value) {
            sponsorCategoryColorsState.value = value
            prefs.edit().putString("sponsor_category_colors", value).apply()
        }
}
