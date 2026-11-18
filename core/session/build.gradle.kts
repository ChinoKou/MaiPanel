plugins {
    id("maipanel.jvm.library")
}

dependencies {
    // SessionState 含 CoreVersion 与 CoreSupport，SessionController 的方法返回 ApiResult、接收 BackendProfile。
    api(project(":core:common"))
    api(project(":core:contract"))
    api(project(":core:data"))
    api(project(":core:network"))
    // TokenVault 与 Secret 只在实现内部使用，调用方经 core:network 已能取得 Secret。
    implementation(project(":core:security"))
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
