package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.composed

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.ui.FormEditorContext
import io.github.chinokou.maipanel.feature.config.R

/** 消息与显示页：消息过滤与语音、视觉与图片、回复加工。 */
@Composable
internal fun MessagesComposedPage(
    ui: ComposedPageUi,
    callbacks: ComposedPageCallbacks,
    wide: Boolean,
    expansion: ComposedBlockExpansion,
    editorContext: FormEditorContext,
) {
    val spec = ui.spec
    val bannedWords: Int = ui.content.arraySize("message_receive", "message_receive.ban_words")
    val bannedRegex: Int = ui.content.arraySize("message_receive", "message_receive.ban_msgs_regex")
    ComposedPageColumns(
        wide = wide,
        singleColumn =
            listOf(
                spec.block("message-filter"),
                spec.block("visual"),
                spec.block("reply-processing"),
            ),
        leftColumn =
            listOf(
                spec.block("message-filter"),
                spec.block("visual"),
            ),
        rightColumn =
            listOf(
                spec.block("reply-processing"),
            ),
    ) { block ->
        if (block.id == "message-filter") {
            ComposedBlockSlot(
                block = block,
                ui = ui,
                expansion = expansion,
                callbacks = callbacks,
                editorContext = editorContext,
                showGroupDividers = true,
                footer = {
                    MaiText(
                        text = stringResource(R.string.config_bot_composed_banned_summary, bannedWords, bannedRegex),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                },
            )
        } else {
            ComposedBlockSlot(
                block = block,
                ui = ui,
                expansion = expansion,
                callbacks = callbacks,
                editorContext = editorContext,
            )
        }
    }
}
