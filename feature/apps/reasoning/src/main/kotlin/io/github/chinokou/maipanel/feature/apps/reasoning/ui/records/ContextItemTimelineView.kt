package io.github.chinokou.maipanel.feature.apps.reasoning.ui.records

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.json.MaiJsonView
import io.github.chinokou.maipanel.core.ui.media.MaiAvatarImage
import io.github.chinokou.maipanel.core.ui.media.MaiMediaThumbnail
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.feature.apps.reasoning.R
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ParsedNaturalBlock
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.PromptRecordTarget
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningAvatarInfo
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningContextItem
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningSchemaParser
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.ReasoningScreenCallbacks

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ContextItemCard(
    index: Int,
    item: ReasoningContextItem,
    avatars: Map<String, ReasoningAvatarInfo>,
    toolCallTargets: Map<String, PromptRecordTarget>,
    callbacks: ReasoningScreenCallbacks,
    collapsible: Boolean = true,
    defaultCollapsed: Boolean = false,
    expanded: Boolean? = null,
    onToggleExpanded: (() -> Unit)? = null,
) {
    val accent: Color =
        when (item.role.lowercase()) {
            "system" -> MaiColor.info
            "user" -> MaiColor.success
            "assistant" -> MaiColor.warning
            "reasoning" -> MaiColor.accent
            "function_call", "tool" -> MaiColor.primaryAction
            else -> MaiColor.border
        }

    var localExpanded by rememberSaveable(item.itemId, index, defaultCollapsed, collapsible) {
        mutableStateOf(!collapsible || !defaultCollapsed)
    }
    val isExpanded: Boolean =
        when {
            !collapsible -> true
            expanded != null -> expanded
            else -> localExpanded
        }
    val handleToggle: () -> Unit = {
        if (onToggleExpanded != null) {
            onToggleExpanded()
        } else {
            localExpanded = !localExpanded
        }
    }

    val chevronRotation: Float by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing),
        label = "contextItemChevronRotation",
    )

    val isSystem: Boolean = item.role.equals("system", ignoreCase = true)
    val isToolOutput: Boolean =
        item.role.equals("tool", ignoreCase = true) || item.itemType == "FunctionCallOutputItem"
    val formattedTime: String = remember(item.timestamp) { formatContextItemTimestamp(item.timestamp) }
    val toolCall = item.toolCall
    val parsedBlocks: List<ParsedNaturalBlock> =
        remember(item.readableText, toolCall, item.outputJsonDoc) {
            if (toolCall != null || item.outputJsonDoc != null || item.readableText.isBlank()) {
                emptyList()
            } else {
                ReasoningSchemaParser.parseNaturalTextBlocks(item.readableText)
            }
        }
    val messageBlocks: List<ParsedNaturalBlock.MessageBlock> =
        remember(parsedBlocks) { parsedBlocks.filterIsInstance<ParsedNaturalBlock.MessageBlock>() }

    val collapsedTextPreview: String =
        when {
            toolCall != null -> toolCall.name
            messageBlocks.isNotEmpty() -> ""
            isSystem && item.readableText.isNotBlank() -> stringResource(R.string.reasoning_detail_system_summary, item.readableText.length)
            item.readableText.isNotBlank() -> item.readableText.replace('\n', ' ').trim()
            item.images.isNotEmpty() -> stringResource(R.string.reasoning_detail_images_summary, item.images.size)
            else -> ""
        }

    MaiCard(
        accentColor = accent,
        contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = 10.dp),
        contentSpacing = 0.dp,
    ) {
        val headerModifier: Modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (collapsible) {
                        Modifier
                            .clip(MaiShape.field)
                            .clickable(role = Role.Button, onClick = handleToggle)
                            .padding(vertical = 1.dp)
                    } else {
                        Modifier
                    },
                )

        if (toolCall != null) {
            Row(
                modifier = headerModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MaiText(text = "#$index", role = MaiTextRole.Number, tone = MaiTextTone.Secondary)
                MaiTag(text = "function call", tone = MaiTagTone.Neutral)
                MaiText(
                    text = toolCall.name,
                    role = MaiTextRole.Label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (formattedTime.isNotBlank()) {
                    MaiText(text = formattedTime, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                }
                if (collapsible) {
                    MaiIcon(
                        ref = MaiIcons.Navigation.expand,
                        contentDescription = null,
                        tint = MaiColor.contentSecondary,
                        modifier = Modifier.size(16.dp).rotate(chevronRotation),
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = MaiSpacing.inline),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    val target: PromptRecordTarget? = toolCallTargets[toolCall.callId]
                    if (toolCall.sourceLabel.isNotBlank() || target != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (toolCall.sourceLabel.isNotBlank()) {
                                MaiTag(text = toolCall.sourceLabel, tone = MaiTagTone.Status(MaiStatus.Info))
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            if (target != null) {
                                val targetLabel: String =
                                    stringResource(
                                        when (target.stage.trim().lowercase()) {
                                            "replyer" -> R.string.reasoning_action_inspect_replyer
                                            "emotion" -> R.string.reasoning_action_inspect_emotion
                                            "expression_selector", "expression_selection" -> R.string.reasoning_action_inspect_expression
                                            "jargon_learner", "jargon_learning_update" -> R.string.reasoning_action_inspect_jargon
                                            else -> R.string.reasoning_action_inspect_tool
                                        },
                                    )
                                MaiCompactActionButton(
                                    icon = MaiIcons.Action.openExternal,
                                    contentDescription = targetLabel,
                                    label = targetLabel,
                                    tint = MaiColor.accentText,
                                    onClick = { callbacks.onJumpToPromptRecord(target) },
                                )
                            }
                        }
                    }

                    MaiJsonView(document = toolCall.argumentsDoc)
                }
            }
            return@MaiCard
        }

        Row(
            modifier = headerModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MaiText(text = "#$index", role = MaiTextRole.Number, tone = MaiTextTone.Secondary)
            MaiTag(text = item.role, tone = MaiTagTone.Neutral)
            if (item.toolOutputName.isNotBlank()) {
                MaiTag(text = item.toolOutputName, tone = MaiTagTone.Accent)
            }
            if (!isExpanded && messageBlocks.isNotEmpty()) {
                CollapsedMessageHeaderPreview(messageBlocks = messageBlocks)
            } else if (!isExpanded && collapsedTextPreview.isNotBlank()) {
                MaiText(
                    text = collapsedTextPreview,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            if (formattedTime.isNotBlank()) {
                MaiText(text = formattedTime, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
            }
            if (collapsible) {
                MaiIcon(
                    ref = MaiIcons.Navigation.expand,
                    contentDescription = null,
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(16.dp).rotate(chevronRotation),
                )
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = MaiSpacing.inline),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                if (item.outputJsonDoc != null) {
                    MaiJsonView(document = item.outputJsonDoc)
                } else if (parsedBlocks.isNotEmpty()) {
                    NaturalTextBlocksView(
                        blocks = parsedBlocks,
                        avatars = avatars,
                        headerTime = formattedTime,
                        monospacePlain = isToolOutput,
                    )
                }

                item.images.forEachIndexed { imgIdx, imageRef ->
                    val src = remember(imageRef.path) { callbacks.reasoningImageSource(imageRef.path) }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        MaiMediaThumbnail(
                            source = src,
                            contentScale = ContentScale.Fit,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 100.dp, max = 240.dp)
                                    .clip(MaiShape.field)
                                    .clickable(role = Role.Button) {
                                        callbacks.onOpenLightbox(src, "请求图片 ${imgIdx + 1}")
                                    },
                        )
                        MaiText(
                            text = "${imageRef.mimeType}${imageRef.sizeBytes?.let { " · $it B" }.orEmpty()}",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }
            }
        }
    }
}

/** 折叠态 `<message>` 条目头部摘要：展示昵称标签与 msg_id，不暴露原始标签源码。 */
@Composable
internal fun RowScope.CollapsedMessageHeaderPreview(messageBlocks: List<ParsedNaturalBlock.MessageBlock>) {
    val first: ParsedNaturalBlock.MessageBlock = messageBlocks.first()
    val extraCount: Int = messageBlocks.size - 1
    Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (first.user.isNotBlank()) {
            MaiTag(
                text = first.user,
                tone = MaiTagTone.Accent,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        val idSuffix: String =
            buildString {
                if (first.msgId.isNotBlank()) {
                    append(first.msgId)
                } else if (first.user.isBlank() && first.body.isNotBlank()) {
                    append(first.body.replace('\n', ' ').trim())
                }
                if (extraCount > 0) {
                    if (isNotEmpty()) append(" ")
                    append("+$extraCount")
                }
            }
        if (idSuffix.isNotBlank()) {
            MaiText(
                text = idSuffix,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 渲染自然语言文本块与 `<message>` 引用块；头部已展示相同时间时省略重复时间戳。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NaturalTextBlocksView(
    blocks: List<ParsedNaturalBlock>,
    avatars: Map<String, ReasoningAvatarInfo>,
    headerTime: String,
    monospacePlain: Boolean,
) {
    val messageCount: Int = remember(blocks) { blocks.count { it is ParsedNaturalBlock.MessageBlock } }

    blocks.forEach { block ->
        when (block) {
            is ParsedNaturalBlock.PlainText -> {
                MaiText(
                    text = block.text,
                    role = if (monospacePlain) MaiTextRole.Code else MaiTextRole.Body,
                )
            }

            is ParsedNaturalBlock.MessageBlock -> {
                val avatarInfo: ReasoningAvatarInfo? = block.msgId.takeIf(String::isNotBlank)?.let { avatars[it] }
                val avatarSource: MediaSource? =
                    avatarInfo?.avatarUrl?.takeIf { it.startsWith("/") }?.let { raw ->
                        val basePath: String = raw.substringBefore('?')
                        val queryPart: String = raw.substringAfter('?', "")
                        val query: List<Pair<String, String>> =
                            if (queryPart.isBlank()) {
                                emptyList()
                            } else {
                                queryPart.split('&').mapNotNull { kv ->
                                    val k = kv.substringBefore('=')
                                    val v = kv.substringAfter('=', "")
                                    if (k.isNotBlank()) k to v else null
                                }
                            }
                        MediaSource.SessionPath(path = basePath, query = query)
                    }
                val showBlockTime: Boolean =
                    block.time.isNotBlank() &&
                        (headerTime.isBlank() || (messageCount > 1 && block.time != headerTime))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .width(2.dp)
                                .heightIn(min = 24.dp)
                                .background(MaiColor.accent.copy(alpha = 0.7f)),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (avatarInfo != null) {
                                MaiAvatarImage(
                                    source = avatarSource,
                                    fallbackLabel = avatarInfo.displayName.ifBlank { block.user },
                                    size = 22.dp,
                                )
                            }
                            if (block.user.isNotBlank()) {
                                MaiTag(text = block.user, tone = MaiTagTone.Neutral)
                            }
                            if (showBlockTime) {
                                MaiText(text = block.time, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                            }
                            if (block.msgId.isNotBlank()) {
                                MaiText(text = "msg ${block.msgId}", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                            }
                        }
                        if (block.body.isNotBlank()) {
                            MaiText(text = block.body, role = MaiTextRole.Body)
                        }
                    }
                }
            }
        }
    }
}
