package io.github.chinokou.maipanel.core.ui.media

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R

/**
 * 全屏图片灯箱对话框：支持双指缩放、拖拽平移、双击复位与可选保存到本机回调。
 */
@Composable
public fun MaiImageLightboxDialog(
    source: MediaSource,
    onDismiss: () -> Unit,
    title: String = "",
    onSave: (() -> Unit)? = null,
) {
    val imageLoader: MaiImageLoader = LocalMaiImageLoader.current
    var scale by remember(source) { mutableFloatStateOf(1f) }
    var offset by remember(source) { mutableStateOf(Offset.Zero) }
    val model: Any =
        when (source) {
            is MediaSource.Inline -> source.bytes
            is MediaSource.SessionPath -> source
        }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaiColor.background.copy(alpha = 0.96f)),
        ) {
            AsyncImage(
                model = model,
                imageLoader = imageLoader.imageLoader,
                contentDescription = title.ifBlank { stringResource(R.string.mai_media_image_description) },
                contentScale = ContentScale.Fit,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .pointerInput(source) {
                            detectTapGestures(
                                onDoubleTap = {
                                    scale = if (scale > 1.1f) 1f else 2.2f
                                    offset = Offset.Zero
                                },
                            )
                        }.pointerInput(source) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale: Float = (scale * zoom).coerceIn(1f, 5f)
                                scale = nextScale
                                offset = if (nextScale > 1f) offset + pan else Offset.Zero
                            }
                        }.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
            )
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiIconButton(
                    icon = MaiIcons.Navigation.close,
                    contentDescription = stringResource(R.string.mai_lightbox_close),
                    onClick = onDismiss,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
                if (title.isNotBlank()) {
                    MaiText(
                        text = title,
                        role = MaiTextRole.Label,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Box(modifier = Modifier.weight(1f))
                }
                if (scale > 1.05f) {
                    MaiButton(
                        text = stringResource(R.string.mai_lightbox_reset),
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        },
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
                if (onSave != null) {
                    MaiButton(
                        text = stringResource(R.string.mai_lightbox_save),
                        onClick = onSave,
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Small,
                        icon = MaiIcons.Action.download,
                    )
                }
            }
        }
    }
}
