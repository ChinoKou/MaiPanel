package io.github.chinokou.maipanel.feature.apps.reasoning.ui.records

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.feature.apps.reasoning.R
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningRecordSummary
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningSchemaParser
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningSessionOption
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.ReasoningRecordsUiState
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.ReasoningScreenCallbacks
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

private const val SESSION_AUTO: String = "auto"
private const val SESSION_ALL_GROUPS: String = "__all_group_chats__"
private const val SESSION_ALL: String = "all"
private const val ACTION_DEBOUNCE_MS: Long = 320L

private val QUICK_ACTION_PRESETS: List<String> =
    listOf("reply", "stop", "wait", "web_fetch", "query_memory", "subagent")
private val PAGE_SIZE_OPTIONS: List<Int> = listOf(20, 50, 100)

@Composable
internal fun ReasoningFilesPane(
    state: ReasoningRecordsUiState,
    actionFilterOpen: Boolean,
    callbacks: ReasoningScreenCallbacks,
    onOpenExportDialog: () -> Unit,
    bottomInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val windowClass = currentMaiWindowClass()
    val isExpanded: Boolean = windowClass.width == MaiWidthClass.Expanded

    if (isExpanded) {
        Row(modifier = modifier.fillMaxSize()) {
            FilesListColumn(
                state = state,
                actionFilterOpen = actionFilterOpen,
                callbacks = callbacks,
                openDetailPageOnClick = false,
                bottomInset = bottomInset,
                modifier = Modifier.width(360.dp).fillMaxHeight(),
            )
            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaiColor.divider))
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                if (state.selectedRecord != null) {
                    ReasoningDetailPane(
                        state = state,
                        callbacks = callbacks,
                        bottomInset = bottomInset,
                        showInlineActionBar = true,
                        onOpenExportDialog = onOpenExportDialog,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        MaiEmptyState(
                            title = stringResource(R.string.reasoning_select_record_title),
                            description = stringResource(R.string.reasoning_select_record_desc),
                            icon = MaiIcons.Domain.brain,
                        )
                    }
                }
            }
        }
    } else {
        FilesListColumn(
            state = state,
            actionFilterOpen = actionFilterOpen,
            callbacks = callbacks,
            openDetailPageOnClick = true,
            bottomInset = bottomInset,
            modifier = modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun FilesListColumn(
    state: ReasoningRecordsUiState,
    actionFilterOpen: Boolean,
    callbacks: ReasoningScreenCallbacks,
    openDetailPageOnClick: Boolean,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current

    val actionFieldState: TextFieldState = rememberTextFieldState(initialText = state.actionFilter)
    val sessionQueryState: TextFieldState = rememberTextFieldState()
    var sessionExpanded by rememberSaveable(state.selectedStage) { mutableStateOf(false) }

    LaunchedEffect(state.selectedStage) {
        actionFieldState.setTextAndPlaceCursorAtEnd(state.actionFilter)
        sessionQueryState.clearText()
    }
    LaunchedEffect(state.actionFilter) {
        if (actionFieldState.text.toString().trim() != state.actionFilter.trim()) {
            actionFieldState.setTextAndPlaceCursorAtEnd(state.actionFilter)
        }
    }
    LaunchedEffect(state.selectedStage, state.selectedSession) {
        snapshotFlow { actionFieldState.text.toString().trim() }
            .distinctUntilChanged()
            .collectLatest { draft ->
                if (draft != state.actionFilter.trim()) {
                    delay(ACTION_DEBOUNCE_MS)
                    callbacks.onUpdateRecordFilters(state.selectedSession, draft, "")
                }
            }
    }
    LaunchedEffect(state.page, state.selectedSession, state.actionFilter, state.pageSize) {
        if (listState.firstVisibleItemIndex > 0) {
            listState.scrollToItem(0)
        }
    }

    val safePageSize: Int = state.pageSize.coerceAtLeast(1)
    val totalPages: Int = ((state.total + safePageSize - 1) / safePageSize).coerceAtLeast(1)

    val resolvedAutoSession: ReasoningSessionOption? =
        remember(state.resolvedSession, state.sessions) {
            state.sessions.firstOrNull { it.id == state.resolvedSession }
                ?: state.sessions.firstOrNull()
        }
    val currentSessionId: String = state.selectedSession.ifBlank { SESSION_AUTO }
    val activeSessionLabel: String =
        when (currentSessionId) {
            SESSION_AUTO -> {
                resolvedAutoSession?.displayName
                    ?: stringResource(R.string.reasoning_browser_filter_session_auto)
            }

            SESSION_ALL_GROUPS -> {
                stringResource(R.string.reasoning_browser_filter_session_groups)
            }

            SESSION_ALL -> {
                stringResource(R.string.reasoning_browser_filter_session_all)
            }

            else -> {
                state.sessions.firstOrNull { it.id == currentSessionId }?.displayName ?: currentSessionId
            }
        }
    val activeSessionSubtitle: String? =
        when (currentSessionId) {
            SESSION_AUTO -> {
                val base: String = stringResource(R.string.reasoning_browser_filter_session_auto)
                val sub: String = resolvedAutoSession?.subtitle.orEmpty()
                if (sub.isNotBlank()) "$base · $sub" else base
            }

            SESSION_ALL_GROUPS, SESSION_ALL -> {
                null
            }

            else -> {
                state.sessions
                    .firstOrNull { it.id == currentSessionId }
                    ?.subtitle
                    ?.takeIf(String::isNotBlank)
            }
        }

    Column(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = actionFilterOpen,
            enter =
                expandVertically(
                    animationSpec = tween(MaiMotion.medium),
                    expandFrom = Alignment.Top,
                ) + fadeIn(tween(MaiMotion.short)),
            exit =
                shrinkVertically(
                    animationSpec = tween(MaiMotion.short),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(tween(MaiMotion.short)),
        ) {
            ActionFilterPanel(
                state = state,
                actionFieldState = actionFieldState,
                onSubmitAction = { value ->
                    focusManager.clearFocus()
                    actionFieldState.setTextAndPlaceCursorAtEnd(value)
                    callbacks.onUpdateRecordFilters(state.selectedSession, value.trim(), "")
                },
            )
        }

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(MaiColor.surface)
                    .padding(horizontal = MaiSpacing.page, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!actionFilterOpen && (state.actionFilter.isNotBlank() || state.returnTarget != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.actionFilter.isNotBlank()) {
                        ActiveActionPill(
                            action = state.actionFilter,
                            onClear = {
                                actionFieldState.clearText()
                                callbacks.onUpdateRecordFilters(state.selectedSession, "", "")
                            },
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (state.returnTarget != null) {
                        MaiCompactActionButton(
                            icon = MaiIcons.Navigation.back,
                            contentDescription = stringResource(R.string.reasoning_action_return_chat),
                            label = stringResource(R.string.reasoning_action_return_chat),
                            tint = MaiColor.accentText,
                            onClick = callbacks.onReturnToCaller,
                        )
                    }
                }
            }

            SessionInlineExpandableSelector(
                state = state,
                currentSessionId = currentSessionId,
                activeSessionLabel = activeSessionLabel,
                activeSessionSubtitle = activeSessionSubtitle,
                resolvedAutoSession = resolvedAutoSession,
                expanded = sessionExpanded,
                sessionQueryState = sessionQueryState,
                onToggleExpanded = {
                    focusManager.clearFocus()
                    sessionExpanded = !sessionExpanded
                },
                onSelectSession = { chosenId ->
                    focusManager.clearFocus()
                    sessionExpanded = false
                    callbacks.onUpdateRecordFilters(chosenId, state.actionFilter, "")
                },
            )
        }

        MaiDivider()

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            MaiPullToRefresh(
                isRefreshing = state.loadingFiles,
                onRefresh = callbacks.onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.loadingFiles && state.records.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            MaiText(text = stringResource(R.string.reasoning_loading_records), tone = MaiTextTone.Secondary)
                        }
                    }

                    state.records.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            MaiEmptyState(
                                title = stringResource(R.string.reasoning_records_empty_title),
                                description = stringResource(R.string.reasoning_records_empty_desc),
                                icon = MaiIcons.Action.search,
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        ) {
                            items(state.records, key = { "${it.stage}:${it.sessionId}:${it.stem}" }) { rec ->
                                RecordSummaryCard(
                                    item = rec,
                                    stageLabel = state.selectedStageLabel.ifBlank { rec.stage },
                                    selected =
                                        !openDetailPageOnClick &&
                                            state.selectedRecord?.stem == rec.stem &&
                                            state.selectedRecord.sessionId == rec.sessionId,
                                    onClick = { callbacks.onSelectRecord(rec, openDetailPageOnClick) },
                                )
                            }
                        }
                    }
                }
            }
        }

        ReasoningPaginationBottomBar(
            page = state.page,
            totalPages = totalPages,
            pageSize = state.pageSize,
            totalItems = state.total,
            bottomInset = bottomInset,
            onSelectPageSize = callbacks.onUpdatePageSize,
            onGoToPage = callbacks.onGoToRecordsPage,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionFilterPanel(
    state: ReasoningRecordsUiState,
    actionFieldState: TextFieldState,
    onSubmitAction: (String) -> Unit,
) {
    val dynamicActions: List<String> =
        remember(state.records) {
            val fromPage: List<String> =
                state.records
                    .map { ReasoningSchemaParser.normalizeActionPreview(it.actionPreview) }
                    .flatMap { raw ->
                        raw
                            .split("、", ",", " ")
                            .map(String::trim)
                            .filter { it.isNotBlank() && it.length <= 24 }
                    }
            (QUICK_ACTION_PRESETS + fromPage).distinct().take(12)
        }

    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.page, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompactInlineInputField(
                state = actionFieldState,
                placeholder = stringResource(R.string.reasoning_action_filter_hint),
                leadingIcon = MaiIcons.Action.filter,
                onClear = { onSubmitAction("") },
                onSubmit = { onSubmitAction(actionFieldState.text.toString().trim()) },
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                dynamicActions.forEach { preset ->
                    val active: Boolean = state.actionFilter.equals(preset, ignoreCase = true)
                    SelectableFilterChip(
                        label = preset,
                        selected = active,
                        onClick = { onSubmitAction(if (active) "" else preset) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveActionPill(
    action: String,
    onClear: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .clip(MaiShape.pill)
                .background(MaiColor.accent.copy(alpha = 0.14f))
                .border(1.dp, MaiColor.accent.copy(alpha = 0.7f), MaiShape.pill)
                .clickable(role = Role.Button, onClick = onClear)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MaiIcon(
            ref = MaiIcons.Action.filter,
            contentDescription = null,
            tint = MaiColor.accentText,
            modifier = Modifier.size(12.dp),
        )
        MaiText(
            text = action,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.AccentText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MaiIcon(
            ref = MaiIcons.Navigation.close,
            contentDescription = stringResource(R.string.reasoning_action_clear_filter),
            tint = MaiColor.accentText,
            modifier = Modifier.size(12.dp),
        )
    }
}

@Composable
private fun SessionInlineExpandableSelector(
    state: ReasoningRecordsUiState,
    currentSessionId: String,
    activeSessionLabel: String,
    activeSessionSubtitle: String?,
    resolvedAutoSession: ReasoningSessionOption?,
    expanded: Boolean,
    sessionQueryState: TextFieldState,
    onToggleExpanded: () -> Unit,
    onSelectSession: (String) -> Unit,
) {
    val autoLabel: String = stringResource(R.string.reasoning_browser_filter_session_auto)
    val groupsLabel: String = stringResource(R.string.reasoning_browser_filter_session_groups)
    val allLabel: String = stringResource(R.string.reasoning_browser_filter_session_all)
    val currentBadge: String = stringResource(R.string.reasoning_browser_session_current_badge)

    val query: String = sessionQueryState.text.toString().trim()
    val allOptions: List<MaiChoiceOption> =
        remember(state.sessions, resolvedAutoSession, query, autoLabel, groupsLabel, allLabel) {
            val builtIn: List<MaiChoiceOption> =
                listOf(
                    MaiChoiceOption(
                        id = SESSION_AUTO,
                        label = autoLabel,
                        description = resolvedAutoSession?.displayName?.takeIf(String::isNotBlank),
                    ),
                    MaiChoiceOption(id = SESSION_ALL_GROUPS, label = groupsLabel),
                    MaiChoiceOption(id = SESSION_ALL, label = allLabel),
                )
            val streamOptions: List<MaiChoiceOption> =
                state.sessions.map { s ->
                    MaiChoiceOption(
                        id = s.id,
                        label = s.displayName,
                        description = s.subtitle.takeIf(String::isNotBlank),
                    )
                }
            val combined: List<MaiChoiceOption> = builtIn + streamOptions
            if (query.isEmpty()) {
                combined
            } else {
                combined.filter { opt ->
                    opt.label.contains(query, ignoreCase = true) ||
                        opt.id.contains(query, ignoreCase = true) ||
                        (opt.description?.contains(query, ignoreCase = true) == true)
                }
            }
        }

    MaiExpandablePanel(
        title = activeSessionLabel,
        subtitle = activeSessionSubtitle,
        expanded = expanded,
        onToggleExpanded = onToggleExpanded,
        stateKey = "reasoning-session-${state.selectedStage}",
        leading = {
            MaiIcon(
                ref = MaiIcons.Domain.chat,
                contentDescription = null,
                tint = if (currentSessionId != SESSION_AUTO) MaiColor.accentText else MaiColor.contentSecondary,
                modifier = Modifier.size(16.dp),
            )
        },
        trailingSummary = {
            if (expanded) {
                MaiTag(text = currentBadge, tone = MaiTagTone.Accent)
            }
        },
        contentPaddingTop = 4.dp,
        contentSpacing = 6.dp,
    ) {
        CompactInlineInputField(
            state = sessionQueryState,
            placeholder = stringResource(R.string.reasoning_browser_filter_session_search),
            leadingIcon = MaiIcons.Action.search,
            onClear = { sessionQueryState.clearText() },
        )

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            allOptions.forEach { option ->
                MaiChoiceCard(
                    option = option,
                    selected = currentSessionId == option.id,
                    onClick = { onSelectSession(option.id) },
                )
            }
        }
    }
}

@Composable
private fun CompactInlineInputField(
    state: TextFieldState,
    placeholder: String,
    leadingIcon: MaiIconRef,
    onClear: () -> Unit,
    onSubmit: (() -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(MaiShape.field)
                .background(MaiColor.screen)
                .border(1.dp, MaiColor.border.copy(alpha = 0.65f), MaiShape.field)
                .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MaiIcon(
            ref = leadingIcon,
            contentDescription = null,
            tint = MaiColor.contentSecondary,
            modifier = Modifier.size(15.dp),
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (state.text.isEmpty()) {
                MaiText(
                    text = placeholder,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                state = state,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = MaiTypography.body.copy(color = MaiColor.content),
                cursorBrush = SolidColor(MaiColor.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = onSubmit?.let { cb -> { cb() } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (state.text.isNotEmpty()) {
            Box(
                modifier =
                    Modifier
                        .size(24.dp)
                        .clip(MaiShape.pill)
                        .clickable(role = Role.Button, onClick = onClear),
                contentAlignment = Alignment.Center,
            ) {
                MaiIcon(
                    ref = MaiIcons.Navigation.close,
                    contentDescription = stringResource(R.string.reasoning_action_clear_filter),
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun ReasoningPaginationBottomBar(
    page: Int,
    totalPages: Int,
    pageSize: Int,
    totalItems: Int,
    bottomInset: Dp,
    onSelectPageSize: (Int) -> Unit,
    onGoToPage: (Int) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var editingPage by remember { mutableStateOf(false) }
    var hadFocus by remember { mutableStateOf(false) }
    val pageFieldState: TextFieldState = rememberTextFieldState(initialText = page.toString())
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(editingPage, page) {
        if (editingPage) {
            hadFocus = false
            val text = page.toString()
            pageFieldState.edit {
                replace(0, length, text)
                selection = TextRange(0, text.length)
            }
            focusRequester.requestFocus()
        } else {
            pageFieldState.setTextAndPlaceCursorAtEnd(page.toString())
        }
    }

    fun commitPageEdit() {
        val parsed: Int? =
            pageFieldState.text
                .toString()
                .trim()
                .toIntOrNull()
        editingPage = false
        hadFocus = false
        focusManager.clearFocus()
        if (parsed != null) {
            val clamped: Int = parsed.coerceIn(1, totalPages)
            if (clamped != page) {
                onGoToPage(clamped)
            }
        }
    }

    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        dock = MaiSurfaceDock.Bottom,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            MaiDivider(engraved = false)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            start = MaiSpacing.inline,
                            end = MaiSpacing.inline,
                            top = 7.dp,
                            bottom = 7.dp + bottomInset,
                        ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier =
                        Modifier
                            .height(34.dp)
                            .clip(MaiShape.field)
                            .background(MaiColor.surfaceSunken)
                            .border(1.dp, MaiColor.border.copy(alpha = 0.65f), MaiShape.field),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PAGE_SIZE_OPTIONS.forEachIndexed { idx, option ->
                        if (idx > 0) {
                            Box(modifier = Modifier.width(1.dp).height(16.dp).background(MaiColor.divider))
                        }
                        val active: Boolean = option == pageSize
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .background(if (active) MaiColor.accent.copy(alpha = 0.16f) else Color.Transparent)
                                    .clickable(role = Role.RadioButton) { onSelectPageSize(option) }
                                    .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            MaiText(
                                text = option.toString(),
                                role = MaiTextRole.Number,
                                tone = if (active) MaiTextTone.AccentText else MaiTextTone.Secondary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                if (totalItems > 0) {
                    MaiText(
                        text = stringResource(R.string.reasoning_records_total_compact, totalItems),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Row(
                    modifier =
                        Modifier
                            .height(34.dp)
                            .clip(MaiShape.field)
                            .background(MaiColor.surfaceSunken)
                            .border(
                                width = 1.dp,
                                color = if (editingPage) MaiColor.accent else MaiColor.border.copy(alpha = 0.7f),
                                shape = MaiShape.field,
                            ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val canPrev: Boolean = page > 1
                    val canNext: Boolean = page < totalPages
                    Box(
                        modifier =
                            Modifier
                                .fillMaxHeight()
                                .width(30.dp)
                                .clickable(enabled = canPrev, role = Role.Button) {
                                    editingPage = false
                                    onGoToPage(page - 1)
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        MaiIcon(
                            ref = MaiIcons.Navigation.back,
                            contentDescription = stringResource(R.string.reasoning_page_prev),
                            tint = if (canPrev) MaiColor.content else MaiColor.contentDisabled,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Box(modifier = Modifier.width(1.dp).height(16.dp).background(MaiColor.divider))

                    if (editingPage) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .background(MaiColor.screen)
                                    .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            BasicTextField(
                                state = pageFieldState,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                inputTransformation =
                                    InputTransformation {
                                        val digits: String = asCharSequence().filter(Char::isDigit).take(5).toString()
                                        if (digits != asCharSequence().toString()) {
                                            replace(0, length, digits)
                                        }
                                    },
                                textStyle = MaiTypography.number.copy(color = MaiColor.content, textAlign = TextAlign.Center),
                                cursorBrush = SolidColor(MaiColor.accent),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                                onKeyboardAction = { commitPageEdit() },
                                modifier =
                                    Modifier
                                        .widthIn(min = 28.dp, max = 52.dp)
                                        .focusRequester(focusRequester)
                                        .onFocusChanged { fs ->
                                            if (fs.isFocused) {
                                                hadFocus = true
                                            } else if (hadFocus && editingPage) {
                                                commitPageEdit()
                                            }
                                        },
                            )
                            MaiText(
                                text = "/ $totalPages",
                                role = MaiTextRole.Number,
                                tone = MaiTextTone.Secondary,
                                maxLines = 1,
                            )
                        }
                    } else {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .clickable(role = Role.Button) { editingPage = true }
                                    .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            MaiText(
                                text = "$page / $totalPages",
                                role = MaiTextRole.Number,
                                tone = MaiTextTone.Content,
                                maxLines = 1,
                            )
                        }
                    }

                    Box(modifier = Modifier.width(1.dp).height(16.dp).background(MaiColor.divider))
                    Box(
                        modifier =
                            Modifier
                                .fillMaxHeight()
                                .width(30.dp)
                                .clickable(enabled = canNext, role = Role.Button) {
                                    editingPage = false
                                    onGoToPage(page + 1)
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        MaiIcon(
                            ref = MaiIcons.Navigation.forward,
                            contentDescription = stringResource(R.string.reasoning_page_next),
                            tint = if (canNext) MaiColor.content else MaiColor.contentDisabled,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .clip(MaiShape.pill)
                .background(if (selected) MaiColor.accent else MaiColor.surfaceSunken)
                .border(
                    width = 1.dp,
                    color = if (selected) MaiColor.accent else MaiColor.border.copy(alpha = 0.55f),
                    shape = MaiShape.pill,
                ).clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = if (selected) MaiTextTone.Content else MaiTextTone.Secondary,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordSummaryCard(
    item: ReasoningRecordSummary,
    stageLabel: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val normalizedAction: String =
        remember(item.actionPreview) { ReasoningSchemaParser.normalizeActionPreview(item.actionPreview) }
    val isErrorStage: Boolean =
        item.stage == "llm_error" || normalizedAction.contains("失败") || normalizedAction.contains("异常")

    val semanticAccent: Color =
        when {
            selected -> MaiColor.accent
            isErrorStage -> MaiColor.danger
            normalizedAction.contains("reply") -> MaiColor.success
            normalizedAction.contains("stop") || normalizedAction.contains("wait") -> MaiColor.border
            normalizedAction.isNotBlank() -> MaiColor.info
            else -> MaiColor.border
        }

    val primaryTitle: String =
        item.displayTitle
            .ifBlank { normalizedAction }
            .ifBlank { stageLabel.ifBlank { item.stage } }

    val timeStr: String = remember(item.timestampMillis) { formatRecordListTime(item.timestampMillis) }
    val metaLine: String =
        remember(item.modelName, item.durationMs, item.totalTokens) {
            listOfNotNull(
                formatShortModelName(item.modelName).takeIf(String::isNotBlank),
                item.durationMs?.let(::formatReasoningDuration),
                item.totalTokens?.takeIf { it > 0 }?.let { "${formatCompactTokens(it)} tok" },
            ).joinToString(" · ")
        }

    MaiCard(
        onClick = onClick,
        accentColor = semanticAccent,
        contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = 10.dp),
        contentSpacing = 6.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MaiText(
                text = primaryTitle,
                role = MaiTextRole.Subtitle,
                tone =
                    when {
                        selected -> MaiTextTone.AccentText
                        isErrorStage -> MaiTextTone.DangerText
                        else -> MaiTextTone.Content
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (timeStr.isNotBlank()) {
                MaiText(
                    text = timeStr,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                )
            }
        }

        if (item.selectedExpressions.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item.selectedExpressions.take(3).forEach { expr ->
                    val chipText: String =
                        if (expr.situation.isNotBlank()) "${expr.situation} → ${expr.style}" else expr.style
                    MaiTag(text = chipText, tone = MaiTagTone.Accent)
                }
                if (item.selectedExpressions.size > 3) {
                    MaiTag(text = "+${item.selectedExpressions.size - 3}", tone = MaiTagTone.Neutral)
                }
            }
        } else if (item.stage == "jargon_learning_update" && item.relatedJsonPaths.size > 1) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MaiTag(
                    text = stringResource(R.string.reasoning_browser_jargon_files, item.relatedJsonPaths.size),
                    tone = MaiTagTone.Accent,
                )
                if (item.outputPreview.isNotBlank()) {
                    MaiText(
                        text = item.outputPreview,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else if (item.outputPreview.isNotBlank()) {
            MaiText(
                text = item.outputPreview,
                role = MaiTextRole.Body,
                tone = MaiTextTone.Secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (metaLine.isNotBlank()) {
            MaiText(
                text = metaLine,
                role = MaiTextRole.Caption,
                tone = if (selected) MaiTextTone.AccentText else MaiTextTone.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
