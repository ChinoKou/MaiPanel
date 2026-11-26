package io.github.chinokou.maipanel.core.ui.storage

import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef

/**
 * 本机持久化域的界面展示元数据（docs/ARCHITECTURE.md §8、§11）。
 *
 * 各功能模块与系统维护域通过 Hilt `@IntoSet` 注册自身 `domainId` 的可读名称与图标；
 * 未注册时统一存储管理将其显示为无主 `domainId` 键值对象。
 */
public data class StorageDomainUiSpec(
    public val domainId: String,
    @param:StringRes public val titleRes: Int,
    @param:StringRes public val summaryRes: Int,
    public val icon: MaiIconRef,
    public val order: Int = 100,
)
