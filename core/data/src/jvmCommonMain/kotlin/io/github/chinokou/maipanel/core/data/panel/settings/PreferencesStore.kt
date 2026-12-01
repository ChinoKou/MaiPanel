package io.github.chinokou.maipanel.core.data.panel.settings

import kotlinx.coroutines.flow.Flow

/**
 * 面板全局设置与布局的保存处（docs/ARCHITECTURE.md §8）。
 *
 * 只在用户修改设置时写入。界面语言由系统的按应用语言设置保存，不进入本 Store。
 * 生命周期由底层 `MaiPanelDatabase` 统一托管。
 */
public interface PreferencesStore {
    /** 当前设置；任一关联表更新后发出新值。 */
    public val preferences: Flow<AppPreferences>

    /** 以 [transform] 修改设置并原子提交；[transform] 必须是纯函数。 */
    public suspend fun update(transform: (AppPreferences) -> AppPreferences)

    /** 读取或首次生成本机持久化的稳定客户端设备标识（形如 `maipanel-xxxxxxxxxxxx`）。 */
    public suspend fun ensureClientDeviceId(): String
}
