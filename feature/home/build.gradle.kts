plugins {
    id("maipanel.android.feature")
}

dependencies {
    // Route 以 repeatOnLifecycle 收集状态轮询（docs/ARCHITECTURE.md §11.6 第 1 条）。
    implementation(libs.androidx.lifecycle.runtime.ktx)
}
