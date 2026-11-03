package io.github.chinokou.maipanel.core.navigation.connection

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * 实例连接与登录的目的地（docs/ARCHITECTURE.md §10.2、§10.3）。
 *
 * 实例连接不进入功能目录，不提供 `AreaDescriptor`：入口是顶栏的实例切换与设置页的实例管理。
 * 登录、状态说明页与首次配置向导由 [ConnectionGate] 按会话状态显示，没有独立的 NavKey。
 */
@Serializable
public sealed interface ConnectionDestination : Destination {
    /** 非 `Ready` 状态的根页面；应用外壳在非 `Ready` 时以它为起始 key。 */
    @Serializable
    public data object ConnectionGate : ConnectionDestination

    /** 实例列表。 */
    @Serializable
    public data object ProfileList : ConnectionDestination

    /** 实例编辑；[profileId] 为 null 表示新建。 */
    @Serializable
    public data class ProfileEditor(
        public val profileId: String? = null,
    ) : ConnectionDestination

    /** 实例切换的底部面板。 */
    @Serializable
    public data object ProfileSwitcher : ConnectionDestination

    /** 访问令牌管理与凭证展示。 */
    @Serializable
    public data object TokenManagement : ConnectionDestination
}
