plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.lint) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.module.graph.assert)
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.version.catalog.update)
}

moduleGraphAssert {
    // 每条规则对应 docs/ARCHITECTURE.md §5.2 允许依赖表的一行，对整串做完整匹配。
    allowed =
        arrayOf(
            ":app -> :core:(common|contract|security|network|data|session|designsystem|ui|form|navigation)",
            ":app -> :feature:[a-z]+",
            ":core:contract -> :core:(common|security)",
            ":core:security -> :core:common",
            ":core:network -> :core:(common|contract|security)",
            ":core:data -> :core:(common|security|network)",
            ":core:session -> :core:(common|contract|security|network|data)",
            ":core:ui -> :core:(common|designsystem)",
            ":core:form -> :core:(common|contract|designsystem|ui)",
            ":core:navigation -> :core:common",
            ":core:testing -> :core:(common|contract|security|network|data|session)",
            ":feature:[a-z]+ -> :core:(common|contract|network|data|session|designsystem|ui|form|navigation)",
            ":feature:connection -> :core:security",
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
        )
    assertOnAnyBuild = true
}

spotless {
    kotlin {
        target("**/*.kt")
        targetExclude("**/build/**", "docs/dev/**")
        ktlint()
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**", "docs/dev/**")
        ktlint()
    }
}
