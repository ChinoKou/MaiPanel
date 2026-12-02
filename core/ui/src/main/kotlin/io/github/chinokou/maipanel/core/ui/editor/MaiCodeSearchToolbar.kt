package io.github.chinokou.maipanel.core.ui.editor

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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineIconButton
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
import io.github.chinokou.maipanel.core.ui.R

/** 代码查找的单个匹配区间（半开区间 `[start, end)`）。 */
public data class CodeSearchMatch(
    public val start: Int,
    public val end: Int,
)

/**
 * 代码编辑器的查找与替换工具栏：支持普通文本、大小写敏感与正则表达式匹配，以及单处/全部替换。
 *
 * 紧凑按钮保留 24dp 视觉尺寸，并通过 [MaiInlineIconButton] 补齐 48dp 隐形触摸热区。
 *
 * @param textState 当前代码编辑器的文本状态。
 * @param modifier 修饰符。
 * @param readOnly 为 true 时仅提供查找跳转，隐藏替换行。
 * @param initiallyExpanded 初始是否展开工具栏。
 */
@Composable
public fun MaiCodeSearchToolbar(
    textState: TextFieldState,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    initiallyExpanded: Boolean = true,
) {
    var toolsOpen: Boolean by remember { mutableStateOf(initiallyExpanded) }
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
            findCodeSearchMatches(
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
            val match: CodeSearchMatch = matches[index]
            textState.edit {
                selection = TextRange(match.start, match.end)
            }
        }
    }

    fun replaceCurrent() {
        if (!readOnly && matches.isNotEmpty() && currentMatchIndex in matches.indices) {
            val match: CodeSearchMatch = matches[currentMatchIndex]
            textState.edit {
                val start: Int = match.start.coerceIn(0, length)
                val end: Int = match.end.coerceIn(start, length)
                replace(start, end, replaceQuery)
                selection = TextRange(start + replaceQuery.length)
            }
        }
    }

    fun replaceAll() {
        if (readOnly || matches.isEmpty() || searchQuery.isEmpty()) {
            return
        }
        val replaced: String =
            replaceCodeSearchAll(
                text = fullText,
                query = searchQuery,
                replacement = replaceQuery,
                caseSensitive = caseSensitive,
                isRegex = isRegex,
            ) ?: return
        textState.edit {
            replace(0, length, replaced)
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
                MaiInlineIconButton(
                    icon = MaiIcons.Action.search,
                    contentDescription = stringResource(R.string.mai_code_search_find),
                    onClick = { toolsOpen = true },
                    visualSize = COMPACT_TOOL_BUTTON_SIZE,
                    iconSize = COMPACT_TOOL_ICON_SIZE,
                    tint = MaiColor.content,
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
                            placeholder = stringResource(R.string.mai_code_search_find_placeholder),
                            modifier = Modifier.weight(1f),
                        )

                        val matchText: String =
                            when {
                                regexError -> stringResource(R.string.mai_code_search_invalid_regex)
                                searchQuery.isEmpty() -> ""
                                matches.isEmpty() -> stringResource(R.string.mai_code_search_no_matches)
                                else -> "${currentMatchIndex + 1}/${matches.size}"
                            }
                        if (matchText.isNotEmpty()) {
                            MaiText(
                                text = matchText,
                                role = MaiTextRole.Caption,
                                tone = if (regexError || matches.isEmpty()) MaiTextTone.DangerText else MaiTextTone.Secondary,
                            )
                        }

                        CompactToolIconButton(
                            icon = MaiIcons.Navigation.collapse,
                            contentDescription = stringResource(R.string.mai_code_search_prev),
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
                            contentDescription = stringResource(R.string.mai_code_search_next),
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
                            contentDescription = stringResource(R.string.mai_code_search_match_case),
                            active = caseSensitive,
                            onToggle = {
                                caseSensitive = !caseSensitive
                                currentMatchIndex = 0
                            },
                        )

                        ModifierToggleChip(
                            label = ".*",
                            contentDescription = stringResource(R.string.mai_code_search_regex),
                            active = isRegex,
                            onToggle = {
                                isRegex = !isRegex
                                currentMatchIndex = 0
                            },
                        )

                        CompactToolIconButton(
                            icon = MaiIcons.Navigation.close,
                            contentDescription = stringResource(R.string.mai_code_search_close),
                            onClick = { toolsOpen = false },
                        )
                    }

                    if (!readOnly) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            SearchCompactInput(
                                state = replaceQueryState,
                                placeholder = stringResource(R.string.mai_code_search_replace_placeholder),
                                modifier = Modifier.weight(1f),
                            )

                            CompactActionButton(
                                text = stringResource(R.string.mai_code_search_replace),
                                onClick = ::replaceCurrent,
                                enabled = matches.isNotEmpty(),
                            )

                            CompactActionButton(
                                text = stringResource(R.string.mai_code_search_replace_all),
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
}

/** 展开态密集工具栏图标按钮：维持 24dp 视觉与命中区，避免相邻按钮热区重叠误触。 */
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
                .size(COMPACT_TOOL_BUTTON_SIZE)
                .clip(MaiShape.pill)
                .background(MaiColor.surfaceSunken.copy(alpha = if (enabled) 0.5f else 0.2f))
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        MaiIcon(
            ref = icon,
            contentDescription = contentDescription,
            tint = if (enabled) MaiColor.content else MaiColor.contentDisabled,
            modifier = Modifier.size(COMPACT_TOOL_ICON_SIZE),
        )
    }
}

/** 紧凑文本动作按钮（替换、全部替换）；主色按钮使用 [MaiTextTone.OnAccent] 保障双主题对比度。 */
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
    val tone: MaiTextTone =
        when {
            !enabled -> MaiTextTone.Disabled
            primary -> MaiTextTone.OnAccent
            else -> MaiTextTone.Secondary
        }
    Box(
        modifier =
            modifier
                .height(COMPACT_TOOL_BUTTON_SIZE)
                .clip(MaiShape.pill)
                .background(background)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        MaiText(
            text = text,
            role = MaiTextRole.Caption,
            tone = tone,
        )
    }
}

/** 搜索修饰符切换芯片（如 `Aa`、`.*`）。 */
@Composable
private fun ModifierToggleChip(
    label: String,
    contentDescription: String,
    active: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background =
        if (active) {
            MaiColor.accent.copy(alpha = 0.22f)
        } else {
            MaiColor.surfaceSunken.copy(alpha = 0.5f)
        }
    val borderModifier: Modifier =
        if (active) {
            Modifier.border(1.dp, MaiColor.accent, MaiShape.pill)
        } else {
            Modifier
        }
    Box(
        modifier =
            modifier
                .height(COMPACT_TOOL_BUTTON_SIZE)
                .clip(MaiShape.pill)
                .then(borderModifier)
                .background(background)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics {
                    this.contentDescription = contentDescription
                    selected = active
                }.padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = if (active) MaiTextTone.AccentText else MaiTextTone.Secondary,
        )
    }
}

@Composable
private fun SearchCompactInput(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .height(COMPACT_INPUT_HEIGHT)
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

/** 计算全部匹配区间及是否存在正则表达式语法错误。 */
internal fun findCodeSearchMatches(
    text: String,
    query: String,
    caseSensitive: Boolean,
    isRegex: Boolean,
): Pair<List<CodeSearchMatch>, Boolean> {
    if (query.isEmpty() || text.isEmpty()) {
        return Pair(emptyList(), false)
    }
    if (isRegex) {
        val options: Set<RegexOption> = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        val regex: Regex = runCatching { Regex(query, options) }.getOrNull() ?: return Pair(emptyList(), true)
        val list: List<CodeSearchMatch> =
            regex
                .findAll(text)
                .map { result -> CodeSearchMatch(start = result.range.first, end = result.range.last + 1) }
                .toList()
        return Pair(list, false)
    }
    val list: MutableList<CodeSearchMatch> = mutableListOf()
    var start = 0
    while (start < text.length) {
        val index: Int = text.indexOf(query, startIndex = start, ignoreCase = !caseSensitive)
        if (index == -1) {
            break
        }
        list.add(CodeSearchMatch(start = index, end = index + query.length))
        start = index + query.length.coerceAtLeast(1)
    }
    return Pair(list, false)
}

/** 替换全部匹配项；正则无效时返回 `null`，替换串含非法分组引用时按字面文本安全替换。 */
internal fun replaceCodeSearchAll(
    text: String,
    query: String,
    replacement: String,
    caseSensitive: Boolean,
    isRegex: Boolean,
): String? {
    if (query.isEmpty()) return text
    if (isRegex) {
        val options: Set<RegexOption> = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        val regex: Regex = runCatching { Regex(query, options) }.getOrNull() ?: return null
        return runCatching {
            regex.replace(text, replacement)
        }.getOrElse {
            regex.replace(text, Regex.escapeReplacement(replacement))
        }
    }
    return text.replace(query, replacement, ignoreCase = !caseSensitive)
}

private val COMPACT_TOOL_BUTTON_SIZE: Dp = 24.dp
private val COMPACT_TOOL_ICON_SIZE: Dp = 14.dp
private val COMPACT_INPUT_HEIGHT: Dp = 26.dp
