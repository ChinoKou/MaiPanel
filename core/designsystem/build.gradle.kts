plugins {
    id("maipanel.android.library")
    id("maipanel.android.compose")
}

dependencies {
    // 图标标识 MaiIconRef 出现在公开签名中（docs/ARCHITECTURE.md §5.2、§11.4）。
    api(project(":core:common"))
    // Material3 与图标库只由 core:designsystem、core:ui、core:form、core:navigation 与 :app 声明（R10）。
    implementation(libs.androidx.compose.material3)
}

@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
roborazzi {
    // 截图基线随源码入 git（docs/ARCHITECTURE.md §13 的界面测试行）。
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
    separateOutputDirs.set(true)
}
