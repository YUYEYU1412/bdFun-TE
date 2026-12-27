package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.core.model.video.PgcDetailInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoPgcEpisodesTextTest {
    private fun pgc(
        title: String = "", desc: String = "", finished: Boolean = false, type: Int = 1,
    ) = PgcDetailInfo(
        seasonId = 1L, seasonType = type, newEpTitle = title, newEpDesc = desc, isFinished = finished,
    )

    @Test fun ongoingShowsTitleAndSchedule() {
        assertEquals(
            "连载中，更新至第1285话，每周六19:30更新",
            pgcEpisodesStatus(pgc(title = "1285", desc = "每周六19:30更新"), 1285),
        )
    }

    @Test fun duplicateOngoingWordInDescIsRemoved() {
        // 接口 desc 就是「连载中」时不能拼成「连载中，更新至第660话，连载中」。
        assertEquals("连载中，更新至第660话", pgcEpisodesStatus(pgc(title = "660", desc = "连载中"), 660))
        assertEquals(
            "连载中，更新至第660话，每周三更新",
            pgcEpisodesStatus(pgc(title = "660", desc = "连载中，每周三更新"), 660),
        )
    }

    @Test fun finishedAndFallback() {
        assertEquals("已完结，全 24 话", pgcEpisodesStatus(pgc(title = "24", finished = true), 24))
        assertEquals("已完结", pgcEpisodesStatus(pgc(finished = true), 24))
        assertEquals("2026年12月31日开播", pgcEpisodesStatus(pgc(desc = "2026年12月31日开播"), 0))
        assertEquals("共 12 话", pgcEpisodesStatus(pgc(), 12))
    }

    @Test fun followVerbFollowsSeasonType() {
        assertEquals("追番", pgc(type = 1).followVerb)
        assertEquals("追番", pgc(type = 4).followVerb)
        assertEquals("追剧", pgc(type = 2).followVerb)
        assertEquals("追剧", pgc(type = 7).followVerb)
    }
}
