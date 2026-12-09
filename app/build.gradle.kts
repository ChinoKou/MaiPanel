import io.github.chinokou.maipanel.convention.app.wireAboutLibrariesForTests
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider

plugins {
    id("maipanel.android.application")
    id("maipanel.android.compose")
    alias(libs.plugins.aboutlibraries.android)
}

val aboutLibrariesExportFile: Provider<RegularFile> =
    layout.buildDirectory.file("generated/aboutlibraries/export/aboutlibraries.json")

aboutLibraries {
    collect {
        configPath = file("config/aboutlibraries")
        includePlatform = false
    }
    export {
        outputFile = aboutLibrariesExportFile
    }
}

wireAboutLibrariesForTests(aboutLibrariesExportFile = aboutLibrariesExportFile)

android {
    namespace = "io.github.chinokou.maipanel"

    defaultConfig {
        applicationId = "io.github.chinokou.maipanel"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        configureEach {
            // 全部构建类型共用全量 R8 与基础混淆规则，不限制 packageScope。
            optimization {
                enable = true
            }
            proguardFiles("proguard-rules.pro")
        }
        debug {
            // debug 附加规则关闭混淆并保留源码行号以保持可读调用链。
            proguardFiles("proguard-debug.pro")
        }
        release {
            // release 签名材料由 maipanel.android.application 自动解析并挂载。
        }
    }

    buildFeatures {
        // AppVersion 读取 BuildConfig.VERSION_NAME 与 VERSION_CODE（docs/ARCHITECTURE.md §5.1）。
        buildConfig = true
    }

    androidResources {
        // 语言列表由 values-* 目录生成；清单不手写 android:localeConfig（docs/ARCHITECTURE.md §12 第 2 条）。
        generateLocaleConfig = true
        // 语言过滤只保留中文与英文（docs/ARCHITECTURE.md §13）。localeFilters 按 locale 标签精确匹配，
        // `zh` 不覆盖 `zh-rCN` 等地区变体，中文的地区变体逐个列出。
        localeFilters += listOf("zh", "zh-rCN", "zh-rTW", "zh-rHK", "en")
    }
}

maipanelApp {
    commonProguardFile.set(layout.projectDirectory.file("proguard-rules.pro"))
    extraProguardFilesByBuildType.set(mapOf("debug" to listOf("proguard-debug.pro")))
    releaseAbiSizeLimitMiB.set(16.0)
    releaseUniversalSizeLimitMiB.set(52.0)
}

dependencies {
    add("releaseManifestTool", project(":core:contract"))
    // :app 依赖 :core:testing 以外的全部 core 模块与全部 feature 模块（docs/ARCHITECTURE.md §5.2）。
    implementation(project(":core:common"))
    implementation(project(":core:contract"))
    implementation(project(":core:network"))
    implementation(project(":core:data"))
    implementation(project(":core:session"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":core:form"))
    implementation(project(":core:navigation"))
    implementation(project(":feature:apps:bot-settings"))
    implementation(project(":feature:apps:chat"))
    implementation(project(":feature:apps:learning"))
    implementation(project(":feature:apps:logs"))
    implementation(project(":feature:apps:memory"))
    implementation(project(":feature:apps:model-manager"))
    implementation(project(":feature:apps:reasoning"))
    implementation(project(":feature:panel:connection"))
    implementation(project(":feature:panel:home"))
    implementation(project(":feature:panel:settings"))

    // 平台与界面能力；Compose 基础依赖由 maipanel.android.compose 提供。
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)
    implementation(libs.okhttp)

    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.junit)
    testImplementation(libs.konsist)
}
