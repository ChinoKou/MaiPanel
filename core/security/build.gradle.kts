plugins {
    id("maipanel.jvm.library")
}

dependencies {
    // SecretSerializer 的公开签名含 KSerializer，调用方需要该类型。
    api(libs.kotlinx.serialization.json)
}
