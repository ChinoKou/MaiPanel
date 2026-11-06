package io.github.chinokou.maipanel.core.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** 首页小组件的相对跨度（docs/ARCHITECTURE.md §11.2）。 */
public enum class HomeCardSpan {
    /** 占当前整行。 */
    Full,

    /** 占当前行的一半，向下取整；两张 [Half] 可以同排。 */
    Half,
}

/**
 * 首页小组件，由各 feature 以 Hilt multibinding 提供。
 *
 * @param id 稳定标识，与设置文件共用；发布后不改。
 * @param title 标题的字符串资源。
 * @param defaultOrder 默认顺序，数字小的在前。
 * @param defaultSpan 相对跨度，按当前列数解析。
 * @param content 小组件内容；内容自己取得数据，同类型数据源共享时由提供方使用共享仓库。
 */
public data class HomeCard(
    public val id: String,
    @param:StringRes public val title: Int,
    public val defaultOrder: Int,
    public val defaultSpan: HomeCardSpan,
    public val content: @Composable () -> Unit,
)

/**
 * 把小组件逐张发给网格（docs/ARCHITECTURE.md §11.2）。
 *
 * 每张小组件以 `home-card-<id>` 作为网格项的键，顺序变化后内容内部的保存状态跟随标识。跨度按网格
 * 当前的列数解析：[HomeCardSpan.Full] 占整行，[HomeCardSpan.Half] 占半行，因此同一跨度在不同列数下
 * 都是相对宽度。
 *
 * @param cards 小组件顺序。
 * @param modifier 修饰符，作用在每张小组件的容器上。
 */
public fun LazyGridScope.homeCards(
    cards: List<HomeCard>,
    modifier: Modifier = Modifier,
) {
    cards.forEach { card ->
        item(
            key = "home-card-${card.id}",
            span = {
                val columns: Int =
                    when (card.defaultSpan) {
                        HomeCardSpan.Full -> maxLineSpan
                        HomeCardSpan.Half -> maxLineSpan / 2
                    }
                GridItemSpan(columns)
            },
        ) {
            Box(modifier = modifier) {
                card.content()
            }
        }
    }
}
