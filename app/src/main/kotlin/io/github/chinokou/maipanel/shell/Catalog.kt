package io.github.chinokou.maipanel.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.AreaDescriptor
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.navigation.titleRes
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import java.text.Collator

/** 一个分组下的能力区域，顺序已按本地化标题排好。 */
internal data class AreaGroupAreas(
    val group: AreaGroup,
    val areas: List<AreaDescriptor>,
)

/**
 * 按分组固定顺序与组内本地化标题排序（docs/ARCHITECTURE.md §10.2）。
 *
 * @param areas 全部区域描述。
 * @param titleOf 取区域本地化标题。
 */
internal fun orderedAreaGroups(
    areas: List<AreaDescriptor>,
    titleOf: (AreaDescriptor) -> String,
): List<AreaGroupAreas> {
    val collator: Collator = Collator.getInstance()
    return AreaGroup.entries.mapNotNull { group ->
        val groupAreas: List<AreaDescriptor> = areas.filter { area -> area.group == group }
        if (groupAreas.isEmpty()) {
            null
        } else {
            AreaGroupAreas(
                group = group,
                areas = groupAreas.sortedWith(compareBy(collator) { area -> titleOf(area) }),
            )
        }
    }
}

/**
 * 功能目录页面（docs/ARCHITECTURE.md §10.2）。
 *
 * 区域按分组列出，组内按本地化标题排序；没有能力区域时显示空状态，并把主要操作指向设置页的
 * 实例管理。区域条目经 `MaiNavigator.navigate` 进入当前顶层的 back stack。
 */
@Composable
internal fun CatalogPage(
    areas: List<AreaDescriptor>,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val navigator: MaiNavigator = LocalMaiNavigator.current
    val groups: List<AreaGroupAreas> =
        orderedAreaGroups(areas = areas) { area -> resources.getString(area.title) }
    MaiCollectionTemplate(
        title = stringResource(R.string.shell_catalog_title),
        modifier = modifier,
        items = {
            if (groups.isEmpty()) {
                item(key = "catalog-empty") {
                    MaiEmptyState(
                        title = stringResource(R.string.shell_catalog_empty_title),
                        description = stringResource(R.string.shell_catalog_empty_message),
                        actionLabel = stringResource(R.string.shell_catalog_empty_action),
                        onAction = { navigator.select(Settings) },
                    )
                }
            } else {
                groups.forEach { group ->
                    item(key = "catalog-group-${group.group.name}") {
                        Column(modifier = Modifier.fillMaxWidth().padding(top = MaiSpacing.field)) {
                            MaiText(
                                text = stringResource(group.group.titleRes),
                                role = MaiTextRole.Subtitle,
                                modifier =
                                    Modifier
                                        .padding(horizontal = MaiSpacing.page)
                                        .semantics { heading() },
                            )
                            group.areas.forEach { area ->
                                MaiListRow(
                                    title = stringResource(area.title),
                                    leading = { MaiIcon(imageVector = area.icon, contentDescription = null) },
                                    onClick = { navigator.navigate(area.entry) },
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}
