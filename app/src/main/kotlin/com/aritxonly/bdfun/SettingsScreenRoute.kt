package com.aritxonly.bdfun

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.aritxonly.bdfun.ui.SettingsDependencies
import com.aritxonly.bdfun.ui.SettingsDestination
import com.aritxonly.bdfun.ui.SettingsNavigation
import com.aritxonly.bdfun.ui.SettingsScreen
import com.aritxonly.bdfun.ui.showToast

@Composable
internal fun SettingsScreenRoute(activity: ComponentActivity) {
    val dependencies = remember { SettingsDependencies(AppGraph::settingsCdnStateHolder, AppGraph.mineLayout, AppGraph.recommendationOptimizer, AppGraph::sponsorBlockSettingsStateHolder) }
    SettingsScreen(AppGraph.settings,
        SettingsNavigation({ activity.finish() }, { AppGraph.logout(); activity.finish() },
            { destination -> openSettingsDestination(activity, destination) },
            { activity.showToast(it) }),
        dependencies, AppGraph.api.isLoggedIn, AppGraph.settings.indexed,
        extensions = recommendationSettingsExtensions(dependencies.recommendation) { activity.showToast(it) },
    )
}

private fun openSettingsDestination(context: ComponentActivity, destination: SettingsDestination) {
    when (destination) {
        SettingsDestination.Logs -> openLogs(context)
        // 内嵌设置二级页，由 SettingsBrowserPane 拦截，不会走到这里。
        SettingsDestination.ScrollTopPages, SettingsDestination.HomeChannels,
        SettingsDestination.DynamicTabs, SettingsDestination.MineLayout, SettingsDestination.SponsorBlock -> Unit
    }
}

/** 推荐保持独立存储，启动层仅向索引渲染器提供三项展示扩展。 */
@Composable
private fun recommendationSettingsExtensions(
    optimizer: com.aritxonly.bdfun.core.application.RecommendationOptimizer,
    notify: (String) -> Unit,
): Map<String, @Composable (com.aritxonly.bdfun.core.model.settings.Setting) -> Unit> {
    val state = optimizer.state.collectAsState()
    val hasError by remember(state) { derivedStateOf { state.value.error != null } }
    return remember(optimizer, hasError, notify) {
        // 空的错误项不能占用末行位置，否则上一行会多出分隔线。
        val rows = listOfNotNull("recommendation_toggle", "recommendation_clear", "recommendation_error".takeIf { hasError })
        rows.associateWith {
            { entry -> com.aritxonly.bdfun.ui.SettingsRecommendationRow(entry, optimizer, notify) }
        }
    }
}
