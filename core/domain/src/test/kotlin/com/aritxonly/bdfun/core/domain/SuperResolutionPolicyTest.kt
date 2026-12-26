package com.aritxonly.bdfun.core.domain

import com.aritxonly.bdfun.core.model.video.SuperResolutionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuperResolutionPolicyTest {
    @Test fun offModeAndInvalidSizesProduceNoPlan() {
        assertNull(superResolutionPlan(SuperResolutionMode.Off, 1920, 1080))
        assertNull(superResolutionPlan(SuperResolutionMode.Quality, 0, 1080))
        assertNull(superResolutionPlan(SuperResolutionMode.Efficiency, 1920, -1))
    }

    @Test fun qualityDoubles720pAndCaps1080pAt1440p() {
        val hd = superResolutionPlan(SuperResolutionMode.Quality, 1280, 720)!!
        assertEquals(2560, hd.outputWidth)
        assertEquals(1440, hd.outputHeight)
        assertEquals(2f, hd.scale)
        assertTrue(hd.upscales)

        // 1080p 已经超过 1440p 的 2 倍预算：按上限放大到 1440p（1.33x）。
        val fhd = superResolutionPlan(SuperResolutionMode.Quality, 1920, 1080)!!
        assertEquals(2560, fhd.outputWidth)
        assertEquals(1440, fhd.outputHeight)
        assertEquals(1.333f, fhd.scale, 0.01f)
        assertTrue(fhd.upscales)
    }

    @Test fun qualityStopsUpscalingAt1440pAndAbove() {
        val qhd = superResolutionPlan(SuperResolutionMode.Quality, 2560, 1440)!!
        assertEquals(2560, qhd.outputWidth)
        assertEquals(1440, qhd.outputHeight)
        assertEquals(1f, qhd.scale)
        assertFalse(qhd.upscales)

        val uhd = superResolutionPlan(SuperResolutionMode.Quality, 3840, 2160)!!
        assertEquals(3840, uhd.outputWidth)
        assertEquals(2160, uhd.outputHeight)
        assertEquals(1f, uhd.scale)
        assertFalse(uhd.upscales)
    }

    @Test fun efficiencyCapsOutputAt1080pAndOnlySharpensFor1080pInput() {
        val hd = superResolutionPlan(SuperResolutionMode.Efficiency, 1280, 720)!!
        assertEquals(1920, hd.outputWidth)
        assertEquals(1080, hd.outputHeight)
        assertEquals(1.5f, hd.scale)
        assertTrue(hd.upscales)

        val fhd = superResolutionPlan(SuperResolutionMode.Efficiency, 1920, 1080)!!
        assertEquals(1920, fhd.outputWidth)
        assertEquals(1080, fhd.outputHeight)
        assertEquals(1f, fhd.scale)
        assertFalse(fhd.upscales)
    }

    @Test fun sharpnessStopsMatchMode() {
        val quality = superResolutionPlan(SuperResolutionMode.Quality, 1280, 720)!!
        val efficiency = superResolutionPlan(SuperResolutionMode.Efficiency, 1280, 720)!!
        assertEquals(0.2f, quality.sharpnessStops)
        assertEquals(0.5f, efficiency.sharpnessStops)
        assertTrue("画质档锐化更强（stops 更小）", quality.sharpnessStops < efficiency.sharpnessStops)
    }

    @Test fun modeLevelsRoundTrip() {
        assertEquals(SuperResolutionMode.Off, SuperResolutionMode.fromLevel(0))
        assertEquals(SuperResolutionMode.Efficiency, SuperResolutionMode.fromLevel(1))
        assertEquals(SuperResolutionMode.Quality, SuperResolutionMode.fromLevel(2))
        assertEquals(SuperResolutionMode.Off, SuperResolutionMode.fromLevel(99))
    }
}
