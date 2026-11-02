package io.github.chinokou.maipanel.convention

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType

/**
 * `:app` 的约定插件：SDK 级别、Java 版本与应用版本取自版本目录（docs/ARCHITECTURE.md §5.3、R9）。
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            val javaVersion: JavaVersion = JavaVersion.toVersion(catalogVersion("javaVersion"))
            extensions.configure<ApplicationExtension> {
                compileSdk {
                    version = release(catalogVersion("compileSdk").toInt())
                }
                defaultConfig {
                    minSdk = catalogVersion("minSdk").toInt()
                    targetSdk = catalogVersion("targetSdk").toInt()
                    versionCode = catalogVersion("appVersionCode").toInt()
                    versionName = catalogVersion("appVersionName")
                }
                compileOptions {
                    sourceCompatibility = javaVersion
                    targetCompatibility = javaVersion
                }
            }
        }
    }
}

private fun Project.catalogVersion(alias: String): String {
    val version: String =
        extensions
            .getByType<VersionCatalogsExtension>()
            .named("libs")
            .findVersion(alias)
            .orElseThrow { IllegalStateException("版本目录缺少 versions.$alias") }
            .requiredVersion
    return version
}
