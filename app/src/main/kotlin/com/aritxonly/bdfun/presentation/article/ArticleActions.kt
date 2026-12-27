package com.aritxonly.bdfun.presentation.article

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.feature.article.application.ArticleStateHolder
import com.aritxonly.bdfun.feature.article.application.ArticleUiState
import com.aritxonly.bdfun.ui.DetailActionBar
import com.aritxonly.bdfun.ui.DetailBarAction
import com.aritxonly.bdfun.ui.formatCount
import com.aritxonly.bdfun.ui.showToast
import com.aritxonly.teakui.icons.AdaptiveTeakUIIcons.Companion.current as teakIcons
import com.aritxonly.teakui.icons.AppGlyph
import com.aritxonly.teakui.modal.MiuixBottomSheet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class ArticleActions(
    private val holder: ArticleStateHolder,
    private val scope: CoroutineScope,
    private val context: Context,
) {
    fun like() { scope.launch { holder.toggleLike()?.let { context.showToast(it) } } }
    fun favorite() { scope.launch { holder.toggleFavorite()?.let { context.showToast(it) } } }
    fun repost(message: String, onSuccess: () -> Unit) {
        scope.launch {
            val error = holder.repost(message)
            if (error != null) context.showToast(error) else {
                context.showToast("已转发")
                onSuccess()
            }
        }
    }
}

@Composable
internal fun ArticleActionBar(ui: ArticleUiState, actions: ArticleActions, onComment: () -> Unit) {
    val interaction = ui.interaction
    var showRepost by rememberSaveable { mutableStateOf(false) }
    val iconSize = 20.dp
    DetailActionBar {
        DetailBarAction(
            if (interaction.liked) "取消点赞" else "点赞", formatCount(interaction.likeCount),
            selected = interaction.liked, enabled = !interaction.likeBusy,
            icon = { AppGlyph(teakIcons.drawables.like(interaction.liked), it, size = iconSize - 1.dp) },
            onClick = actions::like,
        )
        DetailBarAction("评论", formatCount(interaction.replyCount), icon = { tint ->
            AppGlyph(teakIcons.Reply, tint, size = iconSize)
        }, onClick = onComment)
        DetailBarAction(
            if (interaction.favorited) "取消收藏" else "收藏", formatCount(interaction.favoriteCount),
            selected = interaction.favorited, enabled = !interaction.favoriteBusy,
            icon = { AppGlyph(if (interaction.favorited) teakIcons.drawables.StarFilled else teakIcons.drawables.Star, it, size = iconSize) },
            onClick = actions::favorite,
        )
        DetailBarAction("转发", formatCount(interaction.shareCount), icon = {
            AppGlyph(teakIcons.Share, it, size = iconSize)
        }, onClick = { showRepost = true })
    }
    ArticleRepostSheet(showRepost, interaction.repostBusy, onDismiss = { showRepost = false }) { message ->
        actions.repost(message) { showRepost = false }
    }
}

@Composable
private fun ArticleRepostSheet(show: Boolean, busy: Boolean, onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var message by rememberSaveable { mutableStateOf("") }
    MiuixBottomSheet(
        show = show,
        title = "转发动态",
        onDismissRequest = onDismiss,
        allowDismiss = !busy,
        maxBodyHeight = 244.dp,
        endAction = {
            TextButton(enabled = !busy, onClick = { onSend(message.trim()) }) {
                Text(if (busy) "转发中" else "转发")
            }
        },
    ) { padding ->
        val fieldModifier = Modifier.fillMaxWidth().padding(padding).padding(horizontal = 20.dp)
        if (com.aritxonly.teakui.LocalTeakThemeMode.current == com.aritxonly.teakui.ThemeMode.Origin) {
            com.aritxonly.teakui.TeakPlainTextField(message, { message = it }, "说点什么", fieldModifier,
                singleLine = false, minLines = 3)
        } else OutlinedTextField(
            value = message,
            onValueChange = { message = it },
            modifier = fieldModifier,
            minLines = 3,
            placeholder = { Text("说点什么") },
        )
    }
}
