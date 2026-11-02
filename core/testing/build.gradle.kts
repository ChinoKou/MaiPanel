plugins {
    id("maipanel.jvm.library")
}

dependencies {
    // ApiMethod 的公开签名含 EnvelopeKind，因此用 api 暴露。
    api(project(":core:contract"))
    implementation(project(":core:common"))
    implementation(libs.classgraph)
    implementation(libs.retrofit)
}
