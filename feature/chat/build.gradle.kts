plugins {
    id("maipanel.android.feature")
}

// 聊天骨架不发起网络请求，也不引用会话与网络类型；架构测试检查这两点（docs/ARCHITECTURE.md §10.2）。

@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
roborazzi {
    // 截图基线随源码入 git（docs/ARCHITECTURE.md §13 的界面测试行）。
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
    separateOutputDirs.set(true)
}
