package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

/** 预览样本的统一外壳：项目主题与页面底色，四周留出页面边距。 */
@Composable
internal fun MaiPreviewSurface(content: @Composable () -> Unit) {
    MaiTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaiColor.background,
            contentColor = MaiColor.content,
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(MaiSpacing.page),
            ) {
                content()
            }
        }
    }
}
