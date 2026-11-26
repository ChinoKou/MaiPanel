package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.composed

import androidx.compose.runtime.Composable
import io.github.chinokou.maipanel.core.form.ui.FormEditorContext

/** 身份与人格页：昵称与别名、人格与表达、对话提示词（docs/ARCHITECTURE.md §11.8）。 */
@Composable
internal fun IdentityComposedPage(
    ui: ComposedPageUi,
    callbacks: ComposedPageCallbacks,
    wide: Boolean,
    expansion: ComposedBlockExpansion,
    editorContext: FormEditorContext,
) {
    val spec = ui.spec
    ComposedPageColumns(
        wide = wide,
        singleColumn = listOf(spec.block("name"), spec.block("persona"), spec.block("prompt")),
        leftColumn = listOf(spec.block("name"), spec.block("persona")),
        rightColumn = listOf(spec.block("prompt")),
    ) { block ->
        ComposedBlockSlot(
            block = block,
            ui = ui,
            expansion = expansion,
            callbacks = callbacks,
            editorContext = editorContext,
            showGroupDividers = block.id == "persona" || block.id == "prompt",
        )
    }
}
