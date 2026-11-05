package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

/**
 * 间距令牌（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 界面不写字面尺寸，一律从这里取用；`page` 与 `section` 用于页面与分组的外边距，
 * `card` 与 `field` 用于容器内边距，`listItem` 与 `inline` 用于行与行内元素之间。
 */
public object MaiSpacing {
    /** 页面外边距。 */
    public val page: Dp
        @Composable get() = LocalMaiThemeTokens.current.spacing.page

    /** 分组之间的间距。 */
    public val section: Dp
        @Composable get() = LocalMaiThemeTokens.current.spacing.section

    /** 卡片内边距。 */
    public val card: Dp
        @Composable get() = LocalMaiThemeTokens.current.spacing.card

    /** 字段之间的间距。 */
    public val field: Dp
        @Composable get() = LocalMaiThemeTokens.current.spacing.field

    /** 列表行的内边距。 */
    public val listItem: Dp
        @Composable get() = LocalMaiThemeTokens.current.spacing.listItem

    /** 同行元素之间的间距。 */
    public val inline: Dp
        @Composable get() = LocalMaiThemeTokens.current.spacing.inline
}
