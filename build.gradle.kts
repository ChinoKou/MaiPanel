plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.lint) apply false
    // Hilt 与 KSP 处在同一个 class loader 范围：都由根 plugins 声明后由约定插件应用（docs/ARCHITECTURE.md §5.3）。
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.module.graph.assert)
    alias(libs.plugins.spotless)
    alias(libs.plugins.version.catalog.update)
}

moduleGraphAssert {
    // 每条规则对应 docs/ARCHITECTURE.md §5.2 允许依赖表的一行，对整串做完整匹配。
    allowed =
        arrayOf(
            ":app -> :core:(common|contract|security|network|data|session|designsystem|ui|form|navigation)",
            ":app -> :feature:(apps:)?[a-z-]+",
            ":app -> :core:testing:fixtures",
            ":core:contract -> :core:(common|security)",
            ":core:security -> :core:common",
            ":core:network -> :core:(common|contract|security)",
            ":core:data -> :core:(common|security|network)",
            ":core:session -> :core:(common|contract|security|network|data)",
            ":core:designsystem -> :core:common",
            ":core:ui -> :core:(common|designsystem)",
            ":core:form -> :core:(common|contract|security|designsystem|ui)",
            ":core:liveinstance -> :core:(common|security|network|session)",
            ":core:navigation -> :core:common",
            ":core:testing -> :core:(common|contract|security|network|data|session|liveinstance)",
            ":core:testing -> :core:testing:fixtures",
            ":feature:(apps:)?[a-z-]+ -> :core:(common|contract|network|data|session|designsystem|ui|form|navigation)",
            ":feature:connection -> :core:security",
            ":tools:contract-extract -> :core:(common|contract|liveinstance)",
        )
    configurations =
        setOf(
            "api",
            "implementation",
            "compileOnly",
            "runtimeOnly",
            "debugApi",
            "debugImplementation",
            "debugCompileOnly",
            "debugRuntimeOnly",
            "releaseApi",
            "releaseImplementation",
            "releaseCompileOnly",
            "releaseRuntimeOnly",
            "shareApi",
            "shareImplementation",
            "shareCompileOnly",
            "shareRuntimeOnly",
            "diagnosticApi",
            "diagnosticImplementation",
            "diagnosticCompileOnly",
            "diagnosticRuntimeOnly",
        )
    assertOnAnyBuild = true
}

// 测试源集的模块依赖检查（docs/ARCHITECTURE.md §5.3 第 6 条）：测试配置中的项目依赖只允许 :core:testing。
// 检查各测试配置上直接声明的项目依赖；与 module-graph-assert 一样在配置阶段执行，configuration cache 命中时跳过。
gradle.projectsEvaluated {
    val violations: List<String> =
        rootProject.allprojects.flatMap { project ->
            project.configurations
                .filter { configuration -> configuration.name.contains("test", ignoreCase = true) }
                .filterNot { configuration -> configuration.name.endsWith("Classpath") }
                .flatMap { configuration ->
                    configuration.dependencies
                        .filterIsInstance<org.gradle.api.artifacts.ProjectDependency>()
                        .mapNotNull { dependency ->
                            val target: String = dependency.path
                            if (project.path == ":benchmark" || target == ":core:testing") {
                                null
                            } else {
                                "${project.path}:${configuration.name} -> $target"
                            }
                        }
                }
        }
    check(violations.isEmpty()) {
        "测试源集的模块依赖只允许 :core:testing（docs/ARCHITECTURE.md §5.3 第 6 条）：$violations"
    }
    val fixtureViolations: List<String> =
        rootProject.allprojects.flatMap { project ->
            project.configurations.flatMap { configuration ->
                configuration.dependencies
                    .filterIsInstance<org.gradle.api.artifacts.ProjectDependency>()
                    .filter { dependency -> dependency.path == ":core:testing:fixtures" }
                    .mapNotNull {
                        val allowed: Boolean =
                            (project.path == ":core:testing" && configuration.name == "api") ||
                                (
                                    project.path == ":app" &&
                                        configuration.name in setOf("debugImplementation", "diagnosticImplementation")
                                )
                        if (allowed) null else "${project.path}:${configuration.name} -> :core:testing:fixtures"
                    }
            }
        }
    check(fixtureViolations.isEmpty()) {
        "fixtures 仅允许 core:testing 的 api 和 app 的 debugImplementation/diagnosticImplementation：$fixtureViolations"
    }
}

allprojects {
    if (project != rootProject && !buildFile.isFile) return@allprojects
    apply(plugin = "com.diffplug.spotless")
    extensions.configure<com.diffplug.gradle.spotless.SpotlessExtension> {
        kotlin {
            target(
                if (project ==
                    rootProject
                ) {
                    fileTree("build-logic/convention/src") { include("**/*.kt") }
                } else {
                    fileTree("src") { include("**/*.kt") }
                },
            )
            ktlint()
        }
        kotlinGradle {
            target(
                if (project ==
                    rootProject
                ) {
                    files(buildFile, "settings.gradle.kts", "build-logic/settings.gradle.kts", "build-logic/convention/build.gradle.kts")
                } else {
                    files(buildFile)
                },
            )
            ktlint()
        }
    }
    if (project != rootProject) {
        val modulePath = path
        listOf("spotlessApply", "spotlessCheck").forEach { taskName ->
            rootProject.tasks.named(taskName) { dependsOn("$modulePath:$taskName") }
        }
    }
}
