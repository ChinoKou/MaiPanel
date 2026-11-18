package io.github.chinokou.maipanel.core.navigation.module

import androidx.compose.runtime.Composable
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.destination

public class PanelApplication(
    public val descriptor: ModuleDescriptor,
    public val installer: EntryInstaller,
)

/**
 * 声明独立功能应用及其根页面安装逻辑（docs/ARCHITECTURE.md §10.2、§10.3）。
 *
 * 当应用已挂载为顶层目的地（[MaiNavigator.isTopLevel] 为 `true`）时，向内容传入 `null` 隐藏根级返回按钮；
 * 未挂载时传入 `navigator::goBack`。
 */
public inline fun <reified Page : Destination> panelApplication(
    descriptor: ModuleDescriptor,
    crossinline content: @Composable (onBack: (() -> Unit)?) -> Unit,
): PanelApplication {
    require(descriptor.entry is Page)
    return PanelApplication(
        descriptor,
        EntryInstaller { scope ->
            scope.destination<Page> {
                val navigator: MaiNavigator = LocalMaiNavigator.current
                val onBack: (() -> Unit)? =
                    if (navigator.isTopLevel(descriptor.entry)) {
                        null
                    } else {
                        navigator::goBack
                    }
                content(onBack)
            }
        },
    )
}
