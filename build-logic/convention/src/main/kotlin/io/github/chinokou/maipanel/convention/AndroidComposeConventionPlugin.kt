package io.github.chinokou.maipanel.convention

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies

/**
 * Android 模块的 Compose 约定插件：Compose 编译器、Compose 依赖表与截图测试的接入
 * （docs/ARCHITECTURE.md §5.3、§13、R10）。
 *
 * 这里不加入 material3、图标库与 activity-compose：Material3 与图标库只由 `core:designsystem`、
 * `core:ui`、`core:form`、`core:navigation` 与 `:app` 声明（docs/ARCHITECTURE.md R10）。
 *
 * 应用 Compose 编译器插件后 AGP 自动开启 Compose，不写 `buildFeatures.compose`。
 */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            pluginManager.apply("io.github.takahirom.roborazzi")

            val bom: MinimalExternalModuleDependency = library("androidx-compose-bom").get()
            dependencies {
                add("implementation", platform(bom))
                add("implementation", library("androidx-compose-ui"))
                add("implementation", library("androidx-compose-ui-graphics"))
                add("implementation", library("androidx-compose-foundation"))
                add("implementation", library("androidx-compose-ui-tooling-preview"))
                add("debugImplementation", library("androidx-compose-ui-tooling"))
                add("debugImplementation", library("androidx-compose-ui-test-manifest"))
                // Compose BOM 只约束声明它的那个配置，测试配置单独声明（截图与语义测试需要）。
                add("testImplementation", platform(bom))
                add("testImplementation", library("androidx-compose-ui-test-junit4"))
                add("testImplementation", library("androidx-compose-ui-test"))
                add("testImplementation", library("androidx-junit"))
                add("testImplementation", library("junit"))
                add("testImplementation", library("robolectric"))
                add("testImplementation", library("roborazzi"))
                add("testImplementation", library("roborazzi-compose"))
                add("testImplementation", library("roborazzi-junit-rule"))
            }

            // 截图文件名相对 `roborazzi.outputDir` 解析，基线因此写入各模块的 src/test/screenshots。
            tasks.withType(Test::class.java).configureEach {
                systemProperty(
                    "roborazzi.record.filePathStrategy",
                    "relativePathFromRoborazziContextOutputDirectory",
                )
            }
        }
    }
}
