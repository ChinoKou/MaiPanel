package io.github.chinokou.maipanel.convention

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * 依赖注入的约定插件（docs/ARCHITECTURE.md §5.3）。
 *
 * Android 模块只应用 KSP 与 Hilt 处理器：只含 `@Module` 与 `@HiltViewModel` 的库模块不需要 Hilt Gradle 插件，
 * 处理器生成元数据，聚合与字节码转换由应用了 Hilt 插件的 `:app` 完成。两个插件经由根 `plugins` 声明后在这里
 * 按 id 应用，因此与 Hilt 插件处在同一个 class loader 范围。
 */
class HiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            when {
                pluginManager.hasPlugin(ANDROID_LIBRARY_PLUGIN) -> {
                    pluginManager.apply(KSP_PLUGIN)
                    dependencies {
                        add("implementation", library("hilt-android"))
                        add("ksp", library("hilt-compiler"))
                    }
                }

                pluginManager.hasPlugin(JVM_PLUGIN) -> {
                    throw IllegalStateException("JVM 模块的 Dagger 分支随第一个使用方实现")
                }

                else -> {
                    throw IllegalStateException(
                        "maipanel.hilt 要求模块先应用 maipanel.android.library 或 maipanel.jvm.library",
                    )
                }
            }
        }
    }
}

private const val ANDROID_LIBRARY_PLUGIN: String = "com.android.library"
private const val JVM_PLUGIN: String = "org.jetbrains.kotlin.jvm"
private const val KSP_PLUGIN: String = "com.google.devtools.ksp"
