plugins {
    id("maipanel.android.application")
    id("maipanel.android.compose")
    // 外壳测试的目的地需要 @Serializable（NavKey 由 rememberNavBackStack 保存）。
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.chinokou.maipanel"

    defaultConfig {
        applicationId = "io.github.chinokou.maipanel"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    buildFeatures {
        // AppVersion 读取 BuildConfig.VERSION_NAME 与 VERSION_CODE（docs/ARCHITECTURE.md §5.1）。
        buildConfig = true
    }
    androidResources {
        // 语言列表由 values-* 目录生成；清单不手写 android:localeConfig（docs/ARCHITECTURE.md §12 第 2 条）。
        generateLocaleConfig = true
    }
}

dependencies {
    // :app 依赖 :core:testing 以外的全部 core 模块与全部 feature 模块（docs/ARCHITECTURE.md §5.2）。
    implementation(project(":core:common"))
    implementation(project(":core:contract"))
    implementation(project(":core:security"))
    implementation(project(":core:network"))
    implementation(project(":core:data"))
    implementation(project(":core:session"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":core:form"))
    implementation(project(":core:navigation"))
    implementation(project(":feature:connection"))
    implementation(project(":feature:expert"))
    implementation(project(":feature:overview"))
    implementation(project(":feature:settings"))

    // 平台与界面能力；Compose 基础依赖由 maipanel.android.compose 提供。
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.datastore.core)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    // 图标库由 :app 与设计系统、core:ui、core:form、core:navigation 声明（R10）。
    implementation(libs.androidx.compose.material.icons.core)

    testImplementation(project(":core:testing"))
    testImplementation(libs.hilt.android.testing)
    // Hilt 的测试处理器生成 TestComponentDataSupplier（单元测试在 Robolectric 下运行）。
    kspTest(libs.hilt.compiler)
    testImplementation(libs.androidx.lifecycle.runtime.testing)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.junit)
    testImplementation(libs.konsist)
}

@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
roborazzi {
    // 截图基线随源码入 git（docs/ARCHITECTURE.md §13 的界面测试行）。
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
    separateOutputDirs.set(true)
}
