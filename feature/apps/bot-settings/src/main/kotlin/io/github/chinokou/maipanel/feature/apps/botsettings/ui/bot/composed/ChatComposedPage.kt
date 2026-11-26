package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.composed

import androidx.compose.runtime.Composable
import io.github.chinokou.maipanel.core.form.ui.FormEditorContext

/** 聊天与回复页：回复行为、上下文、回复频率、防抖与引用频率。 */
@Composable
internal fun ChatComposedPage(
    ui: ComposedPageUi,
    callbacks: ComposedPageCallbacks,
    wide: Boolean,
    expansion: ComposedBlockExpansion,
    editorContext: FormEditorContext,
) {
    val spec = ui.spec
    ComposedPageColumns(
        wide = wide,
        singleColumn =
            listOf(
                spec.block("behavior"),
                spec.block("context"),
                spec.block("frequency"),
                spec.block("debounce"),
                spec.block("quote"),
            ),
        leftColumn =
            listOf(
                spec.block("behavior"),
                spec.block("quote"),
            ),
        rightColumn =
            listOf(
                spec.block("context"),
                spec.block("frequency"),
                spec.block("debounce"),
            ),
    ) { block ->
        ComposedBlockSlot(
            block = block,
            ui = ui,
            expansion = expansion,
            callbacks = callbacks,
            editorContext = editorContext,
        )
    }
}
