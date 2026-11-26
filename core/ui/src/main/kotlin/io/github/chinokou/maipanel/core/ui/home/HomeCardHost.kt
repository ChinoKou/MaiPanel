package io.github.chinokou.maipanel.core.ui.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

/**
 * 首页卡片宿主：统一外框、领域色带、标题行、动作槽、状态槽与正文（docs/ARCHITECTURE.md §11.2）。
 *
 * 提供方只给出三个内容槽；标题、图标、色带、内边距与整行宽度由这里统一复用新版 `MaiCard` 处理。
 *
 * @param card 已准备的卡片。
 * @param modifier 修饰符。
 */
@Composable
public fun HomeCardHost(
    card: PreparedHomeCard,
    modifier: Modifier = Modifier,
) {
    val actions: (@Composable () -> Unit)? = card.presentation.actions
    val status: (@Composable () -> Unit)? = card.presentation.status
    MaiCard(
        title = stringResource(card.title),
        icon = card.icon,
        accentColor = card.accentDomain?.let { domain -> MaiColor.domain(domain) },
        headerTrailing =
            if (actions != null) {
                { actions() }
            } else {
                null
            },
        contentSpacing = MaiSpacing.field,
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(homeCardItemKey(card.id)),
    ) {
        if (status != null) {
            status()
        }
        card.presentation.content()
    }
}
