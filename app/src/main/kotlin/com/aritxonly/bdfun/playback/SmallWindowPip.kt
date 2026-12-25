package com.aritxonly.bdfun.playback

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import com.aritxonly.bdfun.AppGraph
import com.aritxonly.bdfun.R
import com.aritxonly.bdfun.VideoActivity
import com.aritxonly.bdfun.infra.playback.MediaPlaybackSession
import com.aritxonly.bdfun.ui.MediaActionReceiver
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * 画中画参数：16:9 与 PiliPlus 同款三枚控制按钮（退 10s / 播放暂停 / 进 10s）。
 * 中间按钮随播放状态实时更新（与 PiliPlus AndroidHelper.updatePipActions 一致）：
 * 播放中显示暂停，暂停时显示播放。
 */
internal fun Activity.pipParams(
    aspect: Rational = Rational(16, 9),
    playing: Boolean = AppGraph.backgroundPlayback.playing,
): PictureInPictureParams {
    val builder = PictureInPictureParams.Builder().setAspectRatio(aspect)
    if (Build.VERSION.SDK_INT >= 26) {
        val centerIcon = if (playing) R.drawable.te_pip_pause else R.drawable.te_pip_play
        val centerLabel = if (playing) "暂停" else "播放"
        builder.setActions(
            listOf(
                pipAction(R.drawable.te_pip_rewind_10s, "后退 10 秒", MediaPlaybackSession.ACTION_REWIND, 1),
                pipAction(centerIcon, centerLabel, MediaPlaybackSession.ACTION_TOGGLE, 2),
                pipAction(R.drawable.te_pip_forward_10s, "前进 10 秒", MediaPlaybackSession.ACTION_FORWARD, 3),
            ),
        )
    }
    return builder.build()
}

private fun Activity.pipAction(
    iconRes: Int, title: String, action: String, requestCode: Int,
): RemoteAction {
    val intent = Intent(this, MediaActionReceiver::class.java).setAction(action)
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or
        if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_IMMUTABLE else 0
    return RemoteAction(
        Icon.createWithResource(this, iconRes), title, title,
        PendingIntent.getBroadcast(this, requestCode, intent, flags),
    )
}

/** 画中画播放状态变化时刷新中间按钮图标（与 PiliPlus updatePipActions 一致）。 */
internal fun VideoActivity.observePipPlaybackState() {
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow { com.aritxonly.bdfun.AppGraph.backgroundPlayback.playing }
                .distinctUntilChanged()
                .collect { playing ->
                    if (isInPictureInPictureMode) {
                        runCatching { setPictureInPictureParams(pipParams(playing = playing)) }
                    }
                }
        }
    }
}
