package com.aritxonly.bdfun.presentation.article

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aritxonly.bdfun.core.model.article.ArticleBlock
import com.aritxonly.bdfun.core.model.article.ArticleSpan
import com.aritxonly.bdfun.openInAppWebPage
import com.aritxonly.bdfun.ui.rememberImageRequest
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ArticleBlockView(block: ArticleBlock) {
    val colors = MiuixTheme.colorScheme
    when (block) {
        is ArticleBlock.Text -> ArticleSpansText(block.spans, color = colors.onBackground, size = 16, lineHeight = 27)
        is ArticleBlock.Heading -> {
            val size = when (block.level) { 1 -> 20; 2 -> 18; else -> 16 }
            Column(modifier = Modifier.padding(top = 6.dp)) {
                ArticleSpansText(block.spans, color = colors.onBackground, size = size, lineHeight = size + 8, bold = true)
            }
        }
        is ArticleBlock.Image -> ArticleBodyImage(block)
        is ArticleBlock.Quote -> ArticleQuote(block.spans)
        is ArticleBlock.Code -> ArticleCode(block.content)
        is ArticleBlock.ListItem -> ArticleListItem(block)
        ArticleBlock.Divider -> HorizontalDivider(color = colors.dividerLine)
        is ArticleBlock.LinkCard -> ArticleLinkCard(block)
    }
}

@Composable
private fun ArticleSpansText(
    spans: List<ArticleSpan>, color: Color, size: Int, lineHeight: Int,
    bold: Boolean = false, modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val text = buildAnnotatedString {
        spans.forEach { span ->
            val spanColor = span.color?.let { Color(it.toInt()) }
                ?: if (span.link.isNotBlank()) colors.primary else color
            withStyle(
                SpanStyle(
                    color = spanColor,
                    fontWeight = if (bold || span.bold) FontWeight.SemiBold else FontWeight.Normal,
                    fontStyle = if (span.italic) FontStyle.Italic else FontStyle.Normal,
                    fontSize = (span.sizeSp ?: size.toFloat()).sp,
                    textDecoration = if (span.link.isNotBlank()) TextDecoration.Underline else null,
                ),
            ) { append(span.text) }
        }
    }
    Text(text = text, fontSize = size.sp, lineHeight = lineHeight.sp, modifier = modifier)
}

@Composable
private fun ArticleBodyImage(block: ArticleBlock.Image) {
    val colors = MiuixTheme.colorScheme
    var loadedRatio by remember(block.url) { mutableStateOf(block.aspectRatio) }
    val ratio = loadedRatio
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (ratio != null) Modifier.aspectRatio(ratio.coerceIn(0.25f, 4f))
                else Modifier.heightIn(min = 140.dp, max = 480.dp),
            )
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceContainerHigh),
    ) {
        AsyncImage(
            model = rememberImageRequest(block.url),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
            onSuccess = { state ->
                if (block.aspectRatio == null && loadedRatio == null) {
                    val drawable = state.result.drawable
                    if (drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0) {
                        loadedRatio = drawable.intrinsicWidth.toFloat() / drawable.intrinsicHeight
                    }
                }
            },
        )
    }
}

@Composable
private fun ArticleQuote(spans: List<ArticleSpan>) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceContainer)
            .padding(vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(start = 2.dp)
                .width(4.dp)
                .heightIn(min = 24.dp)
                .background(colors.outline, RoundedCornerShape(2.dp)),
        )
        ArticleSpansText(
            spans, color = colors.onBackgroundVariant, size = 15, lineHeight = 24,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        )
    }
}

@Composable
private fun ArticleCode(content: String) {
    val colors = MiuixTheme.colorScheme
    Text(
        text = content,
        color = colors.onBackground,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceContainer)
            .padding(12.dp),
    )
}

@Composable
private fun ArticleListItem(block: ArticleBlock.ListItem) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = block.marker,
            color = colors.onBackgroundVariant,
            fontSize = 15.sp,
            lineHeight = 27.sp,
            modifier = Modifier.width(16.dp),
        )
        ArticleSpansText(
            block.spans, color = colors.onBackground, size = 16, lineHeight = 27,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ArticleLinkCard(block: ArticleBlock.LinkCard) {
    val colors = MiuixTheme.colorScheme
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceContainer)
            .clickable(enabled = block.url.isNotBlank()) { openInAppWebPage(context, block.url) }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (block.cover.isNotBlank()) {
            Box(
                modifier = Modifier
                    .width(104.dp)
                    .height(65.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceContainerHigh),
            ) {
                AsyncImage(
                    model = rememberImageRequest(block.cover),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(65.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = block.title,
                color = colors.onBackground,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (block.desc.isNotBlank()) {
                Text(
                    text = block.desc,
                    color = colors.onBackgroundVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
