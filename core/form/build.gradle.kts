plugins {
    id("maipanel.android.library")
    id("maipanel.android.compose")
}

dependencies {
    // FieldPath、JsonElement 与 ApiError 出现在公开签名中。
    api(project(":core:common"))
    api(project(":core:contract"))
    api(project(":core:designsystem"))
    api(project(":core:ui"))
    // 密码字段的输入以 Secret 持有，提交时才编码。
    implementation(project(":core:security"))
    implementation(libs.androidx.compose.material3)
    testImplementation(project(":core:testing"))
}
