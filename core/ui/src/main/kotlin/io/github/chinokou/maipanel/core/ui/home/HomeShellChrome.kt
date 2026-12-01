package io.github.chinokou.maipanel.core.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 首页卡片群组的入场与退场动画阶段。 */
public enum class HomeCardsPhase {
    /** 静止显示，不播放错峰进退场动画。 */
    Settled,

    /** 登录成功后各组件依次弹簧弹入。 */
    Entering,

    /** 退出登录时各组件逆序缩回淡出。 */
    Exiting,
}

/**
 * 首页组件动效控制信号：由外壳在登录成功或退出登录时驱动，
 * 让首页卡片在共享常驻顶栏下方错峰弹入与退场。
 */
public data class HomeCardsMotion(
    public val phase: HomeCardsPhase = HomeCardsPhase.Settled,
    public val generation: Int = 0,
)

/** 外壳下发给首页模板的卡片进退场信号。 */
public val LocalHomeCardsMotion: ProvidableCompositionLocal<HomeCardsMotion> =
    compositionLocalOf { HomeCardsMotion() }

/**
 * 首页向外壳共享常驻顶栏同步的扩展内容（例如隧道桥状态胶囊与更新红点）。
 *
 * 顶栏本身由外壳常驻持有，首页仅登记附加槽位内容，避免跨模块直接依赖首页内部 UI 类型。
 */
@Stable
public class HomeRootTopBarBridge {
    /** 紧贴“首页”标题右侧的附加槽（如 EasyTier 隧道状态胶囊）。 */
    public var titleSuffix: (@Composable () -> Unit)? by mutableStateOf(null)

    /** 首页运行态发现的未读更新红点。 */
    public var hasNoticeBadge: Boolean by mutableStateOf(false)

    /** 清空首页登记的顶栏附加内容。 */
    public fun clear() {
        titleSuffix = null
        hasNoticeBadge = false
    }
}

/** 外壳提供的首页顶栏扩展同步桥接；独立预览或测试环境为空。 */
public val LocalHomeRootTopBarBridge: ProvidableCompositionLocal<HomeRootTopBarBridge?> =
    compositionLocalOf { null }
