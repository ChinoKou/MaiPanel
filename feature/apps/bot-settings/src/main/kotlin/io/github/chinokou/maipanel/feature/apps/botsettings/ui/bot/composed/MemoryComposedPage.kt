package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.composed

import androidx.compose.runtime.Composable
import io.github.chinokou.maipanel.core.form.ui.FormEditorContext

/** 记忆与学习页：记忆开关、表达学习、黑话学习与表情包。 */
@Composable
internal fun MemoryComposedPage(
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
                spec.block("memory-switches"),
                spec.block("expression-learning"),
                spec.block("jargon-learning"),
                spec.block("emoji"),
            ),
        leftColumn =
            listOf(
                spec.block("memory-switches"),
                spec.block("expression-learning"),
                spec.block("jargon-learning"),
            ),
        rightColumn =
            listOf(
                spec.block("emoji"),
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
