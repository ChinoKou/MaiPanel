package io.github.chinokou.maipanel.feature.panel.home.ui.home

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.homeModuleCapacity
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.ui.HomeTestTags
import io.github.chinokou.maipanel.feature.panel.home.ui.catalog.toDomain
import kotlin.math.min

/**
 * 首页的固定抽屉卡（docs/ARCHITECTURE.md §10.2）。
 *
 * 卡片内部去除嵌套外框，改以带领域色的 `MaiIconBadge` 与紧凑标签呈现快捷应用格；
 * 总格数不足单行最大列数时按实际格数等宽排布，避免右侧出现空白列。
 */
@Composable
internal fun HomeDrawerCard(
    modules: List<ModuleDescriptor>,
    columns: Int,
    onOpenModule: (Destination) -> Unit,
    onOpenCatalog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    require(columns >= 1) { "抽屉卡的列数至少是 1（docs/ARCHITECTURE.md §10.2）" }
    val capacity: Int = homeModuleCapacity(columns)
    val visibleModules: List<ModuleDescriptor> = modules.take(capacity)
    val cells: List<DrawerCell> = visibleModules.map(DrawerCell::Module) + DrawerCell.More
    val rowColumns: Int = min(columns, cells.size).coerceAtLeast(1)

    MaiCard(
        modifier = modifier.fillMaxWidth().testTag(HomeTestTags.DRAWER_CARD),
        contentPadding = PaddingValues(horizontal = MaiSpacing.inline, vertical = MaiSpacing.field),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            cells.chunked(rowColumns).forEach { row: List<DrawerCell> ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    row.forEach { cell ->
                        Box(modifier = Modifier.weight(1f)) {
                            when (cell) {
                                is DrawerCell.Module -> {
                                    DrawerModuleCell(
                                        module = cell.module,
                                        onClick = { onOpenModule(cell.module.entry) },
                                    )
                                }

                                DrawerCell.More -> {
                                    DrawerMoreCell(onClick = onOpenCatalog)
                                }
                            }
                        }
                    }
                    repeat(rowColumns - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private sealed interface DrawerCell {
    data class Module(
        val module: ModuleDescriptor,
    ) : DrawerCell

    data object More : DrawerCell
}

@Composable
private fun DrawerModuleCell(
    module: ModuleDescriptor,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = MaiSize.touchTarget)
                .clip(MaiShape.field)
                .testTag(HomeTestTags.moduleCell(module.id))
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.home_action_open_module),
                    onClick = onClick,
                ).padding(vertical = MaiSpacing.inline / 2, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MaiIconBadge(
            icon = module.icon,
            size = MaiIconBadgeSize.Medium,
            tone = MaiIconBadgeTone.Domain(module.group.toDomain()),
        )
        MaiText(
            text = stringResource(module.shortTitle),
            role = MaiTextRole.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DrawerMoreCell(onClick: () -> Unit) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = MaiSize.touchTarget)
                .clip(MaiShape.field)
                .testTag(HomeTestTags.MORE_CELL)
                .combinedClickable(role = Role.Button, onClick = onClick)
                .padding(vertical = MaiSpacing.inline / 2, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MaiIconBadge(
            icon = MaiIcons.Action.more,
            size = MaiIconBadgeSize.Medium,
            tone = MaiIconBadgeTone.Neutral,
        )
        MaiText(
            text = stringResource(R.string.home_module_more),
            role = MaiTextRole.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
