package io.github.chinokou.maipanel.core.ui.platform

import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef

/**
 * 可插拔应用模块向面板后台保活设置声明的后台事件订阅描述（docs/ARCHITECTURE.md §6.5、§11.5）。
 *
 * 各 `feature:apps:*` 模块经 Hilt `@IntoSet` 声明，面板设置按此集合动态呈现后台持续接收开关；
 * `:app` 经 `@Multibinds` 兜底空集，任意应用模块缺席或 KSP 丢失时均正常降级。
 */
public data class BackgroundSubscriptionUiSpec(
    public val subscriptionId: String,
    @param:StringRes public val titleRes: Int,
    @param:StringRes public val descriptionRes: Int,
    public val icon: MaiIconRef,
    public val defaultEnabled: Boolean = false,
    public val order: Int = 100,
)
