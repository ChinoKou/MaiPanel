plugins {
    id("maipanel.android.library")
    id("maipanel.android.compose")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    // 能力区域描述的图标是 MaiIconRef，出现在公开签名中（docs/ARCHITECTURE.md §5.2、§11.4）。
    api(project(":core:common"))
    // NavKey、NavEntry、SceneStrategy 与 ViewModelStoreOwner 出现在公开签名中。
    api(libs.androidx.navigation3.runtime)
    api(libs.androidx.navigation3.ui)
    api(libs.kotlinx.serialization.core)
    api(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // 自适应导航库只在模块内部使用，feature 的编译类路径看不到它（docs/ARCHITECTURE.md R10）。
    implementation(libs.androidx.compose.material3.adaptive.navigation3)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
}
