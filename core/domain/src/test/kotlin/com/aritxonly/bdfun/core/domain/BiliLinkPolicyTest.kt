package com.aritxonly.bdfun.core.domain

import org.junit.Assert.*
import org.junit.Test

class BiliLinkPolicyTest {
    @Test fun parsesBangumiEpisodeAndSeasonLinks() {
        assertEquals(VideoLinkResolution.Pgc(0L, 323085L),
            parseBiliLink("https://www.bilibili.com/bangumi/play/ep323085?share_source=copy"))
        assertEquals(VideoLinkResolution.Pgc(33378L, 0L),
            parseBiliLink("m.bilibili.com/bangumi/play/ss33378"))
        assertEquals(VideoLinkResolution.Pgc(33378L, 323085L),
            parseBiliLink("bilibili://bangumi/play/ep323085?season_id=33378"))
    }

    @Test fun parsesLiveArticleOpusAndSpaceLinks() {
        assertEquals(VideoLinkResolution.Live(14047L), parseBiliLink("https://live.bilibili.com/14047?hotRank=0"))
        assertEquals(VideoLinkResolution.Live(21452505L), parseBiliLink("https://live.bilibili.com/h5/21452505"))
        assertEquals(VideoLinkResolution.Article(6470274L), parseBiliLink("https://www.bilibili.com/read/cv6470274/"))
        assertEquals(VideoLinkResolution.Opus("669255981799047237"),
            parseBiliLink("https://www.bilibili.com/opus/669255981799047237"))
        assertEquals(VideoLinkResolution.Opus("669255981799047237"),
            parseBiliLink("https://t.bilibili.com/669255981799047237?tab=2"))
        assertEquals(VideoLinkResolution.Space(546195L), parseBiliLink("https://space.bilibili.com/546195/dynamic"))
        assertEquals(VideoLinkResolution.Live(123L), parseBiliLink("bilibili://live/123"))
        assertEquals(VideoLinkResolution.Article(456L), parseBiliLink("bilibili://article/456"))
        assertEquals(VideoLinkResolution.Opus("789"), parseBiliLink("bilibili://opus/789"))
        assertEquals(VideoLinkResolution.Space(42L), parseBiliLink("bilibili://space/42"))
    }

    @Test fun recognizesBiliLinksWithoutTreatingOrdinaryTextAsLinks() {
        assertTrue(recognizesBiliLink("https://www.bilibili.com/video/BV1orW46aEba"))
        assertTrue(recognizesBiliLink("https://b23.tv/Ab12"))
        assertTrue(recognizesBiliLink("https://www.bilibili.com/read/cv6470274"))
        assertTrue(recognizesBiliLink("bilibili://video/av123"))
        assertTrue(recognizesBiliLink("bilibili://video/123"))
        assertTrue(recognizesBiliLink("分享 https://www.bilibili.com/opus/669255981799047237 给你"))
        assertFalse(recognizesBiliLink("hello"))
        assertFalse(recognizesBiliLink("av123"))
        assertFalse(recognizesBiliLink("https://example.com/read/cv1"))
    }
}
