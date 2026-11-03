package io.github.chinokou.maipanel.core.navigation

import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.navigation3.scene.DialogSceneStrategy

/**
 * 浮层条目的 metadata（docs/ARCHITECTURE.md §10.3 第 3 条）。
 *
 * 浮层条目必须压在至少一个普通条目之上，不能作为顶层的起始 key。面板内容的视觉由 feature 用
 * 设计系统的组件提供，这里只提供窗口与安全属性。
 */
public object MaiOverlays {
    /** 对话框浮层；[secure] 为 true 时对话框窗口设置 `FLAG_SECURE`。 */
    public fun dialog(secure: Boolean = false): EntryMetadata =
        EntryMetadata(
            DialogSceneStrategy.dialog(
                DialogProperties(securePolicy = secureFlagPolicy(secure)),
            ),
        )

    /** 底部面板浮层；[secure] 为 true 时面板窗口设置 `FLAG_SECURE`。 */
    public fun bottomSheet(secure: Boolean = false): EntryMetadata = EntryMetadata(BottomSheetSceneStrategy.bottomSheet(secure = secure))
}

/** 浮层的窗口安全策略：敏感内容显式开启，其余继承父窗口。 */
internal fun secureFlagPolicy(secure: Boolean): SecureFlagPolicy = if (secure) SecureFlagPolicy.SecureOn else SecureFlagPolicy.Inherit
