plugins {
    id("maipanel.jvm.library")
}

dependencies {
    // ApiMethod 的公开签名含 EnvelopeKind，因此用 api 暴露。
    api(project(":core:contract"))
    // FakeMaiBotServer 的公开签名含 RecordedRequest、HttpUrl 与 HandshakeCertificates；MockWebServer 是私有字段。
    api(libs.mockwebserver3)
    api(libs.okhttp)
    api(libs.okhttp.tls)
    implementation(project(":core:common"))
    implementation(libs.classgraph)
    implementation(libs.retrofit)
}
