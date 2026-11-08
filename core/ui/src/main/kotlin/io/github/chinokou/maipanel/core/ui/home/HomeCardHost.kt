package io.github.chinokou.maipanel.core.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 首页卡片宿主：统一外框、标题行、动作槽、状态槽与正文（docs/ARCHITECTURE.md §11.2）。
 *
 * 提供方只给出三个内容槽；标题、图标、内边距与整行宽度由这里统一处理，所有卡片左右边界一致。
 *
 * @param card 已准备的卡片。
 * @param modifier 修饰符。
 */
@Composable
public fun HomeCardHost(
    card: PreparedHomeCard,
    modifier: Modifier = Modifier,
) {
    MaiCard(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(homeCardItemKey(card.id)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            card.icon?.let { icon ->
                MaiIcon(ref = icon, contentDescription = null, modifier = Modifier.size(IconSize))
            }
            MaiText(
                text = stringResource(card.title),
                role = MaiTextRole.Subtitle,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            val actions: (@Composable () -> Unit)? = card.presentation.actions
            if (actions != null) {
                actions()
            }
        }
        val status: (@Composable () -> Unit)? = card.presentation.status
        if (status != null) {
            Spacer(modifier = Modifier.height(MaiSpacing.field))
            status()
        }
        Spacer(modifier = Modifier.height(MaiSpacing.field))
        card.presentation.content()
    }
}

/** 标题行图标的边长。 */
private val IconSize = 24.dp
