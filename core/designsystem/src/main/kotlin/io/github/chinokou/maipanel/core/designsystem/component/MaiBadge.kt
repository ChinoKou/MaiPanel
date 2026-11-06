package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape

/**
 * 通知角标：一个小圆点，内容描述说明含义（docs/ARCHITECTURE.md §11.9 第 3 条）。
 *
 * @param modifier 修饰符。
 * @param contentDescription 内容描述，说明角标代表的状态。
 */
@Composable
public fun MaiBadge(
    modifier: Modifier = Modifier,
    contentDescription: String = stringResource(R.string.mai_badge_unread),
) {
    Box(
        modifier =
            modifier
                .size(MaiComponentMetrics.badgeSize)
                .background(color = MaiColor.primaryAction, shape = MaiShape.pill)
                .semantics { this.contentDescription = contentDescription },
    )
}
