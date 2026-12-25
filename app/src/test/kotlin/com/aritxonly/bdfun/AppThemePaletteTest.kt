package com.aritxonly.bdfun

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import androidx.compose.ui.graphics.Color
import com.aritxonly.bdfun.design.BdFunPalette
import org.junit.Assert.*
import org.junit.Test

/** bdFun TE 固定 AC 粉品牌色：不随旧多风格设置变化。 */
class AppThemePaletteTest {
    @Test fun fixedBrandPaletteIgnoresLegacyStyleState() {
        val legacyStyle = mutableIntStateOf(0)
        assertEquals(Color(0xFFFB7299), BdFunPalette.AcPink)
        assertEquals(Color(0xFFE45C82), BdFunPalette.AcPinkDeep)
        assertEquals(BdFunPalette.AcPink, hyperLightColors().primary)
        assertEquals(BdFunPalette.AcPink, hyperDarkColors().primary)
        assertEquals(BdFunPalette.AcPinkDeep, hyperDarkColors().primaryVariant)
        assertEquals(BdFunPalette.AcPink, BrandPink)
        assertEquals(BdFunPalette.AcPinkDeep, BrandPinkDeep)
        legacyStyle.intValue = 1
        assertEquals(Color(0xFFFB7299), hyperLightColors().primary)
        assertEquals(Color(0xFFE45C82), hyperDarkColors().primaryVariant)
    }

    @Test fun settingsChangeDoesNotInvalidateFixedBrandColors() {
        val style = mutableIntStateOf(0)
        var invalidations = 0
        val observer = SnapshotStateObserver { it() }
        observer.start()
        try {
            observer.observeReads(Unit, { invalidations++ }) {
                assertEquals(Color(0xFFFB7299), hyperLightColors().primary)
                assertEquals(Color(0xFFFB7299), hyperDarkColors().primary)
            }
            style.intValue = 1
            Snapshot.sendApplyNotifications()
            assertEquals(0, invalidations)
        } finally { observer.stop(); observer.clear() }
    }
}
