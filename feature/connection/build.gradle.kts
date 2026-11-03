plugins {
    id("maipanel.android.feature")
}

dependencies {
    // 凭证展示页读取 Secret（docs/ARCHITECTURE.md §5.2 中 :feature:connection 的例外）。
    implementation(project(":core:security"))
    // 本地网络授权用 rememberLauncherForActivityResult 请求权限（docs/ARCHITECTURE.md §6.7 第 1 条）。
    implementation(libs.androidx.activity.compose)
}

@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
roborazzi {
    // 截图基线随源码入 git（docs/ARCHITECTURE.md §13 的界面测试行）。
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
    separateOutputDirs.set(true)
}
