package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.platform.AppVersion

/**
 * 固定取值的 [AppVersion]，供截图与测试使用。
 *
 * `AppVersion` 是 data class，测试也可以直接构造；本函数只为避免各测试各写字面量。
 */
public fun fixedAppVersion(
    name: String = "test",
    code: Long = 1,
): AppVersion = AppVersion(name = name, code = code)
