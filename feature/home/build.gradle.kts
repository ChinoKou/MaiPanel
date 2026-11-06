plugins {
    id("maipanel.android.feature")
}

dependencies {
    // Route 以 repeatOnLifecycle 收集状态轮询（docs/ARCHITECTURE.md §11.6 第 1 条）。
    implementation(libs.androidx.lifecycle.runtime.ktx)
}

@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
roborazzi {
    // 截图基线随源码入 git（docs/ARCHITECTURE.md §13 的界面测试行）。
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
    separateOutputDirs.set(true)
}
