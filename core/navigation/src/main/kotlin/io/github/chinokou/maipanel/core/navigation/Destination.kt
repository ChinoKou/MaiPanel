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
