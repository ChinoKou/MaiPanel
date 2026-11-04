package io.github.chinokou.maipanel.feature.expert.ui.catalog

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.expert.R
import io.github.chinokou.maipanel.feature.expert.domain.EndpointCatalogEntry
import io.github.chinokou.maipanel.feature.expert.domain.EndpointDomainGroup
import io.github.chinokou.maipanel.feature.expert.domain.EndpointStatus
import io.github.chinokou.maipanel.feature.expert.domain.catalogEntries
import io.github.chinokou.maipanel.feature.expert.domain.domainGroups
import io.github.chinokou.maipanel.feature.expert.domain.filterCatalogEntries
import io.github.chinokou.maipanel.feature.expert.ui.ExpertTestTags

/**
 * 端点目录（docs/ARCHITECTURE.md §7.4 第 2 条、§11.2 的 Collection 模板）。
 *
 * 列出生成的全部端点，按领域分组，可按方法与路径搜索；每个端点显示处置状态，Websocket 端点标注为
 * 后续阶段且不可打开。
 *
 * @param onOpenEndpoint 打开请求编辑器。
 * @param modifier 修饰符。
 */
@Composable
internal fun EndpointCatalogScreen(
    onOpenEndpoint: (EndpointCatalogEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query: String by rememberSaveable { mutableStateOf("") }
    val entries: List<EndpointCatalogEntry> = remember { catalogEntries() }
    val filtered: List<EndpointCatalogEntry> = remember(entries, query) { filterCatalogEntries(entries = entries, query = query) }
    val groups: List<EndpointDomainGroup> = remember(filtered) { domainGroups(filtered) }
    MaiCollectionTemplate(
        title = stringResource(R.string.expert_catalog_title),
        modifier = modifier,
        filterBar = {
            CatalogSearchField(query = query, onQueryChange = { value -> query = value })
        },
        items = {
            catalogGroups(groups = groups, onOpenEndpoint = onOpenEndpoint)
            if (groups.isEmpty()) {
                item(key = "expert-catalog-empty") {
                    MaiEmptyState(
                        title = stringResource(R.string.expert_catalog_empty_title),
                        description = stringResource(R.string.expert_catalog_empty_description),
                        actionLabel = stringResource(R.string.expert_catalog_empty_action),
                        onAction = { query = "" },
                    )
                }
            }
        },
    )
}

/**
 * 工作区左栏的端点列表：搜索框固定在上方，分组与条目在同一个列表里滚动。
 *
 * @param onOpenEndpoint 打开请求编辑器。
 * @param modifier 修饰符。
 */
@Composable
internal fun EndpointCatalogPane(
    onOpenEndpoint: (EndpointCatalogEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query: String by rememberSaveable { mutableStateOf("") }
    val entries: List<EndpointCatalogEntry> = remember { catalogEntries() }
    val filtered: List<EndpointCatalogEntry> = remember(entries, query) { filterCatalogEntries(entries = entries, query = query) }
    val groups: List<EndpointDomainGroup> = remember(filtered) { domainGroups(filtered) }
    Column(modifier = modifier.fillMaxSize()) {
        CatalogSearchField(
            query = query,
            onQueryChange = { value -> query = value },
            modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            catalogGroups(groups = groups, onOpenEndpoint = onOpenEndpoint)
        }
    }
}

/** 分组标题与条目的列表项；目录页与工作区左栏共用。 */
private fun LazyListScope.catalogGroups(
    groups: List<EndpointDomainGroup>,
    onOpenEndpoint: (EndpointCatalogEntry) -> Unit,
) {
    groups.forEach { group ->
        item(key = "expert-domain-${group.domain.name}") {
            MaiText(
                text = stringResource(group.domain.titleRes()),
                role = MaiTextRole.Subtitle,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = MaiSpacing.field, bottom = MaiSpacing.inline)
                        .testTag(ExpertTestTags.domainHeader(group.domain)),
            )
        }
        items(items = group.entries, key = { entry -> entry.title }) { entry ->
            CatalogRow(entry = entry, onOpen = { onOpenEndpoint(entry) })
        }
    }
}

/** 目录中的一行：方法与路径、处置状态；不可打开的端点没有点击入口。 */
@Composable
private fun CatalogRow(
    entry: EndpointCatalogEntry,
    onOpen: () -> Unit,
) {
    MaiListRow(
        title = entry.title,
        subtitle = stringResource(entry.status.labelRes()),
        onClick = if (entry.openable) onOpen else null,
        trailing = {
            if (!entry.openable) {
                MaiStatusPill(
                    text = stringResource(R.string.expert_catalog_websocket_later),
                    status = MaiStatus.Neutral,
                )
            }
        },
        modifier = Modifier.testTag(ExpertTestTags.catalogRow(entry)),
    )
}

@Composable
private fun CatalogSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiTextField(
        value = query,
        onValueChange = onQueryChange,
        label = stringResource(R.string.expert_catalog_search_label),
        modifier = modifier.fillMaxWidth().testTag(ExpertTestTags.CATALOG_SEARCH),
    )
}

/** 领域的中文或英文名称。 */
@StringRes
internal fun EndpointDomain.titleRes(): Int =
    when (this) {
        EndpointDomain.AssetsStatisticsPage -> R.string.expert_domain_assets_statistics_page
        EndpointDomain.Auth -> R.string.expert_domain_auth
        EndpointDomain.AvatarEmoji -> R.string.expert_domain_avatar_emoji
        EndpointDomain.Chat -> R.string.expert_domain_chat
        EndpointDomain.Computer -> R.string.expert_domain_computer
        EndpointDomain.Config -> R.string.expert_domain_config
        EndpointDomain.Corpus -> R.string.expert_domain_corpus
        EndpointDomain.DataTransfer -> R.string.expert_domain_data_transfer
        EndpointDomain.DesktopPet -> R.string.expert_domain_desktop_pet
        EndpointDomain.Files -> R.string.expert_domain_files
        EndpointDomain.Memory -> R.string.expert_domain_memory
        EndpointDomain.Models -> R.string.expert_domain_models
        EndpointDomain.Reasoning -> R.string.expert_domain_reasoning
        EndpointDomain.Statistics -> R.string.expert_domain_statistics
        EndpointDomain.System -> R.string.expert_domain_system
        EndpointDomain.Websocket -> R.string.expert_domain_websocket
    }

/** 处置状态的名称。 */
@StringRes
private fun EndpointStatus.labelRes(): Int =
    when (this) {
        EndpointStatus.Typed -> R.string.expert_status_typed
        EndpointStatus.Raw -> R.string.expert_status_raw
        EndpointStatus.Alias -> R.string.expert_status_alias
        EndpointStatus.Pending -> R.string.expert_status_pending
    }
