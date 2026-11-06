package io.github.chinokou.maipanel.core.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** 首页卡片的跨度：占两列的卡片与占一列的卡片（docs/ARCHITECTURE.md §11.2）。 */
public enum class HomeCardSpan(
    /** 卡片占的列数。 */
    public val columns: Int,
) {
    /** 占两列。 */
    Full(2),

    /** 占一列。 */
    Half(1),
}

/**
 * 首页卡片，由各 feature 以 Hilt multibinding 提供。
 *
 * @param id 稳定标识，与设置文件共用；发布后不改。
 * @param title 标题的字符串资源。
 * @param defaultOrder 默认顺序，数字小的在前。
 * @param defaultSpan 默认跨度。
 * @param content 卡片内容；内容自己取得数据，同类型数据源共享时由提供方使用共享仓库。
 */
public data class HomeCard(
    public val id: String,
    @param:StringRes public val title: Int,
    public val defaultOrder: Int,
    public val defaultSpan: HomeCardSpan,
    public val content: @Composable () -> Unit,
)

/**
 * 把卡片逐张发给网格（docs/ARCHITECTURE.md §11.2）。
 *
 * 每张卡片以 `home-card-<id>` 作为网格项的键，顺序变化后卡片内部的保存状态跟随标识。
 *
 * @param cards 卡片顺序。
 * @param modifier 修饰符，作用在每张卡片的容器上。
 */
public fun LazyGridScope.homeCards(
    cards: List<HomeCard>,
    modifier: Modifier = Modifier,
) {
    cards.forEach { card ->
        item(
            key = "home-card-${card.id}",
            span = { GridItemSpan(card.defaultSpan.columns) },
        ) {
            Box(modifier = modifier) {
                card.content()
            }
        }
    }
}
