package com.aritxonly.bdfun

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import com.aritxonly.bdfun.feature.article.application.ArticleStateHolder
import com.aritxonly.bdfun.input.setContent
import com.aritxonly.bdfun.presentation.article.ArticlePage

/** 专栏 / 图文详情：独立 Activity，返回键与系统返回栈保持一致。 */
class ArticleActivity : BdFunActivity() {
    private var holder: ArticleStateHolder? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppGraph.ensure(applicationContext)
        val cvId = intent.getLongExtra(EXTRA_CV_ID, 0L)
        val opusId = intent.getStringExtra(EXTRA_OPUS_ID).orEmpty()
        if (cvId <= 0L && opusId.isBlank()) {
            finish()
            return
        }
        val settings = AppGraph.settings
        val articleHolder = ArticleStateHolder(AppGraph.articleRepository, cvId, opusId)
        holder = articleHolder
        setContent {
            com.aritxonly.teakui.navigation.TeakMorphMenuProvider {
                com.aritxonly.bdfun.ui.PhotoViewerRoot(
                    animationsEnabled = settings.animationsEnabled,
                ) {
                    ArticlePage(articleHolder, onBack = { finish() }, onOpenSpace = { navigateToSpace(this, it) })
                }
            }
        }
    }

    override fun onDestroy() {
        holder?.close()
        holder = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_CV_ID = "cv_id"
        private const val EXTRA_OPUS_ID = "opus_id"

        fun open(context: Context, cvId: Long) {
            if (cvId <= 0L) return
            context.startActivity(Intent(context, ArticleActivity::class.java).putExtra(EXTRA_CV_ID, cvId))
        }

        fun openOpus(context: Context, opusId: String) {
            if (opusId.isBlank()) return
            context.startActivity(Intent(context, ArticleActivity::class.java).putExtra(EXTRA_OPUS_ID, opusId))
        }
    }
}
