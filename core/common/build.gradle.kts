plugins {
    id("maipanel.jvm.library")
}

dependencies {
    // AppDispatchers 的公开签名含 CoroutineDispatcher，调用方编译时需要该类型。
    api(libs.kotlinx.coroutines.core)
}
