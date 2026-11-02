package io.github.chinokou.maipanel.convention

import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * `tools` 目录下的 Kotlin JVM 应用约定插件：只设置 JVM 模块的共用部分
 * （docs/ARCHITECTURE.md §5.3）。
 *
 * 这个插件的模块是构建工具，不是库：不开启 explicit API 模式，也不应用序列化插件。
 */
class JvmToolConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.configureJvmModule()
    }
}
