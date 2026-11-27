package io.github.chinokou.maipanel.core.ui.media

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusLed
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 会话头像组件（docs/ARCHITECTURE.md §11.5）。
 *
 * 支持 [MediaSource.SessionPath] 与 [MediaSource.Inline]；当来源为空、返回 204 无头像或加载失败时，
 * 静默呈现首字母或图标后备占位，形状自动跟随当前主题的 [MaiShape.field]。
 */
@Composable
public fun MaiAvatarImage(
    source: MediaSource?,
    fallbackLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    fallbackIcon: MaiIconRef? = null,
    statusLedActive: Boolean? = null,
    statusLedColor: Color = MaiColor.success,
    accentTint: Color = MaiColor.accent,
) {
    val imageLoader: MaiImageLoader = LocalMaiImageLoader.current
    var loaded by remember(source) { mutableStateOf(false) }
    var failed by remember(source) { mutableStateOf(false) }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .clip(MaiShape.field)
                    .background(accentTint.copy(alpha = 0.14f), MaiShape.field)
                    .border(1.dp, MaiColor.border.copy(alpha = 0.7f), MaiShape.field),
            contentAlignment = Alignment.Center,
        ) {
            if (!loaded || failed || source == null) {
                val initial: String = fallbackLabel.trim().take(1).uppercase()
                if (initial.isNotEmpty()) {
                    MaiText(
                        text = initial,
                        role = MaiTextRole.Label,
                        tone = MaiTextTone.AccentText,
                    )
                } else if (fallbackIcon != null) {
                    MaiIcon(
                        ref = fallbackIcon,
                        contentDescription = null,
                        tint = accentTint,
                        modifier = Modifier.size(size * 0.52f),
                    )
                }
            }
            if (source != null && !failed) {
                val model: Any =
                    when (source) {
                        is MediaSource.Inline -> source.bytes
                        is MediaSource.SessionPath -> source
                    }
                AsyncImage(
                    model = model,
                    imageLoader = imageLoader.imageLoader,
                    contentDescription = fallbackLabel.ifBlank { null },
                    contentScale = ContentScale.Crop,
                    onState = { state ->
                        when (state) {
                            is AsyncImagePainter.State.Success -> {
                                loaded = true
                                failed = false
                            }

                            is AsyncImagePainter.State.Error -> {
                                loaded = false
                                failed = true
                            }

                            else -> {}
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (statusLedActive != null) {
            MaiStatusLed(
                active = statusLedActive,
                activeColor = statusLedColor,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp),
            )
        }
    }
}
