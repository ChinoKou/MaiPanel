pluginManagement {
    includeBuild("build-logic")
    repositories {
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
@Suppress("UnstableApiUsage") // 仓库既有写法：依赖仓库设置使用 Gradle 标记为不稳定的 API，这里只设置仓库与仓库模式，不涉及其他不稳定功能。
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven("https://maven.aliyun.com/repository/public")
        maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public")
        google()
        mavenCentral()
    }
}

rootProject.name = "MaiPanel"
include(":app")
include(":core:common")
include(":core:contract")
include(":core:data")
include(":core:designsystem")
include(":core:form")
include(":core:liveinstance")
include(":core:network")
include(":core:navigation")
include(":core:security")
include(":core:session")
include(":core:testing")
include(":core:testing:fixtures")
include(":core:ui")
include(":feature:connection")
include(":feature:chat")
include(":feature:config")
include(":feature:expert")
include(":feature:home")
include(":feature:journal")
include(":feature:settings")
include(":feature:statistics")
include(":feature:system")
include(":tools:contract-extract")
include(":tools:gen-endpoints")
include(":tools:gen-icons")
