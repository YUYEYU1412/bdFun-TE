package com.aritxonly.bdfun

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.aritxonly.bdfun.core.domain.isTabletDevice
import com.aritxonly.bdfun.playback.FreeformWindowState
import androidx.compose.runtime.State
import kotlinx.coroutines.launch

/**
 * 所有应用内 Activity 的公共外壳。
 *
 * 紧凑窗口默认锁竖屏。折叠内屏半展开或完全展开时交由系统管理朝向；
 * 系统没有提供折叠姿态时，沿用最小宽度的平板判定。
 *
 * 视频页在全屏时由播放器自己写横屏朝向，全屏退出后再回到这里定义的 idle 朝向，
 * 所以基类只负责“非全屏”的默认值。
 */
abstract class BdFunActivity : ComponentActivity() {
    protected open val managesOrientationOnConfigurationChange: Boolean = false
    private var foldPosture: FoldingFeature.State? = null
    private val freeformWindow = FreeformWindowState()
    internal val inFreeformState: State<Boolean> get() = freeformWindow.inFreeform

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        freeformWindow.update(resources.configuration)
        applyIdleOrientation()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                WindowInfoTracker.getOrCreate(this@BdFunActivity)
                    .windowLayoutInfo(this@BdFunActivity).collect { layout ->
                        val posture = layout.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()?.state
                        if (posture != foldPosture) {
                            foldPosture = posture
                            onFoldPostureChanged()
                        }
                    }
            }
        }
    }

    /** 自由小窗下给出不透明的操作杆底色，让系统三按钮可见（小米文档 §8）。 */
    internal fun applyFreeformBarColors(freeform: Boolean) {
        runCatching {
            val color = if (freeform) {
                com.aritxonly.bdfun.ui.FreeformWindowColors.systemBarColor(this)
            } else android.graphics.Color.TRANSPARENT
            window.statusBarColor = color
            window.navigationBarColor = color
        }
    }

    private fun updateFreeform(newConfig: Configuration) {
        val before = freeformWindow.inFreeform.value
        freeformWindow.update(newConfig)
        if (before != freeformWindow.inFreeform.value) {
            applyFreeformBarColors(freeformWindow.inFreeform.value)
        }
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        updateFreeform(newConfig)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateFreeform(newConfig)
        if (!managesOrientationOnConfigurationChange) applyIdleOrientation(newConfig)
    }

    protected open fun onFoldPostureChanged() {
        if (!managesOrientationOnConfigurationChange) applyIdleOrientation()
    }

    protected fun applyIdleOrientation(config: Configuration = resources.configuration) {
        val smallestWidthDp = config.smallestScreenWidthDp
        if (smallestWidthDp <= 0) return
        val allowRotation = foldPosture != null || isTabletDevice(smallestWidthDp)
        val orientation = if (allowRotation) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (requestedOrientation != orientation) {
            requestedOrientation = orientation
        }
    }
}
