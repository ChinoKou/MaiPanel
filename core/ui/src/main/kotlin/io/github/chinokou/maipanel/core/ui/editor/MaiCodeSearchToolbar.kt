package io.github.chinokou.maipanel.core.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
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
import io.github.chinokou.maipanel.core.ui.R
import kotlin.math.roundToInt

/** 代码查找的单个匹配区间（半开区间 `[start, end)`）。 */
public data class CodeSearchMatch(
    public val start: Int,
    public val end: Int,
)

/** 代码查找的高亮快照：包含全部匹配区间与当前激活项下标。 */
public data class CodeSearchHighlight(
    public val matches: List<CodeSearchMatch> = emptyList(),
    public val activeIndex: Int = -1,
)

/** 待执行的查找滚动请求，按递增版本号区分多次定位同一偏移的操作。 */
internal data class CodeSearchScrollRequest(
    val offset: Int,
    val version: Long,
)

/**
 * 代码编辑器与查找工具栏的共享状态：管理搜索高亮快照、正文滚动状态与按字符偏移定位请求。
 *
 * 将同一实例同时传入 [MaiCodeSearchToolbar] 与 [MaiCodeEditor] 后，查找命中区间会在正文中
 * 实时高亮，并在编辑器未获得焦点或只读时也能按排版行位置滚动到命中行。
 */
@Stable
public class MaiCodeSearchState internal constructor(
    public val scrollState: ScrollState,
) {
    /** 当前应展示在编辑器正文中的查找高亮。 */
    public var highlight: CodeSearchHighlight by mutableStateOf(CodeSearchHighlight())
        internal set

    /** 最新的滚动定位请求，由编辑器在布局就绪后消费。 */
    internal var pendingScrollRequest: CodeSearchScrollRequest? by mutableStateOf(null)
        private set

    private var scrollRequestVersion: Long = 0L
    private var textLayoutResultProvider: (() -> TextLayoutResult?)? = null

    /** 绑定编辑器的文本排版提供器。 */
    internal fun attachTextLayout(provider: () -> TextLayoutResult?) {
        textLayoutResultProvider = provider
    }

    /** 发出将编辑器滚动到指定字符偏移的请求。 */
    public fun requestScrollToOffset(offset: Int) {
        scrollRequestVersion += 1L
        pendingScrollRequest = CodeSearchScrollRequest(offset = offset.coerceAtLeast(0), version = scrollRequestVersion)
    }

    /** 根据当前排版与视口尺寸计算目标纵向滚动像素；布局尚未完成时返回 null。 */
    internal fun computeTargetScrollY(offset: Int): Int? {
        val layoutResult: TextLayoutResult = textLayoutResultProvider?.invoke() ?: return null
        val textLength: Int = layoutResult.layoutInput.text.length
        val clampedOffset: Int = offset.coerceIn(0, textLength)
        val line: Int = layoutResult.getLineForOffset(clampedOffset)
        return computeSearchTargetScrollY(
            lineTop = layoutResult.getLineTop(line),
            lineBottom = layoutResult.getLineBottom(line),
            viewportHeightPx = scrollState.viewportSize,
            maxScrollPx = scrollState.maxValue,
        )
    }
}

/** 创建并记住 [MaiCodeSearchState]，用于联动 [MaiCodeSearchToolbar] 与 [MaiCodeEditor]。 */
@Composable
public fun rememberMaiCodeSearchState(scrollState: ScrollState = rememberScrollState()): MaiCodeSearchState =
    remember(scrollState) { MaiCodeSearchState(scrollState = scrollState) }

/**
 * 代码编辑器的查找与替换工具栏：支持普通文本、大小写敏感与正则表达式匹配，以及单处/全部替换。
 *
 * 紧凑按钮保留 24dp 视觉尺寸，并通过 [MaiInlineIconButton] 补齐 48dp 隐形触摸热区。传入与
 * [MaiCodeEditor] 共享的 [searchState] 后，查找命中项会在正文中高亮并自动滚动至可视区域。
 *
 * @param textState 当前代码编辑器的文本状态。
 * @param modifier 修饰符。
 * @param readOnly 为 true 时仅提供查找跳转，隐藏替换行。
 * @param initiallyExpanded 非受控模式下的初始展开状态。
 * @param searchState 与代码编辑器共享的高亮与滚动联动状态。
 * @param expanded 可选受控展开状态；非空时由外部控制展开与收起。
 * @param onExpandedChange 展开状态变化回调。
 * @param showCollapsedTrigger 收起态是否显示工具栏自带的放大镜展开入口；由页面顶栏承载入口时传 false。
 */
@Composable
public fun MaiCodeSearchToolbar(
    textState: TextFieldState,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    initiallyExpanded: Boolean = true,
    searchState: MaiCodeSearchState? = null,
    expanded: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    showCollapsedTrigger: Boolean = true,
) {
    var internalToolsOpen: Boolean by remember { mutableStateOf(initiallyExpanded) }
    val toolsOpen: Boolean = expanded ?: internalToolsOpen
    val setToolsOpen: (Boolean) -> Unit = { next ->
        if (expanded == null) {
            internalToolsOpen = next
        }
        onExpandedChange?.invoke(next)
    }
    var replaceOpen: Boolean by remember { mutableStateOf(false) }
    val searchQueryState: TextFieldState = rememberTextFieldState()
    val replaceQueryState: TextFieldState = rememberTextFieldState()
    val searchQuery: String = searchQueryState.text.toString()
    val replaceQuery: String = replaceQueryState.text.toString()
    var caseSensitive: Boolean by remember { mutableStateOf(false) }
    var isRegex: Boolean by remember { mutableStateOf(false) }
    var currentMatchIndex: Int by remember { mutableIntStateOf(0) }
    var lastSearchSelection: TextRange? by remember(textState) { mutableStateOf(null) }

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

    val effectiveMatchIndex: Int =
        if (matches.isEmpty()) {
            -1
        } else {
            currentMatchIndex.coerceIn(0, matches.lastIndex)
        }

    fun clearManagedSelection() {
        val managed: TextRange? = lastSearchSelection
        if (shouldClearManagedSelection(currentSelection = textState.selection, managedSelection = managed)) {
            textState.edit {
                val cursor: Int = selection.start.coerceIn(0, length)
                selection = TextRange(cursor)
            }
        }
        lastSearchSelection = null
    }

    LaunchedEffect(matches.size) {
        if (currentMatchIndex >= matches.size) {
            currentMatchIndex = (matches.size - 1).coerceAtLeast(0)
        }
    }

    LaunchedEffect(toolsOpen, matches.isEmpty()) {
        if (!toolsOpen || matches.isEmpty()) {
            clearManagedSelection()
        }
    }

    val highlightSnapshot: CodeSearchHighlight =
        if (toolsOpen && matches.isNotEmpty() && effectiveMatchIndex in matches.indices) {
            CodeSearchHighlight(matches = matches, activeIndex = effectiveMatchIndex)
        } else {
            CodeSearchHighlight()
        }
    SideEffect {
        searchState?.highlight = highlightSnapshot
    }
    DisposableEffect(searchState, textState) {
        onDispose {
            searchState?.highlight = CodeSearchHighlight()
            clearManagedSelection()
        }
    }

    fun jumpToMatch(index: Int) {
        if (index in matches.indices) {
            val match: CodeSearchMatch = matches[index]
            var appliedRange: TextRange = TextRange.Zero
            textState.edit {
                val start: Int = match.start.coerceIn(0, length)
                val end: Int = match.end.coerceIn(start, length)
                appliedRange = TextRange(start, end)
                selection = appliedRange
            }
            lastSearchSelection = appliedRange.takeUnless { range -> range.collapsed }
            searchState?.requestScrollToOffset(match.start)
        }
    }

    fun goToPreviousMatch() {
        if (matches.isNotEmpty()) {
            val baseIndex: Int = effectiveMatchIndex.coerceAtLeast(0)
            val nextIndex: Int = if (baseIndex > 0) baseIndex - 1 else matches.lastIndex
            currentMatchIndex = nextIndex
            jumpToMatch(nextIndex)
        }
    }

    fun goToNextMatch() {
        if (matches.isNotEmpty()) {
            val baseIndex: Int = effectiveMatchIndex.coerceAtLeast(0)
            val nextIndex: Int = if (baseIndex < matches.lastIndex) baseIndex + 1 else 0
            currentMatchIndex = nextIndex
            jumpToMatch(nextIndex)
        }
    }

    val latestFocusFirstMatch: () -> Unit by rememberUpdatedState {
        currentMatchIndex = 0
        if (toolsOpen && matches.isNotEmpty()) {
            jumpToMatch(0)
        } else {
            clearManagedSelection()
        }
    }
    LaunchedEffect(toolsOpen, searchQuery, caseSensitive, isRegex) {
        latestFocusFirstMatch()
    }

    fun replaceCurrent() {
        if (!readOnly && matches.isNotEmpty() && effectiveMatchIndex in matches.indices) {
            val match: CodeSearchMatch = matches[effectiveMatchIndex]
            textState.edit {
                val start: Int = match.start.coerceIn(0, length)
                val end: Int = match.end.coerceIn(start, length)
                replace(start, end, replaceQuery)
                selection = TextRange(start + replaceQuery.length)
            }
            lastSearchSelection = null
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
        lastSearchSelection = null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (showCollapsedTrigger) MaiSpacing.inline else 0.dp),
    ) {
        if (!toolsOpen && showCollapsedTrigger) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = MaiSpacing.inline / 2),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiInlineIconButton(
                    icon = MaiIcons.Action.search,
                    contentDescription = stringResource(R.string.mai_code_search_find),
                    onClick = { setToolsOpen(true) },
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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiInlineSearchField(
                            state = searchQueryState,
                            placeholder = stringResource(R.string.mai_code_search_find_placeholder),
                            isError = regexError,
                            imeAction = ImeAction.Search,
                            clearContentDescription = stringResource(R.string.mai_code_search_clear),
                            onSubmit = ::goToNextMatch,
                            modifier = Modifier.weight(1f),
                        )

                        CompactToolIconButton(
                            icon = MaiIcons.Navigation.close,
                            contentDescription = stringResource(R.string.mai_code_search_close),
                            onClick = { setToolsOpen(false) },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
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

                        if (!readOnly) {
                            ModifierToggleChip(
                                label = stringResource(R.string.mai_code_search_replace),
                                contentDescription = stringResource(R.string.mai_code_search_replace),
                                active = replaceOpen,
                                onToggle = { replaceOpen = !replaceOpen },
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        val matchText: String =
                            when {
                                regexError -> stringResource(R.string.mai_code_search_invalid_regex)
                                searchQuery.isEmpty() -> ""
                                matches.isEmpty() -> stringResource(R.string.mai_code_search_no_matches)
                                else -> "${effectiveMatchIndex + 1}/${matches.size}"
                            }
                        if (matchText.isNotEmpty()) {
                            MaiText(
                                text = matchText,
                                role = MaiTextRole.Caption,
                                tone = if (regexError || matches.isEmpty()) MaiTextTone.DangerText else MaiTextTone.Secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        CompactToolIconButton(
                            icon = MaiIcons.Navigation.collapse,
                            contentDescription = stringResource(R.string.mai_code_search_prev),
                            enabled = matches.isNotEmpty(),
                            onClick = ::goToPreviousMatch,
                        )
                        CompactToolIconButton(
                            icon = MaiIcons.Navigation.expand,
                            contentDescription = stringResource(R.string.mai_code_search_next),
                            enabled = matches.isNotEmpty(),
                            onClick = ::goToNextMatch,
                        )
                    }

                    AnimatedVisibility(
                        visible = !readOnly && replaceOpen,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MaiInlineSearchField(
                                state = replaceQueryState,
                                placeholder = stringResource(R.string.mai_code_search_replace_placeholder),
                                leadingIcon = null,
                                imeAction = ImeAction.Done,
                                clearContentDescription = stringResource(R.string.mai_code_search_clear),
                                onSubmit = ::replaceCurrent,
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
                .background(MaiColor.surfaceSunken.copy(alpha = if (enabled) 0.55f else 0.25f))
                .border(
                    width = 1.dp,
                    color = MaiColor.border.copy(alpha = if (enabled) 0.5f else 0.25f),
                    shape = MaiShape.pill,
                ).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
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
            Modifier.border(1.dp, MaiColor.border.copy(alpha = 0.5f), MaiShape.pill)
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

/** 判断当前编辑器选区是否属于查找跳转遗留的非折叠选区，清空或收起查找时需将其折叠。 */
internal fun shouldClearManagedSelection(
    currentSelection: TextRange,
    managedSelection: TextRange?,
): Boolean = managedSelection != null && !managedSelection.collapsed && currentSelection == managedSelection

/** 计算将命中行定位到视口上方三分之一处的纵向滚动像素；布局未完成时返回 null。 */
internal fun computeSearchTargetScrollY(
    lineTop: Float,
    lineBottom: Float,
    viewportHeightPx: Int,
    maxScrollPx: Int,
): Int? {
    if (viewportHeightPx <= 0 || maxScrollPx < 0 || maxScrollPx == Int.MAX_VALUE) {
        return null
    }
    val lineCenter: Float = (lineTop + lineBottom) / 2f
    val rawTarget: Int = (lineCenter - viewportHeightPx / 3f).roundToInt()
    return rawTarget.coerceIn(0, maxScrollPx)
}

/** 计算需要在编辑器中渲染高亮的匹配索引窗口，防止超大文件单字符搜索产生过多样式区间。 */
internal fun visibleSearchHighlightIndices(
    totalMatches: Int,
    activeIndex: Int,
    maxCount: Int = MAX_VISIBLE_SEARCH_HIGHLIGHTS,
): IntRange {
    if (totalMatches <= 0 || maxCount <= 0) {
        return IntRange.EMPTY
    }
    if (totalMatches <= maxCount) {
        return 0 until totalMatches
    }
    val center: Int = activeIndex.coerceIn(0, totalMatches - 1)
    val start: Int = (center - maxCount / 2).coerceIn(0, totalMatches - maxCount)
    return start until (start + maxCount)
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

private val COMPACT_TOOL_BUTTON_SIZE: Dp = 26.dp
private val COMPACT_TOOL_ICON_SIZE: Dp = 14.dp
internal const val MAX_VISIBLE_SEARCH_HIGHLIGHTS: Int = 500
