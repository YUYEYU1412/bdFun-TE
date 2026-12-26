package com.aritxonly.bdfun.core.domain

import com.aritxonly.bdfun.core.model.video.SponsorCategory
import com.aritxonly.bdfun.core.model.video.SponsorCategoryAction
import com.aritxonly.bdfun.core.model.video.SponsorSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SponsorSegmentPolicyTest {
    private fun segment(id: String, start: Long, end: Long, category: String = "sponsor") =
        SponsorSegment(start, end, category, "skip", id)

    private val defaultActions = parseSponsorCategoryActions("")

    @Test fun skipModeMapsToOffPromptOrAuto() {
        assertEquals(SponsorSkipAction.Off, sponsorSkipAction(0))
        assertEquals(SponsorSkipAction.Prompt, sponsorSkipAction(1))
        assertEquals(SponsorSkipAction.Auto, sponsorSkipAction(2))
        // 未知值沿用旧默认的「提示」，不静默关闭或自动跳转。
        assertEquals(SponsorSkipAction.Prompt, sponsorSkipAction(99))
    }

    @Test fun categoryActionsEncodeAndDecodeInFixedOrder() {
        val actions = mapOf(
            SponsorCategory.Sponsor to SponsorCategoryAction.AlwaysSkip,
            SponsorCategory.Intro to SponsorCategoryAction.Disabled,
            SponsorCategory.Jumpscare to SponsorCategoryAction.ManualSkip,
        )
        val encoded = encodeSponsorCategoryActions(actions)
        assertEquals(SponsorCategory.entries.size, encoded.length)
        val decoded = parseSponsorCategoryActions(encoded)
        assertEquals(SponsorCategoryAction.AlwaysSkip, decoded.getValue(SponsorCategory.Sponsor))
        assertEquals(SponsorCategoryAction.Disabled, decoded.getValue(SponsorCategory.Intro))
        assertEquals(SponsorCategoryAction.ManualSkip, decoded.getValue(SponsorCategory.Jumpscare))
        assertEquals(SponsorCategoryAction.FollowGlobal, decoded.getValue(SponsorCategory.Outro))
        // 空串与越界/非法字符按「跟随全局」处理。
        assertTrue(parseSponsorCategoryActions("").values.all { it == SponsorCategoryAction.FollowGlobal })
        assertTrue(parseSponsorCategoryActions("x9").values.all { it == SponsorCategoryAction.FollowGlobal })
    }

    @Test fun categoryColorsDecodeWithDefaultFallback() {
        val colors = parseSponsorCategoryColors("")
        SponsorCategory.entries.forEach { assertEquals(it.defaultColor, colors.getValue(it)) }
        val custom = mapOf(SponsorCategory.Sponsor to 0xFF123456L)
        val encoded = encodeSponsorCategoryColors(custom)
        assertEquals(12, encoded.split(',').size)
        val decoded = parseSponsorCategoryColors(encoded)
        assertEquals(0xFF123456L, decoded.getValue(SponsorCategory.Sponsor))
        assertEquals(SponsorCategory.Outro.defaultColor, decoded.getValue(SponsorCategory.Outro))
        // 非法项回退默认色。
        assertEquals(SponsorCategory.Intro.defaultColor,
            parseSponsorCategoryColors("zzzzzz,,,,,,,,,,,").getValue(SponsorCategory.Intro))
        assertEquals(0xFF123456L, sponsorCategoryColor(SponsorCategory.Sponsor, custom))
        assertEquals(0xFFFFFFFFL, sponsorCategoryColor(null, custom))
    }

    @Test fun followGlobalResolvesByMode() {
        val s = segment("one", 1000, 2000)
        assertEquals(SponsorSegmentAction.Ignore, sponsorSegmentAction(s, 0, defaultActions, 0))
        assertEquals(SponsorSegmentAction.Prompt, sponsorSegmentAction(s, 1, defaultActions, 0))
        assertEquals(SponsorSegmentAction.SkipOnce, sponsorSegmentAction(s, 2, defaultActions, 0))
    }

    @Test fun perCategoryActionsOverrideGlobalMode() {
        val actions = mapOf(
            SponsorCategory.Sponsor to SponsorCategoryAction.AlwaysSkip,
            SponsorCategory.Intro to SponsorCategoryAction.Disabled,
            SponsorCategory.Outro to SponsorCategoryAction.ShowOnly,
            SponsorCategory.Interaction to SponsorCategoryAction.ManualSkip,
        )
        val sponsor = segment("a", 0, 5000, "sponsor")
        assertEquals(SponsorSegmentAction.SkipAlways, sponsorSegmentAction(sponsor, 1, actions, 0))
        assertEquals(SponsorSegmentAction.Ignore, sponsorSegmentAction(segment("b", 0, 5000, "intro"), 2, actions, 0))
        assertEquals(SponsorSegmentAction.ShowOnly, sponsorSegmentAction(segment("c", 0, 5000, "outro"), 2, actions, 0))
        assertEquals(SponsorSegmentAction.Prompt, sponsorSegmentAction(segment("d", 0, 5000, "interaction"), 2, actions, 0))
        // 未知类别按「跟随全局」，不因为新分类出现就失效。
        assertEquals(SponsorSegmentAction.Prompt, sponsorSegmentAction(segment("e", 0, 5000, "brand_new"), 1, actions, 0))
    }

    @Test fun tooShortOrInvalidSegmentsDegradeToShowOnly() {
        val actions = mapOf(SponsorCategory.Sponsor to SponsorCategoryAction.AlwaysSkip)
        assertEquals(SponsorSegmentAction.ShowOnly, sponsorSegmentAction(segment("short", 0, 2999), 2, actions, 3000))
        assertEquals(SponsorSegmentAction.SkipAlways, sponsorSegmentAction(segment("long", 0, 3000), 2, actions, 3000))
        assertEquals(SponsorSegmentAction.ShowOnly, sponsorSegmentAction(segment("zero", 1000, 1000), 2, actions, 0))
        assertEquals(SponsorSegmentAction.ShowOnly, sponsorSegmentAction(segment("back", 2000, 1000), 2, actions, 0))
    }

    @Test fun activeSegmentUsesOriginalOrderHalfOpenRangeAndState() {
        val first = segment("first", 1000, 3000)
        val second = segment("second", 0, 4000)
        val list = listOf(first, second)
        assertNull(activeSponsorSegment(listOf(first), 999, 2, defaultActions, 0, emptySet(), emptySet()))
        assertEquals(first, activeSponsorSegment(list, 1000, 2, defaultActions, 0, emptySet(), emptySet())?.segment)
        assertEquals(first, activeSponsorSegment(list, 1500, 2, defaultActions, 0, emptySet(), emptySet())?.segment)
        // 999 不在 first 内，但在 second（0..4000）内。
        assertEquals(second, activeSponsorSegment(list, 999, 2, defaultActions, 0, emptySet(), emptySet())?.segment)
        assertNull(activeSponsorSegment(list, 4000, 2, defaultActions, 0, emptySet(), emptySet()))
        // 手动关闭后露出下一个命中的片段。
        assertEquals(second, activeSponsorSegment(list, 1500, 2, defaultActions, 0, setOf("first"), emptySet())?.segment)
        assertNull(activeSponsorSegment(list, 1500, 2, defaultActions, 0, setOf("first", "second"), emptySet()))
        // 关闭模式不命中。
        assertNull(activeSponsorSegment(list, 1500, 0, defaultActions, 0, emptySet(), emptySet()))
    }

    @Test fun skipOnceStopsMatchingButAlwaysSkipKeepsMatching() {
        val once = segment("once", 0, 5000)
        val always = segment("always", 0, 5000)
        val actions = mapOf(
            SponsorCategory.Sponsor to SponsorCategoryAction.SkipOnce,
            SponsorCategory.Intro to SponsorCategoryAction.AlwaysSkip,
        )
        assertEquals(SponsorSegmentAction.SkipOnce,
            activeSponsorSegment(listOf(once), 100, 2, actions, 0, emptySet(), emptySet())?.action)
        assertNull(activeSponsorSegment(listOf(once), 100, 2, actions, 0, emptySet(), setOf("once")))
        val intro = segment("always", 0, 5000, "intro")
        assertEquals(SponsorSegmentAction.SkipAlways,
            activeSponsorSegment(listOf(intro), 100, 2, actions, 0, emptySet(), setOf("always"))?.action)
        assertEquals(SponsorSegmentAction.ShowOnly,
            activeSponsorSegment(listOf(always), 100, 2, actions, 10_000, emptySet(), emptySet())?.action)
    }

    @Test fun visibleSegmentsDropDisabledCategoriesAndRespectMode() {
        val list = listOf(
            segment("a", 0, 1000, "sponsor"),
            segment("b", 0, 1000, "intro"),
            segment("c", 0, 1000, "outro"),
        )
        val actions = mapOf(
            SponsorCategory.Intro to SponsorCategoryAction.Disabled,
            SponsorCategory.Outro to SponsorCategoryAction.ShowOnly,
        )
        assertEquals(listOf("a", "c"), sponsorVisibleSegments(list, 2, actions).map { it.uuid })
        assertTrue(sponsorVisibleSegments(list, 0, actions).isEmpty())
    }

    @Test fun serverNormalizationAndUserIdGeneration() {
        assertEquals(DEFAULT_SPONSOR_SERVER, normalizeSponsorServer(""))
        assertEquals(DEFAULT_SPONSOR_SERVER, normalizeSponsorServer("   "))
        assertEquals("https://bsb.prts.cc", normalizeSponsorServer(" https://bsb.prts.cc/ "))
        assertEquals("https://example.com/sponsor", normalizeSponsorServer("https://example.com/sponsor/"))
        val id = randomSponsorUserId(Random(42))
        assertEquals(32, id.length)
        assertTrue(id.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals(id, randomSponsorUserId(Random(42)))
    }

    @Test fun settingsSnapshotConvertsUnitsAndNormalizes() {
        val settings = FakeSponsorSettings(
            sponsorSkipMode = 2,
            sponsorCategoryActions = encodeSponsorCategoryActions(mapOf(SponsorCategory.Sponsor to SponsorCategoryAction.AlwaysSkip)),
            sponsorMinDurationSec = 2.5f,
            sponsorShowToast = false,
            sponsorTrack = false,
            sponsorServer = " https://example.com/ ",
            sponsorCategoryColors = encodeSponsorCategoryColors(mapOf(SponsorCategory.Sponsor to 0xFF112233L)),
        )
        val config = settings.sponsorBlockConfig()
        assertEquals(2, config.mode)
        assertEquals(SponsorCategoryAction.AlwaysSkip, config.categoryActions.getValue(SponsorCategory.Sponsor))
        assertEquals(2500L, config.minDurationMs)
        assertEquals(false, config.showToast)
        assertEquals(false, config.track)
        assertEquals("https://example.com", config.server)
        assertEquals(0xFF112233L, config.categoryColors.getValue(SponsorCategory.Sponsor))
        assertEquals(0L, FakeSponsorSettings(sponsorMinDurationSec = -3f).sponsorBlockConfig().minDurationMs)
    }

    private class FakeSponsorSettings(
        override var sponsorSkipMode: Int = 0,
        override var sponsorCategoryActions: String = "",
        override var sponsorMinDurationSec: Float = 0f,
        override var sponsorShowToast: Boolean = true,
        override var sponsorTrack: Boolean = true,
        override var sponsorUserId: String = "",
        override var sponsorServer: String = DEFAULT_SPONSOR_SERVER,
        override var sponsorCategoryColors: String = "",
    ) : SponsorSettings
}
