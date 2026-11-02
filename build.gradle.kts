plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.version.catalog.update)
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
