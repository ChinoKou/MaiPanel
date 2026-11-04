package io.github.chinokou.maipanel.convention

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * feature 模块的约定插件：Android 库、Compose、依赖注入与 §5.2 允许的 core 依赖
 * （docs/ARCHITECTURE.md §5.2、§5.3）。
 *
 * 模块脚本只追加本模块特有的依赖。Material3 与图标库不在这里声明（R10）；`:core:form` 由第一个使用它的
 * 能力区域在创建后加入本表。
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("maipanel.android.library")
            pluginManager.apply("maipanel.android.compose")
            pluginManager.apply("maipanel.hilt")

            dependencies {
                add("implementation", project(":core:common"))
                add("implementation", project(":core:contract"))
                add("implementation", project(":core:network"))
                add("implementation", project(":core:data"))
                add("implementation", project(":core:session"))
                add("implementation", project(":core:designsystem"))
                add("implementation", project(":core:form"))
                add("implementation", project(":core:ui"))
                add("implementation", project(":core:navigation"))
                add("implementation", library("androidx-hilt-lifecycle-viewmodel-compose"))
                add("implementation", library("androidx-lifecycle-runtime-compose"))
                add("implementation", library("androidx-lifecycle-viewmodel-compose"))
                add("implementation", library("kotlinx-coroutines-core"))
                add("testImplementation", project(":core:testing"))
                add("testImplementation", library("kotlin-test"))
                add("testImplementation", library("kotlinx-coroutines-test"))
                add("testImplementation", library("turbine"))
            }
        }
    }
}
