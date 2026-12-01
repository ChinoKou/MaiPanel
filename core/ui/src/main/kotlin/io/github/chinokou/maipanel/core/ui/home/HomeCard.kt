package io.github.chinokou.maipanel.core.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain

/**
 * 卡片在准备阶段可以观察的条件（docs/ARCHITECTURE.md §11.2）。
 *
 * @param homeActive 首页当前是否处于可交互且可订阅的状态。
 * @param inViewport 这张卡片的网格项当前是否在惰性容器的视口内。
 * @param refreshToken 下拉刷新的计数；每次下拉加一，卡片据此重新取数。
 */
public class HomeCardScope(
    public val homeActive: Boolean,
    public val inViewport: Boolean,
    public val refreshToken: Int = 0,
)

/**
 * 一次准备的结果（docs/ARCHITECTURE.md §11.2）。
 *
 * 外框由宿主创建，提供方只给出标题行尾部的动作、标题与正文之间的状态区域以及卡片正文。三个槽位都是
 * 普通内容槽，需要横向排列时由槽位自己建 `Row`。
 *
 * @param visible 当前数据条件是否允许创建卡片项；false 时不创建网格项，也没有空外框。
 * @param actions 标题行尾部的动作槽。
 * @param status 标题与正文之间的状态槽。
 * @param content 卡片正文。
 */
public class HomeCardPresentation(
    public val visible: Boolean,
    public val actions: (@Composable () -> Unit)? = null,
    public val status: (@Composable () -> Unit)? = null,
    public val content: @Composable () -> Unit,
)

/**
 * 首页小组件，由各 feature 以 Hilt multibinding 提供。
 *
 * [prepare] 在惰性容器之外组合：它可以取得卡片 ViewModel、观察共享流并返回新的展示值；卡片项只在
 * [HomeCardPresentation.visible] 为 true 时创建。
 *
 * @param id 稳定标识，与设置文件共用；发布后不改。
 * @param title 标题的字符串资源。
 * @param icon 标题行图标，可为空。
 * @param defaultOrder 默认顺序，数字小的在前；全量注册表内唯一。
 * @param defaultVisible 默认是否已添加到首页；用户配置决定实际添加状态。
 * @param prepare 准备函数，返回展示值。
 */
public data class HomeCard(
    public val id: String,
    @param:StringRes public val title: Int,
    public val icon: MaiIconRef?,
    public val defaultOrder: Int,
    public val defaultVisible: Boolean,
    public val prepare: @Composable (HomeCardScope) -> HomeCardPresentation,
    public val accentDomain: MaiDomain? = null,
)

/** 准备完成、可以交给网格的一张卡片。 */
public data class PreparedHomeCard(
    public val id: String,
    @param:StringRes public val title: Int,
    public val icon: MaiIconRef?,
    public val presentation: HomeCardPresentation,
    public val accentDomain: MaiDomain? = null,
)

/**
 * 在惰性容器之外逐张准备卡片（docs/ARCHITECTURE.md §11.2）。
 *
 * 每张卡片在自己的组合标识里执行 [HomeCard.prepare]，卡片顺序变化后准备状态跟随标识；只有可见的卡片
 * 交给 [homeCards]。
 *
 * @param cards 已添加的卡片，按保存顺序。
 * @param viewportIds 惰性容器实际可见项的键。
 * @param homeActive 首页是否可交互且可订阅。
 * @param refreshToken 下拉刷新的计数。
 */
@Composable
public fun rememberPreparedHomeCards(
    cards: List<HomeCard>,
    viewportIds: Set<String>,
    homeActive: Boolean,
    refreshToken: Int = 0,
): List<PreparedHomeCard> =
    cards.map { card: HomeCard ->
        key(card.id) {
            val scope: HomeCardScope =
                HomeCardScope(
                    homeActive = homeActive,
                    inViewport = homeCardItemKey(card.id) in viewportIds,
                    refreshToken = refreshToken,
                )
            val presentation: HomeCardPresentation = card.prepare(scope)
            PreparedHomeCard(
                id = card.id,
                title = card.title,
                icon = card.icon,
                presentation = presentation,
                accentDomain = card.accentDomain,
            )
        }
    }

/**
 * 把可见的卡片逐张发给网格（docs/ARCHITECTURE.md §11.2）。
 *
 * 每张卡片占一列；单列网格里就是整行，双列网格里由瀑布流按当前可用高度分到两列。外框由
 * [HomeCardHost] 统一创建。
 *
 * @param cards 已准备的卡片。
 * @param modifier 修饰符，作用在每张卡片的宿主上。
 */
public fun LazyStaggeredGridScope.homeCards(
    cards: List<PreparedHomeCard>,
    modifier: Modifier = Modifier,
    itemWrapper: @Composable (index: Int, content: @Composable () -> Unit) -> Unit = { _, content -> content() },
) {
    cards
        .filter { card -> card.presentation.visible }
        .forEachIndexed { index, card ->
            item(key = homeCardItemKey(card.id)) {
                itemWrapper(index) {
                    HomeCardHost(card = card, modifier = modifier)
                }
            }
        }
}

/** 卡片网格项的键；视口计算与网格项共用同一份规则。 */
public fun homeCardItemKey(id: String): String = "home-card-$id"
