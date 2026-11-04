plugins {
    id("maipanel.android.feature")
}

@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
roborazzi {
    // 截图基线随源码入 git（docs/ARCHITECTURE.md §13 的界面测试行）。
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
    separateOutputDirs.set(true)
}
