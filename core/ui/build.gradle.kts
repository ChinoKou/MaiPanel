plugins {
    id("maipanel.android.library")
    id("maipanel.android.compose")
}

dependencies {
    // ApiError 与 MaiRiskLevel 出现在公开签名中。
    api(project(":core:common"))
    api(project(":core:designsystem"))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.core)
    // 链接打开把字符串转换成 Uri；String.toUri 的 KTX 扩展在这个构件里。
    implementation(libs.androidx.core.ktx)
    // Markdown 渲染与 Custom Tabs 只在 core:ui 内部使用（docs/ARCHITECTURE.md R10）。
    implementation(libs.markdown.renderer.m3)
    // `MaiMarkdown` 直接使用 markdown 渲染库解析出的 AST 类型；版本取渲染库声明的同一版本。
    implementation(libs.jetbrains.markdown)
    implementation(libs.androidx.browser)
    // 编辑器的语法高亮只在本模块内部使用（docs/ARCHITECTURE.md R10）。
    implementation(libs.codehighlight.parser)
    // 图片加载器与动图解码器只在本模块内部使用；内联字节不需要网络构件（docs/ARCHITECTURE.md R10）。
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    // 图表库只在 core:ui 的图表封装内部出现（docs/ARCHITECTURE.md R10）。
    implementation(libs.vico.compose.m3)
    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
}
