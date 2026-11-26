package io.github.chinokou.maipanel.core.navigation

import androidx.navigation3.runtime.NavKey

/**
 * 导航键的根接口（docs/ARCHITECTURE.md §10.3 第 1 条）。
 *
 * 每个能力区域声明一个子接口，具体 NavKey 标注 `@Serializable`：Android 的 `rememberNavBackStack`
 * 按类名找回子类型，进程重建后恢复整个 back stack。根接口不加 `@Serializable`：非 sealed 接口
 * 天然按具体类型多态序列化，只有具体类型需要序列化器。不用 `sealed`：测试源集与后续模块都要实现它，
 * `sealed` 禁止跨模块继承。
 */
public interface Destination : NavKey

internal const val APP_NAVIGATION_SCHEMA: String = "application-roots"

/**
 * 压在页面之上的浮层目的地（docs/ARCHITECTURE.md §10.2、§10.3）。
 *
 * 浮层条目也在当前顶层的返回记录里，但它不改变下方页面在层级中的身份：浮层背景中的顶层根页面继续
 * 显示主导航，浮层自身不带主导航。返回记录的层级判定按这个接口跳过浮层条目。
 */
public interface OverlayDestination : Destination

/**
 * 底部面板目的地（docs/ARCHITECTURE.md §10.3 第 3 条）。
 *
 * 面板条目从返回记录移除后，场景还要播放收起动画才离开组合；这段时间里同一个目的地不能再次打开，
 * 否则新条目的场景与仍在组合中的旧场景共用同一个场景 key，导航库会丢掉新场景。外壳据此在收起动画
 * 期间忽略打开请求，场景离开组合时清除这条记录。对话框浮层没有收起动画，不实现本接口。
 */
public interface BottomSheetDestination : OverlayDestination
