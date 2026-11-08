plugins {
    id("maipanel.jvm.library")
}

dependencies {
    // ServerEndpoint、BackendSession 等值类型与 ApiResult 家族出现在公开 API 中。
    api(project(":core:common"))
    // SecretProvider 的公开签名含 Secret。
    api(project(":core:security"))
    // Api 接口与 DTO 只在实现内部使用，调用方经 BackendSession.api(...) 取得实例。
    api(project(":core:contract"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.okhttp)
    implementation(libs.okhttp.tls)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.retrofit.converter.scalars)
    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
