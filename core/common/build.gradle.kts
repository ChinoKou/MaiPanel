plugins {
    id("maipanel.jvm.library")
}

dependencies {
    // AppDispatchers 的公开签名含 CoroutineDispatcher，调用方编译时需要该类型。
    api(libs.kotlinx.coroutines.core)
    // 锁定判定的单元测试用 core:testing 的 FakeMonotonicClock（docs/ARCHITECTURE.md §13 第 2 条）。
    testImplementation(project(":core:testing"))
}
