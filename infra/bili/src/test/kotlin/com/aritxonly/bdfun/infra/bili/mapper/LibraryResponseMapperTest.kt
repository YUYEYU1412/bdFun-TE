package com.aritxonly.bdfun.infra.bili.mapper

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** 收藏/历史形状为原字段构造回归，未使用或伪造登录账号响应。 */
class LibraryResponseMapperTest {
    private fun history() = JSONObject("""{"history":{"bvid":"BV1orW46aEba","oid":117584544403664},
        "title":"title","author_name":"author","view_at":88,"progress":-1,"duration":99,
        "videos":{"view":9,"danmaku":7}}""")

    @Test fun historyKeepsStatFallbackCursorVariantsAndThirtyMappedItemThreshold() {
        val data = JSONObject().put("list", JSONArray().put(JSONObject()).put(history()))
        val page = mapHistoryPage(data)
        assertEquals(1, page.items.size)
        assertEquals(117584544403664L, page.items.single().aid)
        assertEquals(9, page.items.single().play)
        assertEquals(-1, page.items.single().progress)
        assertEquals(88L, page.viewAt)
        assertFalse(page.hasMore)
        assertEquals("cursorMax=null cursorViewAt=null cursorHasMore=null", describeHistoryCursor(data))
        for (flag in listOf<Any>(true, 1)) {
            assertTrue(mapHistoryPage(JSONObject(data.toString()).put("cursor", JSONObject().put("has_more", flag))).hasMore)
        }
        assertTrue(mapHistoryPage(JSONObject(data.toString()).put("has_more", true)).hasMore)
        val many = JSONArray().apply { repeat(30) { put(history()) } }
        assertTrue(mapHistoryPage(JSONObject().put("list", many)).hasMore)
        assertNull(mapLibraryVideoStats(JSONObject()))
        assertEquals(Triple(9L, 7L, true), mapLibraryVideoStats(JSONObject("""{"data":{"stat":{"view":9,"danmaku":7},"is_charging":true}}""")))
        assertEquals(Triple(9L, 7L, false), mapLibraryVideoStats(JSONObject("""{"data":{"stat":{"view":9,"danmaku":7}}}""")))
    }

    @Test fun historyUsesTopLevelKidSeparatelyFromOid() {
        val entry = mapHistoryPage(JSONObject("""{"list":[{"kid":123,"history":{"bvid":"BV1","oid":456,"business":"pgc","epid":789}}]}""")).items.single()
        assertEquals(123L, entry.historyKid)
        assertEquals(456L, entry.aid)
        assertEquals(789L, entry.epId)
    }

    @Test fun historyKeepsWatchedCidFromTheNestedArchiveRecord() {
        // 取自历史游标接口的 archive 响应示例，只保留续播相关字段。
        val data = JSONObject("""{"list":[{"history":{"oid":883617049,"bvid":"BV1sK4y147ob",
            "page":1,"cid":205017957,"business":"archive"},"progress":13,"duration":91}]}""")
        val entry = mapHistoryPage(data).items.single()
        assertEquals(205017957L, entry.cid)
        assertEquals(13, entry.progress)
        assertEquals(0L, mapHistoryPage(JSONObject().put("list", JSONArray().put(history()))).items.single().cid)
    }

    @Test fun historyKeepsNonVideoBusinessesAndArticleCoverFallback() {
        val data = JSONObject("""{"list":[
            {"title":"专栏标题","cover":"","covers":["https://i0.hdslb.com/bfs/article/a.jpg"],
             "author_name":"作者","view_at":20,"progress":0,"duration":0,"kid":6470274,"badge":"专栏",
             "history":{"oid":6470274,"epid":0,"bvid":"","cid":0,"business":"article"}},
            {"title":"直播标题","cover":"https://i0.hdslb.com/bfs/live/b.jpg",
             "uri":"https://live.bilibili.com/14047","author_name":"主播","author_mid":19193,
             "view_at":19,"kid":14047,"live_status":1,"tag_name":"户外",
             "history":{"oid":14047,"epid":0,"bvid":"","cid":0,"business":"live"}},
            {"title":"番剧标题","show_title":"第8话 庆忌(下)","cover":"https://i0.hdslb.com/bfs/archive/c.jpg",
             "uri":"https://www.bilibili.com/bangumi/play/ss26193","author_name":"","view_at":18,
             "progress":533,"duration":1402,"kid":26193,"badge":"国创","total":12,
             "history":{"oid":370908663,"epid":326789,"bvid":"","cid":199204975,"business":"pgc"}},
            {"title":"失效条目","history":{"oid":1,"bvid":"","business":"archive"}}
        ]}""")
        val items = mapHistoryPage(data).items
        assertEquals(listOf("article", "live", "pgc"), items.map { it.business })
        val article = items[0]
        assertEquals("https://i0.hdslb.com/bfs/article/a.jpg@420w_236h_1c.webp", article.cover)
        assertEquals(6470274L, article.aid)
        assertEquals("6470274_0_0", article.id)
        assertEquals("专栏", article.badge)
        val live = items[1]
        assertEquals(14047L, live.aid)
        assertEquals(1, live.liveStatus)
        assertEquals("https://live.bilibili.com/14047", live.uri)
        assertEquals(19193L, live.authorMid)
        val pgc = items[2]
        assertEquals(326789L, pgc.epId)
        assertEquals(26193L, pgc.historyKid)
        assertEquals("第8话 庆忌(下)", pgc.showTitle)
        assertEquals("国创", pgc.badge)
        assertEquals("370908663_199204975_326789", pgc.id)
    }

    @Test fun videoFoldersOnlySelectValidCheckedFolders() {
        val data = JSONObject("""{"list":[{"id":7,"fav_state":1},{"id":8,"fav_state":0},
            {"id":9},{"id":0,"fav_state":1},{"id":10,"fav_state":"1"}]}""")
        val result = mapVideoFolders(data)
        assertEquals(setOf(7L, 10L), result.selected)
        assertEquals(5, result.folders.size)
        val folder = mapFavoriteFolders(JSONObject("""{"list":[{"id":9,"title":"收藏夹","media_count":3}]}""")).single()
        assertEquals(9L, folder.id)
        assertEquals("收藏夹", folder.title)
        assertEquals(3, folder.count)
    }

    @Test fun watchLaterAndFavoriteVideosRetainDistinctFieldsAndRawPageSizeFallback() {
        val later = mapWatchLater(JSONObject("""{"list":[{}, {"bvid":"BV1orW46aEba","aid":4,
            "owner":{"name":"owner"},"add_at":8,"progress":5,"stat":{"view":7}}]}""")).single()
        assertEquals("owner", later.author)
        assertEquals(8L, later.viewedAt)
        assertEquals(7, later.play)
        val valid = JSONObject("""{"bvid":"BV1orW46aEba","id":117584544403664,"upper":{"mid":9,"name":"UP"},
            "cnt_info":{"play":11,"danmaku":12},"pubtime":99,
            "ugc":{"first_cid":3,"dimension":{"width":1080,"height":1920,"rotate":0}}}""")
        val mapped = mapFavoriteVideos(JSONObject().put("medias", JSONArray().put(valid)))
        assertEquals(117584544403664L, mapped.first.single().aid)
        assertEquals(11L, mapped.first.single().play)
        assertEquals(99L, mapped.first.single().pubdate)
        assertEquals(1080, mapped.first.single().videoWidth)
        assertEquals(1920, mapped.first.single().videoHeight)
        assertFalse(mapped.second)
        val raw = JSONObject().put("medias", JSONArray().apply { repeat(20) { put(JSONObject()) } })
        assertTrue(mapFavoriteVideos(raw).first.isEmpty())
        assertTrue(mapFavoriteVideos(raw).second)
        assertFalse(mapFavoriteVideos(raw.put("has_more", false)).second)
    }

    @Test fun relationMappingKeepsRawPaginationAndEventTimeLoginReads() {
        val raw = JSONArray().put(JSONObject().put("mid", 0))
        repeat(19) { raw.put(JSONObject().put("mid", 9)) }
        val data = JSONObject().put("list", raw).put("total", 0)
        assertEquals(listOf(9L), mapRelationTargetIds(data))
        var reads = 0
        val result = mapRelationPage(data, JSONObject("""{"9":{"attribute":6}}"""), { ++reads == 1 }, 1)
        assertEquals(19, result.items.size)
        assertEquals(19, reads)
        assertEquals(6, result.items.first().attribute)
        assertEquals(0, result.items.last().attribute)
        assertEquals(2, result.nextPage)
        assertNull(mapRelationPage(data, null, { true }, 1).items.first().attribute)
        // 批量关系接口只为有关系的 mid 返回条目：成功响应里缺失的 id 就是未关注，不再是未知。
        val single = JSONObject().put("list", JSONArray().put(JSONObject().put("mid", 7)))
        assertEquals(0, mapRelationPage(single, JSONObject(), { true }, 1).items.single().attribute)
        assertEquals(20, mapFollowings(data).size)
        assertEquals(0, mapRelationAttribute(JSONObject()))
        assertEquals(4L to 5L, mapRelationStat(JSONObject("""{"following":4,"follower":5}""")))
    }
}
