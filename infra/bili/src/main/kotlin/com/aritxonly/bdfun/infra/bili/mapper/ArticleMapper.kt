package com.aritxonly.bdfun.infra.bili.mapper

import com.aritxonly.bdfun.core.model.article.*
import com.aritxonly.bdfun.infra.bili.biliAvatar as avatar
import com.aritxonly.bdfun.infra.bili.biliImage as image
import com.aritxonly.bdfun.infra.bili.cleanBiliHtml
import org.json.JSONArray
import org.json.JSONObject

internal fun mapArticleDetail(data: JSONObject): ArticleDetail? {
    val opus = data.optJSONObject("opus")
    val id = data.l("id").takeIf { it > 0L } ?: data.s("id").toLongOrNull()?.takeIf { it > 0L } ?: 0L
    val title = data.s("title").ifBlank { opus?.s("title").orEmpty() }
    if (id <= 0L && title.isBlank()) return null
    val authorObj = data.optJSONObject("author")
    val author = ArticleAuthor(
        mid = authorObj?.l("mid") ?: 0L,
        name = authorObj?.s("name").orEmpty(),
        face = avatar(authorObj?.s("face").orEmpty(), 120),
        vip = (authorObj?.optJSONObject("vip")?.optInt("type", 0) ?: 0) > 0,
    )
    val covers = data.optJSONArray("origin_image_urls").stringList()
    val cover = covers.firstOrNull { it.isNotBlank() }
        ?: data.s("banner_url").ifBlank { data.optJSONArray("image_urls")?.stringList()?.firstOrNull().orEmpty() }
    val statsObj = data.optJSONObject("stats")
    val stats = ArticleStats(
        view = statsObj?.l("view") ?: 0L, like = statsObj?.l("like") ?: 0L,
        reply = statsObj?.l("reply") ?: 0L, favorite = statsObj?.l("favorite") ?: 0L,
        coin = statsObj?.l("coin") ?: 0L, share = statsObj?.l("share") ?: 0L,
    )
    val blocks = mapArticleParagraphs(opus?.optJSONObject("content")?.optJSONArray("paragraphs"))
        .ifEmpty { mapArticleHtml(data.s("content")) }
    return ArticleDetail(
        id = id, title = title, author = author, publishTime = data.l("publish_time"),
        cover = image(cover, 1080), blocks = blocks, stats = stats,
        opusId = data.s("dyn_id_str").ifBlank { opus?.s("opus_id").orEmpty() },
        summary = data.s("summary"), commentType = 12, commentOid = id.toString(),
        liked = data.optBoolean("is_like", false),
    )
}

internal fun mapArticleInteractionInfo(data: JSONObject): ArticleInteractionInfo {
    val stats = data.optJSONObject("stats")
    return ArticleInteractionInfo(
        liked = data.optInt("like", 0) == 1,
        likeCount = stats?.l("like") ?: 0L,
        favorited = data.optBoolean("favorite", false),
        favoriteCount = stats?.l("favorite") ?: 0L,
        shareCount = stats?.l("share") ?: 0L,
        replyCount = stats?.l("reply") ?: 0L,
    )
}

/** opus 详情接口：`data.item` 里按 modules 给出标题、作者、正文与互动数。 */
internal fun mapOpusArticle(data: JSONObject): ArticleDetail? {
    val item = data.optJSONObject("item") ?: data.takeIf { it.has("modules") } ?: return null
    val modules = item.optJSONArray("modules").objects()
    fun module(type: String) = modules.firstOrNull { it.s("module_type") == type }
    val title = module("MODULE_TYPE_TITLE")?.optJSONObject("module_title")?.s("text").orEmpty()
    val authorObj = module("MODULE_TYPE_AUTHOR")?.optJSONObject("module_author")
    val paragraphs = module("MODULE_TYPE_CONTENT")?.optJSONObject("module_content")?.optJSONArray("paragraphs")
    val blocks = mapArticleParagraphs(paragraphs)
    val stat = module("MODULE_TYPE_STAT")?.optJSONObject("module_stat")
    fun statCount(key: String): Long = stat?.optJSONObject(key)?.l("count") ?: 0L
    val author = ArticleAuthor(
        mid = authorObj?.l("mid") ?: 0L, name = authorObj?.s("name").orEmpty(),
        face = avatar(authorObj?.s("face").orEmpty(), 120),
        vip = (authorObj?.optJSONObject("vip")?.optInt("type", 0) ?: 0) > 0,
    )
    val cover = blocks.filterIsInstance<ArticleBlock.Image>().firstOrNull()?.url.orEmpty()
    val opusId = item.s("id_str").ifBlank { data.s("id") }
    if (title.isBlank() && blocks.isEmpty()) return null
    return ArticleDetail(
        id = opusId.toLongOrNull() ?: 0L, title = title, author = author,
        publishTime = authorObj?.l("pub_ts") ?: 0L, cover = cover, blocks = blocks,
        stats = ArticleStats(
            like = statCount("like"), reply = statCount("comment"),
            share = statCount("forward"), favorite = statCount("favorite"),
        ),
        opusId = opusId, commentType = 11, commentOid = opusId,
        liked = stat?.optJSONObject("like")?.optBoolean("status", false) == true,
    )
}

/** 专栏搜索：`data.result[]` 里的标题带 `<em>` 高亮，封面在 `image_urls`。 */
internal fun mapSearchArticles(data: JSONObject, cleanHtml: (String) -> String): List<SearchArticleItem> =
    data.optJSONArray("result").objects().mapNotNull { item ->
        val id = item.l("id").takeIf { it > 0L } ?: item.s("id").toLongOrNull()?.takeIf { it > 0L }
            ?: return@mapNotNull null
        val title = cleanHtml(item.s("title")).ifBlank { item.s("title") }
        if (title.isBlank()) return@mapNotNull null
        val cover = item.optJSONArray("image_urls")?.stringList()?.firstOrNull().orEmpty()
            .ifBlank { item.s("cover") }
        SearchArticleItem(
            id = id, title = title, cover = image(cover, 420),
            author = cleanHtml(item.s("author")), mid = item.l("mid"),
            view = item.l("view"), reply = item.l("reply"), like = item.l("like"),
            pubTime = item.l("pub_time").takeIf { it > 0L } ?: item.l("pubdate"),
            desc = cleanHtml(item.s("desc")), categoryName = cleanHtml(item.s("category_name")),
        )
    }

internal fun mapArticleParagraphs(paragraphs: JSONArray?): List<ArticleBlock> =
    paragraphs.objects().flatMap(::mapArticleParagraph)

private fun mapArticleParagraph(paragraph: JSONObject): List<ArticleBlock> {
    return when (paragraph.optInt("para_type", 0)) {
        1 -> textBlock(paragraph.optJSONObject("text")?.optJSONArray("nodes"))
        2 -> picBlocks(paragraph.optJSONObject("pic"))
        3 -> paragraph.optJSONObject("line")?.optJSONObject("pic")?.let(::picBlocks)
            ?: listOf(ArticleBlock.Divider)
        4 -> quoteBlocks(paragraph)
        5 -> listBlocks(paragraph.optJSONObject("list"))
        6 -> linkCardBlock(paragraph.optJSONObject("link_card"))?.let(::listOf).orEmpty()
        7 -> paragraph.optJSONObject("code")?.s("content").orEmpty().takeIf { it.isNotBlank() }
            ?.let { listOf(ArticleBlock.Code(it)) }.orEmpty()
        8, 9 -> headingBlocks(paragraph)
        else -> textBlock(paragraph.optJSONObject("text")?.optJSONArray("nodes")) +
            picBlocks(paragraph.optJSONObject("pic"))
    }
}

private fun textBlock(nodes: JSONArray?): List<ArticleBlock> {
    val spans = articleSpans(nodes)
    return if (spans.isEmpty()) emptyList() else listOf(ArticleBlock.Text(spans))
}

private fun headingBlocks(paragraph: JSONObject): List<ArticleBlock> {
    val nodes = paragraph.optJSONObject("heading")?.optJSONArray("nodes")
        ?: paragraph.optJSONObject("text")?.optJSONArray("nodes")
    val spans = articleSpans(nodes)
    if (spans.isEmpty()) return emptyList()
    val level = paragraph.optJSONObject("format")?.optInt("heading_type", 1)?.coerceIn(1, 3) ?: 1
    return listOf(ArticleBlock.Heading(spans, level))
}

private fun quoteBlocks(paragraph: JSONObject): List<ArticleBlock> {
    paragraph.optJSONObject("text")?.let { text ->
        textBlock(text.optJSONArray("nodes")).takeIf { it.isNotEmpty() }?.let { blocks ->
            return blocks.map { block -> if (block is ArticleBlock.Text) ArticleBlock.Quote(block.spans) else block }
        }
    }
    return paragraph.optJSONObject("blockquote")?.optJSONArray("children").objects()
        .flatMap { child -> mapArticleParagraph(child) }
        .map { block -> if (block is ArticleBlock.Text) ArticleBlock.Quote(block.spans) else block }
}

private fun picBlocks(pic: JSONObject?): List<ArticleBlock> {
    if (pic == null) return emptyList()
    val nested = pic.optJSONArray("pics").objects()
    val items = nested.ifEmpty { listOf(pic) }
    return items.mapNotNull { entry ->
        val url = entry.s("url").ifBlank { pic.s("url") }
        if (url.isBlank()) return@mapNotNull null
        val width = entry.optInt("width", 0)
        val height = entry.optInt("height", 0)
        val ratio = if (width > 0 && height > 0) width.toFloat() / height else null
        ArticleBlock.Image(image(url, 0), ratio)
    }
}

private fun listBlocks(list: JSONObject?): List<ArticleBlock> {
    if (list == null) return emptyList()
    val items = list.optJSONArray("items").objects()
    if (items.isNotEmpty()) {
        return items.mapNotNull { item ->
            val spans = articleSpans(item.optJSONArray("nodes"))
            if (spans.isEmpty()) null else ArticleBlock.ListItem(spans, "•")
        }
    }
    return list.optJSONArray("children").objects().flatMap { child ->
        mapArticleParagraph(child).map { block ->
            if (block is ArticleBlock.Text) ArticleBlock.ListItem(block.spans, "•") else block
        }
    }
}

private fun linkCardBlock(linkCard: JSONObject?): ArticleBlock.LinkCard? {
    val card = linkCard?.optJSONObject("card") ?: return null
    val ugc = card.optJSONObject("ugc")
    val common = card.optJSONObject("common")
    val opus = card.optJSONObject("opus")
    val live = card.optJSONObject("live")
    val title = ugc?.s("title").orEmpty().ifBlank { common?.s("title").orEmpty() }
        .ifBlank { opus?.s("title").orEmpty() }.ifBlank { live?.s("title").orEmpty() }
        .ifBlank { card.s("title") }
    if (title.isBlank() && card.s("type").isBlank()) return null
    val desc = ugc?.s("desc_second").orEmpty()
        .ifBlank { common?.s("desc1").orEmpty() }
        .ifBlank { live?.s("desc_first").orEmpty() }
        .ifBlank { opus?.optJSONObject("author")?.s("name").orEmpty() }
        .ifBlank { card.s("desc") }
    val cover = ugc?.s("cover").orEmpty().ifBlank { common?.s("cover").orEmpty() }
        .ifBlank { opus?.s("cover").orEmpty() }.ifBlank { live?.s("cover").orEmpty() }
    val url = ugc?.s("jump_url").orEmpty().ifBlank { common?.s("jump_url").orEmpty() }
        .ifBlank { opus?.s("jump_url").orEmpty() }.ifBlank { live?.s("jump_url").orEmpty() }
        .ifBlank { card.s("jump_url") }
    return ArticleBlock.LinkCard(title, desc, image(cover, 320), url)
}

private fun articleSpans(nodes: JSONArray?): List<ArticleSpan> =
    nodes.objects().mapNotNull { node ->
        val word = node.optJSONObject("word")
        val rich = node.optJSONObject("rich")
        val link = node.optJSONObject("link")
        val formula = node.optJSONObject("formula")
        val text = word?.s("words").orEmpty()
            .ifBlank { rich?.s("text").orEmpty() }
            .ifBlank { rich?.s("orig_text").orEmpty() }
            .ifBlank { link?.s("show_text").orEmpty() }
            .ifBlank { formula?.s("latex_content").orEmpty() }
        if (text.isEmpty()) return@mapNotNull null
        val style = word?.optJSONObject("style") ?: rich?.optJSONObject("style")
            ?: link?.optJSONObject("style")
        ArticleSpan(
            text = text,
            bold = style?.optBoolean("bold", false) == true,
            italic = style?.optBoolean("italic", false) == true,
            color = parseArticleColor(word?.optString("color").orEmpty()),
            link = rich?.s("jump_url").orEmpty().ifBlank { link?.s("link").orEmpty() },
            sizeSp = word?.optDouble("font_size", 0.0)?.takeIf { it > 0.0 }?.toFloat(),
        )
    }

private val hexColor = Regex("#([0-9a-fA-F]{6})")

private fun parseArticleColor(raw: String): Long? {
    val hex = hexColor.find(raw)?.groupValues?.get(1) ?: return null
    return 0xFF000000L or hex.toLong(16)
}

private val articleImageTag = Regex("<img[^>]+src=[\"']([^\"']+)[\"'][^>]*>", RegexOption.IGNORE_CASE)
private val articleParagraphTag = Regex("</p>|<br\\s*/?>", RegexOption.IGNORE_CASE)

/** 旧文章没有 opus.paragraphs 时，从 HTML 正文里退而求其次抽出段落与图片。 */
private fun mapArticleHtml(html: String): List<ArticleBlock> {
    if (html.isBlank()) return emptyList()
    val out = ArrayList<ArticleBlock>()
    var index = 0
    for (match in articleImageTag.findAll(html)) {
        appendHtmlText(html.substring(index, match.range.first), out)
        val src = match.groupValues[1]
        if (src.isNotBlank()) out += ArticleBlock.Image(image(src, 0))
        index = match.range.last + 1
    }
    appendHtmlText(html.substring(index), out)
    return out
}

private fun appendHtmlText(html: String, out: MutableList<ArticleBlock>) {
    html.split(articleParagraphTag).forEach { chunk ->
        val text = cleanBiliHtml(chunk).trim()
        if (text.isNotEmpty()) out += ArticleBlock.Text(listOf(ArticleSpan(text)))
    }
}

private fun JSONArray?.stringList(): List<String> {
    if (this == null) return emptyList()
    val out = ArrayList<String>(length())
    for (i in 0 until length()) {
        val value = optString(i, "")
        if (value.isNotBlank()) out += value
    }
    return out
}
