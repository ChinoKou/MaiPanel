package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import io.github.chinokou.maipanel.feature.config.R

/** 匹配范围。 */
internal data class SearchMatchRange(
    val start: Int,
    val end: Int,
)

/**
 * 源文件编辑器的搜索与替换工具栏。
 *
 * 标题栏与侧栏入口由页面提供，工具栏只保留查找、替换与跳转操作，默认展开。
 *
 * @param textState 当前编辑器的文本状态。
 * @param modifier 修饰符。
 */
@Composable
internal fun BotSourceToolbar(
    textState: TextFieldState,
    modifier: Modifier = Modifier,
) {
    var toolsOpen: Boolean by remember { mutableStateOf(true) }
    val searchQueryState: TextFieldState = rememberTextFieldState()
    val replaceQueryState: TextFieldState = rememberTextFieldState()
    val searchQuery: String = searchQueryState.text.toString()
    val replaceQuery: String = replaceQueryState.text.toString()
    var caseSensitive: Boolean by remember { mutableStateOf(false) }
    var isRegex: Boolean by remember { mutableStateOf(false) }
    var currentMatchIndex: Int by remember { mutableIntStateOf(0) }

    LaunchedEffect(searchQuery) {
        currentMatchIndex = 0
    }

    val fullText: String = textState.text.toString()

    val (matches, regexError) =
        remember(fullText, searchQuery, caseSensitive, isRegex) {
            calculateMatches(
                text = fullText,
                query = searchQuery,
                caseSensitive = caseSensitive,
                isRegex = isRegex,
            )
        }

    LaunchedEffect(matches.size) {
        if (currentMatchIndex >= matches.size) {
            currentMatchIndex = (matches.size - 1).coerceAtLeast(0)
        }
    }

    fun jumpToMatch(index: Int) {
        if (index in matches.indices) {
            val match = matches[index]
            textState.edit {
                selection = TextRange(match.start, match.end)
            }
        }
    }

    fun replaceCurrent() {
        if (matches.isNotEmpty() && currentMatchIndex in matches.indices) {
            val match = matches[currentMatchIndex]
            textState.edit {
                val start = match.start.coerceIn(0, length)
                val end = match.end.coerceIn(start, length)
                replace(start, end, replaceQuery)
                selection = TextRange(start + replaceQuery.length)
            }
        }
    }

    fun replaceAll() {
        if (matches.isEmpty() || searchQuery.isEmpty()) {
            return
        }
        if (isRegex) {
            val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            val regex = runCatching { Regex(searchQuery, options) }.getOrNull() ?: return
            val newText = regex.replace(fullText, replaceQuery)
            textState.edit {
                replace(0, length, newText)
            }
        } else {
            val newText = fullText.replace(searchQuery, replaceQuery, ignoreCase = !caseSensitive)
            textState.edit {
                replace(0, length, newText)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        if (!toolsOpen) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = MaiSpacing.inline / 2),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactToolIconButton(
                    icon = MaiIcons.Action.search,
                    contentDescription = stringResource(R.string.config_bot_source_find),
                    onClick = { toolsOpen = true },
                )
            }
        }

        AnimatedVisibility(
            visible = toolsOpen,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            MaiSurface(
                kind = MaiSurfaceKind.Panel,
                shape = MaiShape.card,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.field, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SearchCompactInput(
                            state = searchQueryState,
                            placeholder = stringResource(R.string.config_bot_source_find_placeholder),
                            modifier = Modifier.weight(1f),
                        )

                        val matchText =
                            when {
                                regexError -> stringResource(R.string.config_bot_source_invalid_regex)
                                searchQuery.isEmpty() -> ""
                                matches.isEmpty() -> stringResource(R.string.config_bot_source_no_matches)
                                else -> "${currentMatchIndex + 1}/${matches.size}"
                            }
                        if (matchText.isNotEmpty()) {
                            MaiText(
                                text = matchText,
                                role = MaiTextRole.Caption,
                                tone = if (regexError || matches.isEmpty()) MaiTextTone.Danger else MaiTextTone.Secondary,
                            )
                        }

                        CompactToolIconButton(
                            icon = MaiIcons.Navigation.collapse,
                            contentDescription = stringResource(R.string.config_bot_source_prev_match),
                            enabled = matches.isNotEmpty(),
                            onClick = {
                                if (matches.isNotEmpty()) {
                                    currentMatchIndex =
                                        if (currentMatchIndex > 0) currentMatchIndex - 1 else matches.size - 1
                                    jumpToMatch(currentMatchIndex)
                                }
                            },
                        )
                        CompactToolIconButton(
                            icon = MaiIcons.Navigation.expand,
                            contentDescription = stringResource(R.string.config_bot_source_next_match),
                            enabled = matches.isNotEmpty(),
                            onClick = {
                                if (matches.isNotEmpty()) {
                                    currentMatchIndex =
                                        if (currentMatchIndex < matches.size - 1) currentMatchIndex + 1 else 0
                                    jumpToMatch(currentMatchIndex)
                                }
                            },
                        )

                        ModifierToggleChip(
                            label = "Aa",
                            active = caseSensitive,
                            contentDescription = stringResource(R.string.config_bot_source_match_case),
                            onToggle = {
                                caseSensitive = !caseSensitive
                                currentMatchIndex = 0
                            },
                        )

                        ModifierToggleChip(
                            label = ".*",
                            active = isRegex,
                            contentDescription = stringResource(R.string.config_bot_source_regex),
                            onToggle = {
                                isRegex = !isRegex
                                currentMatchIndex = 0
                            },
                        )

                        CompactToolIconButton(
                            icon = MaiIcons.Navigation.close,
                            contentDescription = stringResource(R.string.config_bot_source_close_search),
                            onClick = { toolsOpen = false },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SearchCompactInput(
                            state = replaceQueryState,
                            placeholder = stringResource(R.string.config_bot_source_replace_placeholder),
                            modifier = Modifier.weight(1f),
                        )

                        CompactActionButton(
                            text = stringResource(R.string.config_bot_source_replace),
                            onClick = ::replaceCurrent,
                            enabled = matches.isNotEmpty(),
                        )

                        CompactActionButton(
                            text = stringResource(R.string.config_bot_source_replace_all),
                            onClick = ::replaceAll,
                            enabled = matches.isNotEmpty(),
                            primary = true,
                        )
                    }
                }
            }
        }
    }
}

/** 紧凑小图标按钮（尺寸约为 24dp，贴合工具条微型规范）。 */
@Composable
private fun CompactToolIconButton(
    icon: MaiIconRef,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier =
            modifier
                .size(24.dp)
                .clip(MaiShape.pill)
                .background(MaiColor.surfaceSunken.copy(alpha = if (enabled) 0.5f else 0.2f))
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        MaiIcon(
            ref = icon,
            contentDescription = contentDescription,
            tint = if (enabled) MaiColor.content else MaiColor.contentDisabled,
            modifier = Modifier.size(14.dp),
        )
    }
}

/** 紧凑操作按钮（替换、全部替换）。 */
@Composable
private fun CompactActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
) {
    val background =
        when {
            !enabled -> MaiColor.contentDisabled.copy(alpha = 0.2f)
            primary -> MaiColor.accent
            else -> MaiColor.surfaceSunken.copy(alpha = 0.65f)
        }
    val contentColor =
        when {
            !enabled -> MaiColor.contentDisabled
            primary -> MaiColor.onAccent
            else -> MaiColor.content
        }
    Box(
        modifier =
            modifier
                .height(24.dp)
                .clip(MaiShape.pill)
                .background(background)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        MaiText(
            text = text,
            role = MaiTextRole.Caption,
            tone = if (primary) MaiTextTone.Content else MaiTextTone.Secondary,
        )
    }
}

/** 搜索修饰符芯片按钮（如 Aa、.*，尺寸与紧凑小按钮高度对齐）。 */
@Composable
private fun ModifierToggleChip(
    label: String,
    active: Boolean,
    contentDescription: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background =
        if (active) {
            MaiColor.accent.copy(alpha = 0.22f)
        } else {
            MaiColor.surfaceSunken.copy(alpha = 0.5f)
        }
    val borderModifier =
        if (active) {
            Modifier.border(1.dp, MaiColor.accent, MaiShape.pill)
        } else {
            Modifier
        }
    Box(
        modifier =
            modifier
                .height(24.dp)
                .clip(MaiShape.pill)
                .then(borderModifier)
                .background(background)
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = if (active) MaiTextTone.Content else MaiTextTone.Secondary,
        )
    }
}

/** 单行紧凑文本输入框。 */
@Composable
private fun SearchCompactInput(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .height(26.dp)
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken.copy(alpha = 0.45f))
                .border(1.dp, MaiColor.border, MaiShape.field)
                .padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (state.text.isEmpty()) {
            MaiText(text = placeholder, role = MaiTextRole.Caption, tone = MaiTextTone.Disabled)
        }
        BasicTextField(
            state = state,
            textStyle = MaiTypography.body.copy(color = MaiColor.content, fontSize = 12.sp),
            cursorBrush = SolidColor(MaiColor.content),
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 计算全部匹配区间。 */
private fun calculateMatches(
    text: String,
    query: String,
    caseSensitive: Boolean,
    isRegex: Boolean,
): Pair<List<SearchMatchRange>, Boolean> {
    if (query.isEmpty() || text.isEmpty()) {
        return Pair(emptyList(), false)
    }
    if (isRegex) {
        val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        val regex = runCatching { Regex(query, options) }.getOrNull()
        if (regex == null) {
            return Pair(emptyList(), true)
        }
        val list =
            regex
                .findAll(text)
                .map { result -> SearchMatchRange(start = result.range.first, end = result.range.last + 1) }
                .toList()
        return Pair(list, false)
    }
    val list = mutableListOf<SearchMatchRange>()
    var start = 0
    while (start < text.length) {
        val index = text.indexOf(query, startIndex = start, ignoreCase = !caseSensitive)
        if (index == -1) {
            break
        }
        list.add(SearchMatchRange(start = index, end = index + query.length))
        start = index + query.length.coerceAtLeast(1)
    }
    return Pair(list, false)
}
