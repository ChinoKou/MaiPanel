plugins {
    id("maipanel.android.feature")
}

dependencies {
    // 凭证展示页读取 Secret（docs/ARCHITECTURE.md §5.2 中 :feature:connection 的例外）。
    implementation(project(":core:security"))
    // 本地网络授权用 rememberLauncherForActivityResult 请求权限（docs/ARCHITECTURE.md §6.7 第 1 条）。
    implementation(libs.androidx.activity.compose)
}
