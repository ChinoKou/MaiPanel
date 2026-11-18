plugins {
    id("maipanel.jvm.library")
}

dependencies {
    api(project(":core:testing:fixtures"))
    // ApiMethod 的公开签名含 EnvelopeKind，因此用 api 暴露。
    api(project(":core:contract"))
    // FakeTokenVault 的公开签名含 TokenVault、CredentialRef 与 Secret。
    api(project(":core:security"))
    // InMemoryProfileStore 的公开签名含 ProfileStore、BackendProfile 与 ProfileId。
    api(project(":core:data"))
    // FakeLocalNetworkGate 的公开签名含 LocalNetworkGate、LocalNetworkAccess 与 ServerEndpoint。
    api(project(":core:session"))
    // LiveMaiBot 的公开签名含 ServerEndpoint、Secret 与 BackendSession；测试代码经本模块取得实机测试设施。
    api(project(":core:liveinstance"))
    // FakeMaiBotServer 的公开签名含 RecordedRequest、HttpUrl 与 HandshakeCertificates；MockWebServer 是私有字段。
    api(libs.mockwebserver3)
    api(libs.okhttp)
    api(libs.okhttp.tls)
    // FakeAppDispatchers 的公开签名含 AppDispatchers，RecordingLogger 实现 Logger，因此用 api 暴露。
    api(project(":core:common"))
    // TestSessionEnvironment 的公开签名含 TestScope，MainDispatcherRule 的公开属性是 TestDispatcher 与 TestWatcher。
    api(libs.kotlinx.coroutines.test)
    api(libs.junit)
    implementation(libs.classgraph)
    implementation(libs.retrofit)
    testImplementation(libs.kotlinx.coroutines.test)
}
