plugins {
    id("maipanel.android.feature")
}

dependencies {
    // 本地网络授权用 rememberLauncherForActivityResult 请求权限（docs/ARCHITECTURE.md §6.7 第 1 条）。
    implementation(libs.androidx.activity.compose)
}
