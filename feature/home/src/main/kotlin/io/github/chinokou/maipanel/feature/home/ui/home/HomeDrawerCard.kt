package io.github.chinokou.maipanel.feature.home.ui.home

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.homeGridColumns
import io.github.chinokou.maipanel.core.ui.home.homeModuleCapacity
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags
import kotlin.math.roundToInt

/**
 * 首页的固定抽屉卡（docs/ARCHITECTURE.md §10.2）。
 *
 * 卡片内部用非惰性的行与列排布应用格：可见应用取容量内的前若干项，末尾是"更多"格；容量只计应用格，
 * "更多"格不计入容量，5 列时 9 个应用加"更多"正好两行。列数按卡片自身的可用宽度与字号缩放决定，卡片
 * 放在首页唯一的惰性网格里，内部不再嵌套同方向惰性容器；最后一行不足时补不可见占位格，两行等宽。
 *
 * @param modules 可见应用，按保存顺序；卡片按容量截取。
 * @param onOpenModule 打开一个应用。
 * @param onOpenCatalog 打开"全部应用"页。
 * @param modifier 修饰符。
 */
@Composable
internal fun HomeDrawerCard(
    modules: List<ModuleDescriptor>,
    onOpenModule: (Destination) -> Unit,
    onOpenCatalog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns: Int =
            homeGridColumns(
                widthDp = maxWidth.value.roundToInt(),
                fontScale = LocalDensity.current.fontScale,
            )
        val capacity: Int = homeModuleCapacity(columns)
        val visibleModules: List<ModuleDescriptor> = modules.take(capacity)
        MaiCard(
            modifier = Modifier.fillMaxWidth().testTag(HomeTestTags.DRAWER_CARD),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                visibleModules
                    .map(DrawerCell::Module)
                    .plus(DrawerCell.More)
                    .chunked(columns)
                    .forEach { row: List<DrawerCell> ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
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
                            repeat(columns - row.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
            }
        }
    }
}

/** 抽屉卡内的一个格子：一个应用或"更多"。 */
private sealed interface DrawerCell {
    /** 一个应用格子。 */
    data class Module(
        val module: ModuleDescriptor,
    ) : DrawerCell

    /** 末尾的"更多"格子。 */
    data object More : DrawerCell
}

@Composable
private fun DrawerModuleCell(
    module: ModuleDescriptor,
    onClick: () -> Unit,
) {
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(HomeTestTags.moduleCell(module.id))
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.home_action_open_module),
                    onClick = onClick,
                ),
        contentPadding = PaddingValues(vertical = MaiSpacing.inline, horizontal = MaiSpacing.inline / 2),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        ) {
            MaiIcon(ref = module.icon, contentDescription = null)
            MaiText(
                text = stringResource(module.shortTitle),
                role = MaiTextRole.Caption,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DrawerMoreCell(onClick: () -> Unit) {
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(HomeTestTags.MORE_CELL)
                .combinedClickable(role = Role.Button, onClick = onClick),
        contentPadding = PaddingValues(vertical = MaiSpacing.inline, horizontal = MaiSpacing.inline / 2),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        ) {
            MaiIcon(ref = MaiIcons.Action.more, contentDescription = null)
            MaiText(
                text = stringResource(R.string.home_module_more),
                role = MaiTextRole.Caption,
                maxLines = 1,
            )
        }
    }
}
