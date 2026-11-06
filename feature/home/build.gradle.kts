plugins {
    id("maipanel.android.feature")
}

dependencies {
    // Route 以 repeatOnLifecycle 收集状态轮询（docs/ARCHITECTURE.md §11.6 第 1 条）。
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // 编辑态用 BackHandler 让返回键等同"取消"（docs/ARCHITECTURE.md §11.2）。
    implementation(libs.androidx.activity.compose)
    // 界面测试用官方 TestLifecycleOwner 驱动生命周期，测试替身不自建。
    testImplementation(libs.androidx.lifecycle.runtime.testing)
}

@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
roborazzi {
    // 截图基线随源码入 git（docs/ARCHITECTURE.md §13 的界面测试行）。
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
    separateOutputDirs.set(true)
}
