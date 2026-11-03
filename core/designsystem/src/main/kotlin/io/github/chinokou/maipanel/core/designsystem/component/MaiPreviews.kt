package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewDynamicColors
import androidx.compose.ui.tooling.preview.PreviewFontScale
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewScreenSizes

/**
 * 组件的预览矩阵（docs/ARCHITECTURE.md §11.10 第 1 条）。
 *
 * 展开为浅色与深色、动态色彩、七档字号、六档窗口尺寸与中英两种语言。
 */
@PreviewLightDark
@PreviewDynamicColors
@PreviewFontScale
@PreviewScreenSizes
@Preview(name = "中文", locale = "zh-rCN")
@Preview(name = "English", locale = "en")
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.BINARY)
public annotation class MaiPreviews
