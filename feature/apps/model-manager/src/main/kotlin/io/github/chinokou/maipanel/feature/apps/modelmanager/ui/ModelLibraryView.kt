package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiFoldCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusDot
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.maiHighlightBorder
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.modelmanager.ConfigTestTags
import io.github.chinokou.maipanel.feature.apps.modelmanager.R
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_SEARCH_TASK
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WebServiceSummary
import java.util.Locale

/** 二级管理页（按厂商折叠展示模型，以及联网搜索服务）的回调集合。 */
internal data class ModelLibraryCallbacks(
    val onToggleProvider: (String) -> Unit,
    val onToggleInvalidProviderModels: () -> Unit,
    val onToggleWebSection: () -> Unit,
    val onOpenProvider: (String?) -> Unit,
    val onTestProvider: (String) -> Unit,
    val onDeleteProvider: (String) -> Unit,
    val onOpenWebService: (String?) -> Unit,
    val onOpenWebPreviewEditor: () -> Unit,
    val onDeleteWebService: (String) -> Unit,
    val onOpenModel: (String?, String?) -> Unit,
    val onTestModel: (String) -> Unit,
    val onOpenModelTestDetail: (String) -> Unit,
    val onDeleteModel: (String) -> Unit,
    val onSearch: (String) -> Unit,
    val onTypeFilter: (String?) -> Unit,
    val onClearFilters: () -> Unit,
    val onBatchDelete: (Set<String>) -> Unit,
)

/**
 * 二级管理页：以厂商为单位的折叠可展开卡片加上底部联网搜索服务卡片。
 *
 * 顶部保留单行新增提供商、批量选择与搜索开关；添加模型入口跟随各个提供商展开区；
 * 展开后的每个模型与联网服务均放置在独立下沉子卡片内，并通过边缘高亮与脉冲动画指示未保存变动或连接测试状态。
 */
@Composable
internal fun ModelLibraryView(
    state: ModelConfigUiState,
    wide: Boolean,
    selection: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    callbacks: ModelLibraryCallbacks,
    modifier: Modifier = Modifier,
) {
    var searchExpanded: Boolean by rememberSaveable { mutableStateOf(false) }
    var batchSelectMode: Boolean by rememberSaveable { mutableStateOf(false) }

    val searchQuery: String = state.modelSearch.trim().lowercase(Locale.ROOT)
    val filteringActive: Boolean = searchQuery.isNotEmpty() || state.modelTypeFilter != null
    val providerNames: Set<String> = state.providers.map { provider -> provider.name }.toSet()

    val filteredModels: List<ModelUi> =
        state.allModels
            .filter { model -> state.modelTypeFilter == null || model.modelType == state.modelTypeFilter }
            .filter { model ->
                searchQuery.isEmpty() ||
                    "${model.name} ${model.modelIdentifier} ${model.providerName}".lowercase(Locale.ROOT).contains(searchQuery)
            }
    val modelsByProvider: Map<String, List<ModelUi>> = filteredModels.groupBy { model -> model.providerName }
    val orphanModels: List<ModelUi> = filteredModels.filter { model -> model.providerName !in providerNames }
    val visibleModelNames: Set<String> = filteredModels.map { model -> model.name }.toSet()
    val effectiveSelection: Set<String> = selection.intersect(visibleModelNames)
    val allVisibleSelected: Boolean =
        visibleModelNames.isNotEmpty() && effectiveSelection.size == visibleModelNames.size

    LaunchedEffect(visibleModelNames) {
        if (batchSelectMode && visibleModelNames.isEmpty()) {
            batchSelectMode = false
        }
    }

    val displayedProviders: List<ProviderUi> =
        if (filteringActive) {
            state.providers.filter { provider -> !modelsByProvider[provider.name].isNullOrEmpty() }
        } else {
            state.providers
        }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.page)
                    .padding(top = MaiSpacing.field, bottom = MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            LibraryToolbar(
                hasProviders = state.providers.isNotEmpty(),
                hasModels = state.allModels.isNotEmpty(),
                searchVisible = searchExpanded || filteringActive,
                batchSelectMode = batchSelectMode,
                allSelected = allVisibleSelected,
                selectedCount = effectiveSelection.size,
                hasVisibleModels = visibleModelNames.isNotEmpty(),
                onToggleAllSelection = {
                    onSelectionChange(if (allVisibleSelected) emptySet() else visibleModelNames)
                },
                onDeleteSelected = { callbacks.onBatchDelete(effectiveSelection) },
                onToggleSearch = {
                    if (searchExpanded && filteringActive) {
                        callbacks.onClearFilters()
                    }
                    searchExpanded = !searchExpanded
                },
                onToggleBatchMode = {
                    batchSelectMode = !batchSelectMode
                    if (!batchSelectMode) {
                        onSelectionChange(emptySet())
                    }
                },
                onOpenProvider = callbacks.onOpenProvider,
            )

            AnimatedVisibility(
                visible = searchExpanded || filteringActive,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                LibrarySearchPanel(
                    searchText = state.modelSearch,
                    selectedType = state.modelTypeFilter,
                    onSearchChange = callbacks.onSearch,
                    onTypeChange = callbacks.onTypeFilter,
                )
            }
        }

        if (wide) {
            Row(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = MaiSpacing.page),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.section),
            ) {
                Column(
                    modifier =
                        Modifier
                            .weight(WIDE_CONTENT_WEIGHT)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = MaiSpacing.field),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    ProviderCardsColumn(
                        providers = displayedProviders,
                        state = state,
                        filteringActive = filteringActive,
                        modelsByProvider = modelsByProvider,
                        orphanModels = orphanModels,
                        batchSelectMode = batchSelectMode,
                        selection = effectiveSelection,
                        onSelectionChange = onSelectionChange,
                        callbacks = callbacks,
                    )
                }
                Column(
                    modifier =
                        Modifier
                            .weight(WIDE_SIDEBAR_WEIGHT)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = MaiSpacing.field),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    WebServicesFoldCard(
                        state = state,
                        expanded = state.webSectionExpanded,
                        onToggle = callbacks.onToggleWebSection,
                        callbacks = callbacks,
                    )
                }
            }
        } else {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = MaiSpacing.page)
                        .padding(bottom = MaiSpacing.field),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                ProviderCardsColumn(
                    providers = displayedProviders,
                    state = state,
                    filteringActive = filteringActive,
                    modelsByProvider = modelsByProvider,
                    orphanModels = orphanModels,
                    batchSelectMode = batchSelectMode,
                    selection = effectiveSelection,
                    onSelectionChange = onSelectionChange,
                    callbacks = callbacks,
                )

                WebServicesFoldCard(
                    state = state,
                    expanded = state.webSectionExpanded,
                    onToggle = callbacks.onToggleWebSection,
                    callbacks = callbacks,
                )
            }
        }
    }
}

@Composable
private fun LibraryToolbar(
    hasProviders: Boolean,
    hasModels: Boolean,
    searchVisible: Boolean,
    batchSelectMode: Boolean,
    allSelected: Boolean,
    selectedCount: Int,
    hasVisibleModels: Boolean,
    onToggleAllSelection: () -> Unit,
    onDeleteSelected: () -> Unit,
    onToggleSearch: () -> Unit,
    onToggleBatchMode: () -> Unit,
    onOpenProvider: (String?) -> Unit,
) {
    val motionShort: Int = MaiMotion.short
    AnimatedContent(
        targetState = batchSelectMode,
        transitionSpec = {
            fadeIn(tween(durationMillis = motionShort)) togetherWith
                fadeOut(tween(durationMillis = motionShort))
        },
        label = "libraryToolbarMode",
    ) { inBatchMode ->
        if (inBatchMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                if (hasVisibleModels) {
                    Row(
                        modifier =
                            Modifier
                                .clip(MaiShape.field)
                                .clickable(role = Role.Checkbox, onClick = onToggleAllSelection)
                                .padding(horizontal = MaiSpacing.inline / 2, vertical = MaiSpacing.inline / 2),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiCheckbox(
                            checked = allSelected,
                            indeterminate = !allSelected && selectedCount > 0,
                            onCheckedChange = { onToggleAllSelection() },
                            contentDescription =
                                stringResource(
                                    if (allSelected) {
                                        R.string.config_model_batch_clear_selection
                                    } else {
                                        R.string.config_model_batch_select_all
                                    },
                                ),
                        )
                        MaiText(
                            text =
                                stringResource(
                                    if (allSelected) {
                                        R.string.config_model_batch_clear_selection
                                    } else {
                                        R.string.config_model_batch_select_all
                                    },
                                ),
                            role = MaiTextRole.Label,
                            maxLines = 1,
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (selectedCount > 0) {
                    MaiButton(
                        text = stringResource(R.string.config_model_batch_delete_short, selectedCount),
                        onClick = onDeleteSelected,
                        style = MaiButtonStyle.Danger,
                        size = MaiButtonSize.Small,
                        modifier = Modifier.testTag(ConfigTestTags.MODEL_BATCH_DELETE),
                    )
                }

                MaiButton(
                    text = stringResource(R.string.config_model_batch_mode_exit),
                    onClick = onToggleBatchMode,
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )

                MaiCompactActionButton(
                    icon = if (searchVisible) MaiIcons.Navigation.close else MaiIcons.Action.search,
                    contentDescription = stringResource(R.string.config_model_search_toggle),
                    onClick = onToggleSearch,
                    tint = if (searchVisible) MaiColor.accentText else MaiColor.contentSecondary,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiButton(
                    text = stringResource(R.string.config_model_provider_add),
                    onClick = { onOpenProvider(null) },
                    style = if (hasProviders) MaiButtonStyle.Secondary else MaiButtonStyle.Primary,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.Action.add,
                    modifier = Modifier.testTag(ConfigTestTags.MODEL_PROVIDER_ADD),
                )

                Spacer(modifier = Modifier.weight(1f))

                if (hasModels) {
                    MaiButton(
                        text = stringResource(R.string.config_model_batch_mode_enter),
                        onClick = onToggleBatchMode,
                        style = MaiButtonStyle.Text,
                        size = MaiButtonSize.Small,
                    )
                    MaiCompactActionButton(
                        icon = if (searchVisible) MaiIcons.Navigation.close else MaiIcons.Action.search,
                        contentDescription = stringResource(R.string.config_model_search_toggle),
                        onClick = onToggleSearch,
                        tint = if (searchVisible) MaiColor.accentText else MaiColor.contentSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun LibrarySearchPanel(
    searchText: String,
    selectedType: String?,
    onSearchChange: (String) -> Unit,
    onTypeChange: (String?) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        MaiTextField(
            value = searchText,
            onValueChange = onSearchChange,
            label = stringResource(R.string.config_model_search),
            modifier = Modifier.fillMaxWidth().testTag(ConfigTestTags.MODEL_SEARCH),
        )
        MaiFilterBar(
            options =
                listOf(
                    MaiFilterOption(id = ALL_TYPE_FILTER_ID, label = stringResource(R.string.config_model_type_all)),
                    MaiFilterOption(id = "llm", label = modelTypeLabel("llm")),
                    MaiFilterOption(id = "embedding", label = modelTypeLabel("embedding")),
                    MaiFilterOption(id = "image_embedding", label = modelTypeLabel("image_embedding")),
                    MaiFilterOption(id = "vlm", label = modelTypeLabel("vlm")),
                ),
            selectedId = selectedType ?: ALL_TYPE_FILTER_ID,
            onSelect = { id ->
                onTypeChange(if (id == ALL_TYPE_FILTER_ID) null else id)
            },
            contentPadding = PaddingValues(vertical = MaiSpacing.inline / 2),
        )
    }
}

@Composable
private fun ProviderCardsColumn(
    providers: List<ProviderUi>,
    state: ModelConfigUiState,
    filteringActive: Boolean,
    modelsByProvider: Map<String, List<ModelUi>>,
    orphanModels: List<ModelUi>,
    batchSelectMode: Boolean,
    selection: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    callbacks: ModelLibraryCallbacks,
) {
    when {
        state.providers.isEmpty() -> {
            MaiEmptyState(
                title = stringResource(R.string.config_model_provider_empty),
                description = stringResource(R.string.config_model_overview_card_hint),
                actionLabel = stringResource(R.string.config_model_provider_add),
                onAction = { callbacks.onOpenProvider(null) },
                icon = MaiIcons.Domain.connection,
            )
        }

        filteringActive && providers.isEmpty() && orphanModels.isEmpty() -> {
            MaiEmptyState(
                title = stringResource(R.string.config_model_search_filtered_empty),
                description = stringResource(R.string.config_model_search),
                actionLabel = stringResource(R.string.config_model_clear_filters),
                onAction = callbacks.onClearFilters,
                icon = MaiIcons.Action.search,
            )
        }

        else -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                providers.forEachIndexed { index, provider ->
                    val providerModels: List<ModelUi> = modelsByProvider[provider.name].orEmpty()
                    val expanded: Boolean = filteringActive || provider.name in state.expandedProviders
                    ProviderFoldCard(
                        provider = provider,
                        isPrimaryAddTagTarget = index == 0,
                        models = providerModels,
                        expanded = expanded,
                        dirtyProviderConfig = provider.name in state.dirtyProviderConfigs,
                        dirtyProviderChildren = provider.name in state.dirtyProviderChildren,
                        dirtyProviderRemovedModels = provider.name in state.dirtyProviderRemovedModels,
                        dirtyModels = state.dirtyModels,
                        connectionTest = state.connectionTests[provider.name],
                        batchSelectMode = batchSelectMode,
                        selection = selection,
                        onToggle = { callbacks.onToggleProvider(provider.name) },
                        onSelectionChange = onSelectionChange,
                        callbacks = callbacks,
                    )
                }

                if (orphanModels.isNotEmpty()) {
                    InvalidProviderModelsCard(
                        models = orphanModels,
                        dirtyModels = state.dirtyModels,
                        expanded = filteringActive || state.invalidProviderModelsExpanded,
                        batchSelectMode = batchSelectMode,
                        selection = selection,
                        onToggle = callbacks.onToggleInvalidProviderModels,
                        onSelectionChange = onSelectionChange,
                        callbacks = callbacks,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProviderFoldCard(
    provider: ProviderUi,
    isPrimaryAddTagTarget: Boolean,
    models: List<ModelUi>,
    expanded: Boolean,
    dirtyProviderConfig: Boolean,
    dirtyProviderChildren: Boolean,
    dirtyProviderRemovedModels: Boolean,
    dirtyModels: Set<String>,
    connectionTest: ConnectionTestUiState?,
    batchSelectMode: Boolean,
    selection: Set<String>,
    onToggle: () -> Unit,
    onSelectionChange: (Set<String>) -> Unit,
    callbacks: ModelLibraryCallbacks,
) {
    val connectionOk: Boolean? =
        when (connectionTest) {
            is ConnectionTestUiState.Result -> connectionTest.networkOk && connectionTest.apiKeyValid != false
            else -> null
        }
    val hasProviderEdgeModify: Boolean =
        dirtyProviderConfig || dirtyProviderRemovedModels || (!expanded && dirtyProviderChildren)
    val anyModelTesting: Boolean = models.any { model -> model.testState is ModelTestUiState.Running }
    val cardHighlight: MaiHighlightState =
        when {
            connectionTest is ConnectionTestUiState.Running || (!expanded && anyModelTesting) -> MaiHighlightState.Running
            hasProviderEdgeModify -> MaiHighlightState.Modified
            connectionOk == true -> MaiHighlightState.Success
            connectionOk == false -> MaiHighlightState.Error
            else -> MaiHighlightState.None
        }
    val accentColor =
        when {
            dirtyProviderConfig || dirtyProviderChildren -> MaiColor.warning
            connectionOk == false -> MaiColor.danger
            connectionOk == true -> MaiColor.success
            expanded -> MaiColor.accent
            else -> MaiColor.contentSecondary
        }
    val providerModelNames: Set<String> = models.map { model -> model.name }.toSet()
    val providerAllSelected: Boolean =
        providerModelNames.isNotEmpty() && providerModelNames.all { name -> name in selection }
    val providerSomeSelected: Boolean =
        !providerAllSelected && providerModelNames.any { name -> name in selection }
    MaiFoldCard(
        title = provider.name,
        subtitle = provider.baseUrl.takeIf { url -> url.isNotBlank() },
        expanded = expanded,
        onToggle = onToggle,
        accentColor = accentColor,
        modifier =
            Modifier
                .testTag(ConfigTestTags.MODEL_PROVIDER_PREFIX + provider.name)
                .maiHighlightBorder(cardHighlight),
        titleBadge = {
            MaiTag(
                text = provider.clientType,
                tone = MaiTagTone.Neutral,
            )
            MaiTag(
                text = models.size.toString(),
                tone = MaiTagTone.Neutral,
            )
        },
        trailing = {
            if (batchSelectMode && models.isNotEmpty()) {
                MaiCheckbox(
                    checked = providerAllSelected,
                    indeterminate = providerSomeSelected,
                    onCheckedChange = { checked ->
                        val next: Set<String> =
                            if (checked) selection + providerModelNames else selection - providerModelNames
                        onSelectionChange(next)
                    },
                    contentDescription =
                        stringResource(R.string.config_model_batch_provider_select_desc, provider.name),
                )
            } else {
                MaiCompactActionButton(
                    icon = MaiIcons.Action.test,
                    contentDescription = stringResource(R.string.config_model_test_connection),
                    onClick = { callbacks.onTestProvider(provider.name) },
                    loading = connectionTest is ConnectionTestUiState.Running,
                    tint = MaiColor.accentText,
                )
                MaiCompactActionButton(
                    icon = MaiIcons.Action.edit,
                    contentDescription = stringResource(R.string.config_model_provider_edit),
                    onClick = { callbacks.onOpenProvider(provider.name) },
                    tint = MaiColor.contentSecondary,
                )
                MaiCompactActionButton(
                    icon = MaiIcons.Action.delete,
                    contentDescription = stringResource(R.string.config_model_delete),
                    onClick = { callbacks.onDeleteProvider(provider.name) },
                    tint = MaiColor.danger,
                )
            }
        },
    ) {
        if (connectionTest != null) {
            val testHighlight: MaiHighlightState =
                when {
                    connectionTest is ConnectionTestUiState.Running -> MaiHighlightState.Running
                    connectionOk == true -> MaiHighlightState.Success
                    connectionOk == false -> MaiHighlightState.Error
                    else -> MaiHighlightState.None
                }
            MaiRecessedCard(highlight = testHighlight) {
                ConnectionTestResult(connectionTest)
            }
        }

        if (!batchSelectMode) {
            LibraryListAddButton(
                text = stringResource(R.string.config_model_model_add),
                onClick = { callbacks.onOpenModel(null, provider.name) },
                modifier = if (isPrimaryAddTagTarget) Modifier.testTag(ConfigTestTags.MODEL_ADD) else Modifier,
            )
        }
        if (models.isEmpty()) {
            MaiText(
                text = stringResource(R.string.config_model_provider_empty_models),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                models.forEach { model ->
                    val selected: Boolean = model.name in selection
                    ModelItemCard(
                        model = model,
                        dirty = model.name in dirtyModels,
                        showMissingProviderBadge = false,
                        batchSelectMode = batchSelectMode,
                        selected = selected,
                        onToggleSelect = {
                            val next: Set<String> = if (selected) selection - model.name else selection + model.name
                            onSelectionChange(next)
                        },
                        onTest = { callbacks.onTestModel(model.name) },
                        onOpenTestDetail = { callbacks.onOpenModelTestDetail(model.name) },
                        onEdit = { callbacks.onOpenModel(model.name, model.providerName) },
                        onDelete = { callbacks.onDeleteModel(model.name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun InvalidProviderModelsCard(
    models: List<ModelUi>,
    dirtyModels: Set<String>,
    expanded: Boolean,
    batchSelectMode: Boolean,
    selection: Set<String>,
    onToggle: () -> Unit,
    onSelectionChange: (Set<String>) -> Unit,
    callbacks: ModelLibraryCallbacks,
) {
    MaiFoldCard(
        title = stringResource(R.string.config_model_invalid_provider_section, models.size),
        subtitle = stringResource(R.string.config_model_invalid_provider_hint),
        expanded = expanded,
        onToggle = onToggle,
        accentColor = MaiColor.danger,
        leading = {
            MaiIconBadge(
                icon = MaiIcons.Status.warning,
                size = MaiIconBadgeSize.Medium,
                tone = MaiIconBadgeTone.Status(MaiStatus.Danger),
            )
        },
        trailing = {
            MaiStatusDot(status = MaiStatus.Danger)
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            models.forEach { model ->
                val selected: Boolean = model.name in selection
                ModelItemCard(
                    model = model,
                    dirty = model.name in dirtyModels,
                    showMissingProviderBadge = true,
                    batchSelectMode = batchSelectMode,
                    selected = selected,
                    surfaceColor = MaiColor.surfaceSunken,
                    onToggleSelect = {
                        val next: Set<String> = if (selected) selection - model.name else selection + model.name
                        onSelectionChange(next)
                    },
                    onTest = { callbacks.onTestModel(model.name) },
                    onOpenTestDetail = { callbacks.onOpenModelTestDetail(model.name) },
                    onEdit = { callbacks.onOpenModel(model.name, null) },
                    onDelete = { callbacks.onDeleteModel(model.name) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelItemCard(
    model: ModelUi,
    dirty: Boolean,
    showMissingProviderBadge: Boolean,
    batchSelectMode: Boolean,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onTest: () -> Unit,
    onOpenTestDetail: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    surfaceColor: Color = MaiColor.surfaceSunken,
) {
    val isUsed: Boolean = model.assignedTasks.isNotEmpty()
    val visionEnabled: Boolean = model.visual || model.modelType == MODEL_TYPE_VLM
    val highlight: MaiHighlightState =
        when {
            model.testState is ModelTestUiState.Running -> MaiHighlightState.Running
            dirty -> MaiHighlightState.Modified
            model.testState is ModelTestUiState.Success -> MaiHighlightState.Success
            model.testState is ModelTestUiState.Failed -> MaiHighlightState.Error
            else -> MaiHighlightState.None
        }

    MaiRecessedCard(
        highlight = highlight,
        surfaceColor = surfaceColor,
        modifier =
            if (batchSelectMode) {
                Modifier.clickable(role = Role.Checkbox, onClick = onToggleSelect)
            } else {
                Modifier
            },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                if (batchSelectMode) {
                    MaiCheckbox(
                        checked = selected,
                        onCheckedChange = { onToggleSelect() },
                        contentDescription = "${model.name} ${stringResource(R.string.config_model_selected)}",
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
                    ) {
                        MaiText(
                            text = model.name,
                            role = MaiTextRole.Body,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (model.modelIdentifier.isNotBlank() && model.modelIdentifier != model.name) {
                            MaiText(
                                text = model.modelIdentifier,
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                        ) {
                            if (showMissingProviderBadge) {
                                MaiTag(
                                    text = stringResource(R.string.config_model_missing_provider_tag, model.providerName),
                                    tone = MaiTagTone.Status(MaiStatus.Danger),
                                )
                            }
                            ModelAllocationTag(assigned = isUsed)
                            ModelVisionTag(enabled = visionEnabled)
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                        ) {
                            MaiTag(
                                text = modelTypeLabel(model.modelType),
                                icon = modelTypeIcon(model.modelType),
                            )
                            ModelPriceTag(
                                priceIn = model.priceIn,
                                priceOut = model.priceOut,
                            )
                        }
                    }
                }

                if (!batchSelectMode) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(MODEL_ACTION_VERTICAL_GAP),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MaiCompactActionButton(
                            icon = MaiIcons.Action.test,
                            contentDescription = stringResource(R.string.config_model_test),
                            onClick = onTest,
                            loading = model.testState is ModelTestUiState.Running,
                            tint = MaiColor.accentText,
                        )
                        MaiCompactActionButton(
                            icon = MaiIcons.Action.edit,
                            contentDescription = stringResource(R.string.config_model_model_edit),
                            onClick = onEdit,
                            tint = MaiColor.contentSecondary,
                        )
                        MaiCompactActionButton(
                            icon = MaiIcons.Action.delete,
                            contentDescription = stringResource(R.string.config_model_delete),
                            onClick = onDelete,
                            tint = MaiColor.danger,
                        )
                    }
                }
            }

            model.testState?.let { testState ->
                MaiDivider(engraved = false)
                ModelTestSummaryRow(
                    testState = testState,
                    onOpenDetail = onOpenTestDetail,
                )
            }
        }
    }
}

@Composable
private fun ModelTestSummaryRow(
    testState: ModelTestUiState,
    onOpenDetail: () -> Unit,
) {
    when (testState) {
        ModelTestUiState.Running -> {
            MaiText(
                text = stringResource(R.string.config_model_test_running),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.ScreenContent,
            )
        }

        is ModelTestUiState.Success -> {
            val summaryText: String =
                buildString {
                    append(stringResource(R.string.config_model_test_pass))
                    testState.latencyMillis?.let { latency ->
                        append(" · ${latency.toInt()} ms")
                    }
                    if (testState.visualTested) {
                        append(" · ")
                        append(stringResource(R.string.config_model_test_visual))
                    }
                    if (testState.toolCalls.isNotEmpty()) {
                        append(" · ")
                        append(testState.toolCalls.joinToString(separator = ", "))
                    }
                }
            Column(
                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpenDetail),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
            ) {
                MaiText(
                    text = summaryText,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.SuccessText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                MaiText(
                    text = stringResource(R.string.config_model_test_detail_hint),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.ScreenSecondary,
                )
            }
        }

        is ModelTestUiState.Failed -> {
            Column(
                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpenDetail),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
            ) {
                MaiText(
                    text = "${stringResource(R.string.config_model_test_fail)}：${testState.detail}",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.DangerText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                MaiText(
                    text = stringResource(R.string.config_model_test_detail_hint),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.ScreenSecondary,
                )
            }
        }
    }
}

@Composable
private fun WebServicesFoldCard(
    state: ModelConfigUiState,
    expanded: Boolean,
    onToggle: () -> Unit,
    callbacks: ModelLibraryCallbacks,
) {
    val assignedServices: Set<String> =
        state.tasks
            .firstOrNull { task -> task.name == WEB_SEARCH_TASK }
            ?.modelNames
            .orEmpty()
            .toSet()
    val hasAnyWebChange: Boolean = state.dirtyWebSectionMeta || state.dirtyWebServices.isNotEmpty()
    val webCardHighlight: MaiHighlightState =
        if (state.dirtyWebSectionMeta || (!expanded && hasAnyWebChange)) {
            MaiHighlightState.Modified
        } else {
            MaiHighlightState.None
        }

    MaiFoldCard(
        title = stringResource(R.string.config_model_web_services),
        subtitle = stringResource(R.string.config_model_web_preview_label, state.webPreviewChars),
        expanded = expanded,
        onToggle = onToggle,
        accentColor =
            when {
                hasAnyWebChange -> MaiColor.warning
                expanded -> MaiColor.accent
                else -> MaiColor.contentSecondary
            },
        modifier =
            Modifier
                .testTag(ConfigTestTags.MODEL_WEB_SECTION)
                .maiHighlightBorder(webCardHighlight),
        titleBadge = {
            MaiTag(
                text = state.webServices.size.toString(),
                tone = MaiTagTone.Neutral,
            )
        },
    ) {
        LibraryListAddButton(
            text = stringResource(R.string.config_model_web_add),
            onClick = { callbacks.onOpenWebService(null) },
            modifier = Modifier.testTag(ConfigTestTags.MODEL_WEB_SERVICE_ADD),
        )

        WebPreviewLimitRow(
            previewChars = state.webPreviewChars,
            modified = state.dirtyWebSectionMeta,
            onEdit = callbacks.onOpenWebPreviewEditor,
        )

        if (state.webServices.isEmpty()) {
            MaiText(
                text = stringResource(R.string.config_model_web_empty),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                state.webServices.forEach { service ->
                    WebServiceSubCard(
                        service = service,
                        assigned = service.name in assignedServices,
                        dirty = service.name in state.dirtyWebServices,
                        onEdit = { callbacks.onOpenWebService(service.name) },
                        onDelete = { callbacks.onDeleteWebService(service.name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WebPreviewLimitRow(
    previewChars: Int,
    modified: Boolean,
    onEdit: () -> Unit,
) {
    MaiRecessedCard(
        highlight = if (modified) MaiHighlightState.Modified else MaiHighlightState.None,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
            ) {
                MaiText(
                    text = stringResource(R.string.config_model_web_preview_title),
                    role = MaiTextRole.Body,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                MaiText(
                    text = stringResource(R.string.config_model_web_preview_value, previewChars),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
            MaiCompactActionButton(
                icon = MaiIcons.Action.edit,
                contentDescription = stringResource(R.string.config_model_web_preview_edit),
                onClick = onEdit,
                tint = MaiColor.contentSecondary,
                modifier = Modifier.testTag(ConfigTestTags.MODEL_WEB_PREVIEW_EDIT),
            )
        }
    }
}

@Composable
private fun WebServiceSubCard(
    service: WebServiceSummary,
    assigned: Boolean,
    dirty: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    MaiRecessedCard(
        highlight = if (dirty) MaiHighlightState.Modified else MaiHighlightState.None,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 3),
            ) {
                MaiText(
                    text = service.name,
                    role = MaiTextRole.Body,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val inUseText: String = stringResource(R.string.config_model_web_in_use)
                val endpoint: String = service.baseUrl.ifBlank { service.serverRef }
                val formattedTimeout: String =
                    if (service.timeoutSeconds % 1.0 == 0.0) {
                        "${service.timeoutSeconds.toInt()}s"
                    } else {
                        "${service.timeoutSeconds}s"
                    }
                val summaryLine: String =
                    buildList {
                        if (assigned) {
                            add(inUseText)
                        }
                        add(webAdapterLabel(service.adapter))
                        if (endpoint.isNotBlank()) {
                            add(endpoint)
                        }
                        add(formattedTimeout)
                    }.joinToString(separator = " · ")
                MaiText(
                    text = summaryLine,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(MODEL_ACTION_VERTICAL_GAP),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MaiCompactActionButton(
                    icon = MaiIcons.Action.edit,
                    contentDescription = stringResource(R.string.config_model_web_edit),
                    enabled = !assigned,
                    onClick = onEdit,
                    tint = MaiColor.contentSecondary,
                )
                MaiCompactActionButton(
                    icon = MaiIcons.Action.delete,
                    contentDescription = stringResource(R.string.config_model_web_delete),
                    onClick = onDelete,
                    tint = MaiColor.danger,
                )
            }
        }
    }
}

private const val ALL_TYPE_FILTER_ID: String = "__all_types__"
private const val MODEL_TYPE_VLM: String = "vlm"
private const val WIDE_SIDEBAR_WEIGHT: Float = 0.36f
private const val WIDE_CONTENT_WEIGHT: Float = 0.64f
private val MODEL_ACTION_VERTICAL_GAP: Dp = 6.dp
