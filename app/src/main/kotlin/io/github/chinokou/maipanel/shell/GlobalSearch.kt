package io.github.chinokou.maipanel.shell

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.navigation.BottomSheetAppearance
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.LocalBottomSheetAppearance
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.navigation.search.GlobalSearchSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * 全局搜索的点击行为（docs/ARCHITECTURE.md §10.1）。
 */
internal sealed interface GlobalSearchAction {
    data class Navigate(
        val destination: Destination,
    ) : GlobalSearchAction

    data class SwitchProfile(
        val profileId: ProfileId,
    ) : GlobalSearchAction
}

/**
 * 全局搜索的候选条目（docs/ARCHITECTURE.md §10.2）。
 *
 * 收录已装配应用模块、设置及可插拔 [GlobalSearchSource]、以及当前保存的实例档案。
 */
internal data class GlobalSearchCandidate(
    val id: String,
    val title: String,
    val subtitle: String,
    val groupLabel: String,
    val icon: MaiIconRef,
    val keywords: List<String>,
    val action: GlobalSearchAction,
)

internal fun moduleSearchCandidates(
    modules: List<ModuleDescriptor>,
    resources: Resources,
): List<GlobalSearchCandidate> {
    val group: String = resources.getString(R.string.shell_search_group_apps)
    return modules.map { module ->
        val keywords: List<String> =
            if (module.keywords != 0) resources.getStringArray(module.keywords).toList() else emptyList()
        GlobalSearchCandidate(
            id = "module:${module.id}",
            title = resources.getString(module.title),
            subtitle = resources.getString(module.shortTitle),
            groupLabel = group,
            icon = module.icon,
            keywords = keywords,
            action = GlobalSearchAction.Navigate(module.entry),
        )
    }
}

internal fun sourceSearchCandidates(
    sources: Collection<GlobalSearchSource>,
    resources: Resources,
): List<GlobalSearchCandidate> {
    val defaultGroup: String = resources.getString(R.string.shell_search_group_settings)
    return sources.map { source ->
        val keywords: List<String> =
            if (source.keywordsRes != 0) resources.getStringArray(source.keywordsRes).toList() else emptyList()
        val subtitle: String =
            if (source.subtitleRes != 0) resources.getString(source.subtitleRes) else defaultGroup
        val groupLabel: String =
            if (source.groupLabelRes != 0) resources.getString(source.groupLabelRes) else defaultGroup
        GlobalSearchCandidate(
            id = "source:${source.id}",
            title = resources.getString(source.titleRes),
            subtitle = subtitle,
            groupLabel = groupLabel,
            icon = source.icon,
            keywords = keywords,
            action = GlobalSearchAction.Navigate(source.destination),
        )
    }
}

internal fun profileSearchCandidates(
    profiles: List<BackendProfile>,
    currentProfileId: ProfileId?,
    resources: Resources,
): List<GlobalSearchCandidate> {
    val group: String = resources.getString(R.string.shell_search_group_profiles)
    val switchSubtitle: String = resources.getString(R.string.shell_search_profile_switch)
    val currentSubtitle: String = resources.getString(R.string.shell_search_profile_current)
    return profiles.map { profile ->
        val isCurrent: Boolean = profile.id == currentProfileId
        val address: String = "${profile.endpoint.scheme.name.lowercase()}://${profile.endpoint.host}:${profile.endpoint.port}"
        val action: GlobalSearchAction =
            if (isCurrent) {
                GlobalSearchAction.Navigate(ConnectionDestination.ProfileEditor(profile.id.value))
            } else {
                GlobalSearchAction.SwitchProfile(profile.id)
            }
        GlobalSearchCandidate(
            id = "profile:${profile.id.value}",
            title = profile.displayName,
            subtitle = "${if (isCurrent) currentSubtitle else switchSubtitle} · $address",
            groupLabel = group,
            icon = MaiIcons.Domain.server,
            keywords = listOf(profile.displayName, profile.endpoint.host, profile.id.value),
            action = action,
        )
    }
}

internal fun filterSearchCandidates(
    candidates: List<GlobalSearchCandidate>,
    query: String,
): List<GlobalSearchCandidate> {
    val trimmed: String = query.trim()
    if (trimmed.isEmpty()) return candidates
    return candidates.filter { candidate ->
        candidate.title.contains(trimmed, ignoreCase = true) ||
            candidate.subtitle.contains(trimmed, ignoreCase = true) ||
            candidate.groupLabel.contains(trimmed, ignoreCase = true) ||
            candidate.keywords.any { keyword -> keyword.contains(trimmed, ignoreCase = true) }
    }
}

/** 全局搜索覆盖层：汇聚应用模块、核心设置快捷入口与实例档案切换。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlobalSearchOverlay(
    modules: List<ModuleDescriptor>,
    dispatchers: AppDispatchers,
    onDismiss: () -> Unit,
    onSelect: (Destination) -> Unit,
    searchSources: Set<GlobalSearchSource> = emptySet(),
    profiles: List<BackendProfile> = emptyList(),
    currentProfileId: ProfileId? = null,
    onSwitchProfile: (ProfileId) -> Unit = {},
) {
    val resources: Resources = LocalResources.current
    val candidates: List<GlobalSearchCandidate> =
        remember(modules, searchSources, profiles, currentProfileId, resources) {
            moduleSearchCandidates(modules = modules, resources = resources) +
                sourceSearchCandidates(sources = searchSources, resources = resources) +
                profileSearchCandidates(profiles = profiles, currentProfileId = currentProfileId, resources = resources)
        }
    var query: String by rememberSaveable { mutableStateOf("") }
    var results: List<GlobalSearchCandidate> by remember(candidates) { mutableStateOf(candidates) }
    LaunchedEffect(query, candidates) {
        val currentQuery: String = query
        if (currentQuery.isBlank()) {
            results = candidates
            return@LaunchedEffect
        }
        delay(SEARCH_DEBOUNCE_MILLIS)
        results =
            withContext(dispatchers.default) {
                filterSearchCandidates(candidates = candidates, query = currentQuery)
            }
    }

    val appearance: BottomSheetAppearance? = LocalBottomSheetAppearance.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        shape = appearance?.shape ?: BottomSheetDefaults.ExpandedShape,
        containerColor = appearance?.containerColor ?: BottomSheetDefaults.ContainerColor,
        scrimColor = appearance?.scrimColor ?: BottomSheetDefaults.ScrimColor,
        dragHandle = appearance?.dragHandle,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(top = MaiSpacing.field),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    MaiTextField(
                        value = query,
                        onValueChange = { updated: String -> query = updated },
                        label = stringResource(R.string.shell_search_hint),
                        placeholder = stringResource(R.string.shell_search_hint),
                    )
                }
                MaiIconButton(
                    icon = MaiIcons.Navigation.close,
                    contentDescription = stringResource(R.string.shell_search_close),
                    onClick = onDismiss,
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
            }
            if (results.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MaiEmptyState(
                        title = stringResource(R.string.shell_search_empty),
                        description = stringResource(R.string.shell_search_empty_desc),
                        icon = MaiIcons.Action.search,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    items(items = results, key = { candidate -> candidate.id }) { candidate ->
                        MaiCard(modifier = Modifier.fillMaxWidth()) {
                            MaiListRow(
                                title = candidate.title,
                                subtitle = candidate.subtitle,
                                leading = {
                                    MaiIcon(
                                        ref = candidate.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                    )
                                },
                                trailing = {
                                    MaiTag(
                                        text = candidate.groupLabel,
                                        tone = MaiTagTone.Neutral,
                                    )
                                },
                                onClick = {
                                    onDismiss()
                                    when (val action = candidate.action) {
                                        is GlobalSearchAction.Navigate -> onSelect(action.destination)
                                        is GlobalSearchAction.SwitchProfile -> onSwitchProfile(action.profileId)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val SEARCH_DEBOUNCE_MILLIS: Long = 160L
