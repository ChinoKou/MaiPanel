package io.github.chinokou.maipanel.core.navigation.connection

import io.github.chinokou.maipanel.core.navigation.BottomSheetDestination
import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * 实例连接与登录的目的地（docs/ARCHITECTURE.md §10.2、§10.3）。
 *
 * 实例连接不提供模块描述：入口是首页实例行打开的切换器、首页应用菜单与设置页的实例管理。登录、状态
 * 说明页与首次配置向导由 [ConnectionGate] 按会话状态显示，没有独立的 NavKey；服务器令牌与配置向导
 * 维护在实例编辑页完成；新增连接在登录页完成，编辑页只编辑已有实例。
 */
@Serializable
public sealed interface ConnectionDestination : Destination {
    /** 非 `Ready` 状态的根页面；应用外壳在非 `Ready` 时以它为起始 key。 */
    @Serializable
    public data object ConnectionGate : ConnectionDestination

    /** 实例列表。 */
    @Serializable
    public data object ProfileList : ConnectionDestination

    /** 实例编辑；[profileId] 必须是已存在的实例。 */
    @Serializable
    public data class ProfileEditor(
        public val profileId: String,
    ) : ConnectionDestination

    /** 实例切换的底部面板。 */
    @Serializable
    public data object ProfileSwitcher : ConnectionDestination, BottomSheetDestination

    /** 登录页的历史连接底部面板。 */
    @Serializable
    public data object ConnectionHistory : ConnectionDestination, BottomSheetDestination
}
