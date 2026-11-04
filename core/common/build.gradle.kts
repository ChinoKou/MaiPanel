plugins {
    id("maipanel.jvm.library")
}

dependencies {
    // AppDispatchers 的公开签名含 CoroutineDispatcher，调用方编译时需要该类型。
    api(libs.kotlinx.coroutines.core)
    // DraftScope 是 javax.inject 的限定符注解，依赖注入的消费方编译时需要该类型。
    api(libs.javax.inject)
    // 锁定判定的单元测试用 core:testing 的 FakeMonotonicClock（docs/ARCHITECTURE.md §13 第 2 条）。
    testImplementation(project(":core:testing"))
}
