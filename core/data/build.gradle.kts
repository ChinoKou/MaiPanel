plugins {
    id("maipanel.jvm.library")
}

dependencies {
    // BackendProfile 与 ProfileStore 的公开签名含 ServerEndpoint、TrustPolicy 与 CredentialRef。
    api(project(":core:common"))
    api(project(":core:security"))
    api(project(":core:network"))
    // DataStore 只在 DataStoreProfileStore 的实现内部使用。
    implementation(libs.androidx.datastore.core)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
}
