package io.github.chinokou.maipanel.convention

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/**
 * JVM 库模块的约定插件：Java 工具链、explicit API 模式与 kotlinx.serialization
 * （docs/ARCHITECTURE.md §5.3、R13）。
 */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("java-library")
            configureJvmModule()
            pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")

            extensions.configure<KotlinJvmProjectExtension> {
                explicitApi()
            }
            dependencies.add("implementation", library("kotlinx-serialization-json"))
        }
    }
}
