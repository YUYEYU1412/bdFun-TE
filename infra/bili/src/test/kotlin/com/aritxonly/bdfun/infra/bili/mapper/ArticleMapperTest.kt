package com.aritxonly.bdfun.infra.bili.mapper

import com.aritxonly.bdfun.core.model.article.ArticleBlock
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ArticleMapperTest {
    private val clean: (String) -> String = { it.replace(Regex("<[^>]+>"), "") }

    @Test fun articleViewMapsAuthorStatsCoverAndStructuredParagraphs() {
        val data = JSONObject("""
            {
              "id": 17000000,
              "title": "软考中级怎么选",
              "publish_time": 1654661701,
              "origin_image_urls": ["https://i0.hdslb.com/bfs/article/banner/a.png"],
              "dyn_id_str": "669255981799047237",
              "author": {"mid": 1962587176, "name": "软考学堂", "face": "https://i1.hdslb.com/bfs/face/f.jpg", "vip": {"type": 1}},
              "stats": {"view": 277, "like": 1, "reply": 4, "favorite": 2, "coin": 3, "share": 5},
              "opus": {"opus_id": "669255981799047237", "content": {"paragraphs": [
                {"para_type": 1, "format": {"indent": {}}, "text": {"nodes": [
                  {"node_type": 1, "word": {"words": "普通", "font_size": 17, "style": {}}},
                  {"node_type": 1, "word": {"words": "加粗", "style": {"bold": true}, "color": "var(--x, #E23D3D)"}},
                  {"node_type": 1, "rich": {"text": "链接", "jump_url": "https://example.com"}}
                ]}},
                {"para_type": 9, "format": {"heading_type": 2}, "text": {"nodes": [
                  {"node_type": 1, "word": {"words": "小标题"}}
                ]}},
                {"para_type": 2, "pic": {"pics": [
                  {"url": "//i0.hdslb.com/bfs/article/p1.jpg", "width": 800, "height": 400},
                  {"url": "https://i0.hdslb.com/bfs/article/p2.jpg", "width": 300, "height": 600}
                ]}},
                {"para_type": 4, "blockquote": {"children": [
                  {"para_type": 1, "text": {"nodes": [{"word": {"words": "引用内容"}}]}}
                ]}},
                {"para_type": 5, "list": {"items": [
                  {"nodes": [{"word": {"words": "第一项"}}]},
                  {"nodes": [{"word": {"words": "第二项"}}]}
                ]}},
                {"para_type": 7, "code": {"content": "println(1)"}},
                {"para_type": 3},
                {"para_type": 6, "link_card": {"card": {"type": "LINK_CARD_TYPE_UGC",
                  "ugc": {"title": "视频卡片", "desc_second": "播放 1万", "cover": "https://i0.hdslb.com/c.jpg", "jump_url": "https://www.bilibili.com/video/BV1"}}}}
              ]}}
            }
        """.trimIndent())
        val detail = mapArticleDetail(data)!!
        assertEquals(17000000L, detail.id)
        assertEquals("软考中级怎么选", detail.title)
        assertEquals("软考学堂", detail.author.name)
        assertTrue(detail.author.vip)
        assertEquals(1654661701L, detail.publishTime)
        assertEquals("https://i0.hdslb.com/bfs/article/banner/a.png@1080w_607h_1c.webp", detail.cover)
        assertEquals("669255981799047237", detail.opusId)
        assertEquals(12, detail.commentType)
        assertEquals("17000000", detail.commentOid)
        assertFalse(detail.liked)
        assertEquals(277L, detail.stats.view)
        assertEquals(5L, detail.stats.share)
        assertEquals(10, detail.blocks.size)

        val text = detail.blocks[0] as ArticleBlock.Text
        assertEquals("普通加粗链接", text.spans.joinToString("") { it.text })
        assertTrue(text.spans[1].bold)
        assertEquals(0xFFE23D3DL, text.spans[1].color)
        assertEquals("https://example.com", text.spans[2].link)

        val heading = detail.blocks[1] as ArticleBlock.Heading
        assertEquals(2, heading.level)
        assertEquals("小标题", heading.spans.single().text)

        val firstImage = detail.blocks[2] as ArticleBlock.Image
        assertEquals("https://i0.hdslb.com/bfs/article/p1.jpg", firstImage.url)
        assertEquals(2f, firstImage.aspectRatio!!, 0.001f)
        val secondImage = detail.blocks[3] as ArticleBlock.Image
        assertEquals("https://i0.hdslb.com/bfs/article/p2.jpg", secondImage.url)

        val quote = detail.blocks[4] as ArticleBlock.Quote
        assertEquals("引用内容", quote.spans.single().text)
        val items = detail.blocks.filterIsInstance<ArticleBlock.ListItem>()
        assertEquals(listOf("第一项", "第二项"), items.map { it.spans.single().text })
        assertEquals("println(1)", (detail.blocks[7] as ArticleBlock.Code).content)
        assertEquals(ArticleBlock.Divider, detail.blocks[8])
        val card = detail.blocks[9] as ArticleBlock.LinkCard
        assertEquals("视频卡片", card.title)
        assertEquals("播放 1万", card.desc)
        assertEquals("https://www.bilibili.com/video/BV1", card.url)
    }

    @Test fun articleViewFallsBackToHtmlContentWhenOpusParagraphsMissing() {
        val data = JSONObject("""{"id": 42, "title": "旧文章", "content":
            "<p>第一段</p><p>第二段<img src=\"//i0.hdslb.com/a.jpg\"></p><p>第三段</p>"}""")
        val blocks = mapArticleDetail(data)!!.blocks
        assertEquals(
            listOf("第一段", "第二段", "第三段"),
            blocks.filterIsInstance<ArticleBlock.Text>().map { it.spans.single().text },
        )
        assertEquals("https://i0.hdslb.com/a.jpg", blocks.filterIsInstance<ArticleBlock.Image>().single().url)
    }

    @Test fun searchArticlesKeepCoverAndStripHighlightTags() {
        val data = JSONObject("""{"result":[
            {"id": 42896401, "title": "动态/<em class=\"keyword\">游戏</em>推荐", "author": "作者",
             "mid": 157428942, "image_urls": ["//i1.hdslb.com/bfs/new_dyn/a.jpg"],
             "view": 10221, "reply": 10, "like": 75, "pub_time": 1756717076, "desc": "简介", "category_name": "游戏"},
            {"id": 0, "title": "无效"}
        ]}""")
        val item = mapSearchArticles(data, clean).single()
        assertEquals(42896401L, item.id)
        assertEquals("动态/游戏推荐", item.title)
        assertEquals("https://i1.hdslb.com/bfs/new_dyn/a.jpg@420w_236h_1c.webp", item.cover)
        assertEquals(157428942L, item.mid)
        assertEquals(10221L, item.view)
        assertEquals(1756717076L, item.pubTime)
    }

    @Test fun opusDetailModulesMapIntoArticleDetail() {
        val data = JSONObject("""{"item": {"id_str": "9001", "modules": [
            {"module_type": "MODULE_TYPE_TITLE", "module_title": {"text": "图文标题"}},
            {"module_type": "MODULE_TYPE_AUTHOR", "module_author": {"mid": 7, "name": "UP", "face": "https://i1.hdslb.com/f.jpg", "pub_ts": 100}},
            {"module_type": "MODULE_TYPE_CONTENT", "module_content": {"paragraphs": [
                {"para_type": 1, "text": {"nodes": [{"word": {"words": "正文"}}]}},
                {"para_type": 2, "pic": {"pics": [{"url": "https://i0.hdslb.com/p.jpg", "width": 10, "height": 10}]}}
            ]}},
            {"module_type": "MODULE_TYPE_STAT", "module_stat": {"like": {"count": 5}, "comment": {"count": 3}}}
        ]}}""")
        val detail = mapOpusArticle(data)!!
        assertEquals(9001L, detail.id)
        assertEquals("图文标题", detail.title)
        assertEquals("UP", detail.author.name)
        assertEquals(100L, detail.publishTime)
        assertEquals(5L, detail.stats.like)
        assertEquals(3L, detail.stats.reply)
        assertEquals("https://i0.hdslb.com/p.jpg", detail.cover)
        assertEquals(2, detail.blocks.size)
        assertEquals(11, detail.commentType)
        assertEquals("9001", detail.commentOid)
    }

    @Test fun viewInfoMapsInteractionStateAndCounts() {
        val info = mapArticleInteractionInfo(JSONObject("""{
            "like": 1, "favorite": true, "coin": 2,
            "stats": {"view": 277, "like": 12, "reply": 4, "favorite": 3, "share": 5}
        }"""))
        assertTrue(info.liked)
        assertEquals(12L, info.likeCount)
        assertTrue(info.favorited)
        assertEquals(3L, info.favoriteCount)
        assertEquals(5L, info.shareCount)
        assertEquals(4L, info.replyCount)
        val empty = mapArticleInteractionInfo(JSONObject())
        assertFalse(empty.liked)
        assertFalse(empty.favorited)
        assertEquals(0L, empty.likeCount)
    }
}
