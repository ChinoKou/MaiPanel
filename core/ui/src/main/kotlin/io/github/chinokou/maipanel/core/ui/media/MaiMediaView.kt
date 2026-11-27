package io.github.chinokou.maipanel.core.ui.media

import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import coil3.ColorImage
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R

/**
 * 媒体查看（docs/ARCHITECTURE.md §11.5、§11.6 第 11 条）。
 *
 * 内联字节直接交给 Coil 解码，会话路径形式交给 `app/platform/image` 注册的加载器按当前会话加载，
 * 支持缩放查看；无法解码时显示占位与原因。复制由调用方提供：剪贴板必须经调用方的敏感剪贴板
 * （docs/ARCHITECTURE.md §9.2 第 2 条），本组件不接触凭证。
 *
 * @param source 媒体来源。
 * @param modifier 修饰符。
 * @param onCopy 复制回调；为空时不显示复制按钮。
 */
@Composable
public fun MaiMediaView(
    source: MediaSource,
    modifier: Modifier = Modifier,
    onCopy: (() -> Unit)? = null,
) {
    when (source) {
        is MediaSource.Inline -> MediaImage(source = source, model = source.bytes, modifier = modifier, onCopy = onCopy)
        is MediaSource.SessionPath -> MediaImage(source = source, model = source, modifier = modifier, onCopy = onCopy)
    }
}

/**
 * 紧凑图片缩略图组件：通过当前会话的 [LocalMaiImageLoader] 加载内联字节或会话路径图片，
 * 供聊天气泡、用户表情网格、监控时间线与推理详情复用，外部模块无需直接接触图片库类型。
 */
@Composable
public fun MaiMediaThumbnail(
    source: MediaSource,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    onError: ((String?) -> Unit)? = null,
) {
    val imageLoader: MaiImageLoader = LocalMaiImageLoader.current
    val model: Any =
        when (source) {
            is MediaSource.Inline -> source.bytes
            is MediaSource.SessionPath -> source
        }
    var failed: Boolean by remember(source) { mutableStateOf(false) }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = model,
            imageLoader = imageLoader.imageLoader,
            contentDescription = contentDescription ?: stringResource(R.string.mai_media_image_description),
            contentScale = contentScale,
            modifier = Modifier.fillMaxSize(),
            onState = { state ->
                when (state) {
                    is AsyncImagePainter.State.Error -> {
                        failed = true
                        onError?.invoke(state.result.throwable.message)
                    }

                    is AsyncImagePainter.State.Success -> {
                        failed = false
                    }

                    else -> {}
                }
            },
        )
        if (failed) {
            MaiIcon(
                ref = MaiIcons.Status.warning,
                contentDescription = null,
                tint = MaiColor.warning,
            )
        }
    }
}

@Composable
private fun MediaImage(
    source: MediaSource,
    model: Any,
    modifier: Modifier,
    onCopy: (() -> Unit)?,
) {
    val imageLoader: MaiImageLoader = LocalMaiImageLoader.current
    var scale: Float by remember(source) { mutableFloatStateOf(MIN_SCALE) }
    var offset: Offset by remember(source) { mutableStateOf(Offset.Zero) }
    var painterState: AsyncImagePainter.State? by remember(source) { mutableStateOf(null) }
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(MaiSpacing.page * MEDIA_HEIGHT_UNITS)
                    .clipToBounds()
                    .pointerInput(source) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                            offset = if (scale > MIN_SCALE) offset + pan else Offset.Zero
                        }
                    },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = model,
                imageLoader = imageLoader.imageLoader,
                contentDescription = stringResource(R.string.mai_media_image_description),
                contentScale = ContentScale.Fit,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                onState = { state -> painterState = state },
            )
            val state: AsyncImagePainter.State? = painterState
            if (state is AsyncImagePainter.State.Error) {
                MediaFailurePlaceholder(reason = state.result.throwable.message)
            }
        }
        if (onCopy != null) {
            Spacer(modifier = Modifier.height(MaiSpacing.field))
            MaiButton(
                text = stringResource(R.string.mai_media_copy_image),
                onClick = onCopy,
                style = MaiButtonStyle.Secondary,
            )
        }
    }
}

/** 无法解码时的占位与原因；原因来自图片加载器，可能为空。 */
@Composable
private fun MediaFailurePlaceholder(reason: String?) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(MaiSpacing.field),
        color = MaiColor.surfaceVariant,
        contentColor = MaiColor.content,
    ) {
        Column(
            modifier = Modifier.padding(MaiSpacing.page).semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiIcon(ref = MaiIcons.Status.warning, contentDescription = null, tint = MaiColor.warning)
            MaiText(text = stringResource(R.string.mai_media_image_failed), role = MaiTextRole.Body)
            if (!reason.isNullOrBlank()) {
                MaiText(
                    text = stringResource(R.string.mai_media_image_failed_reason, reason),
                    role = MaiTextRole.Caption,
                )
            }
        }
    }
}

/** 缩放下限。 */
private const val MIN_SCALE: Float = 1f

/** 缩放上限。 */
private const val MAX_SCALE: Float = 4f

/** 图片区高度以页面外边距为单位。 */
private const val MEDIA_HEIGHT_UNITS: Int = 12

@MaiPreviews
@Composable
private fun MaiMediaViewPreview() {
    val loader: MaiImageLoader = previewImageLoader(success = true)
    MaiPreviewSurface {
        CompositionLocalProvider(LocalMaiImageLoader provides loader) {
            MaiMediaView(
                source = MediaSource.Inline(bytes = byteArrayOf(1, 2, 3), contentType = "image/png"),
                onCopy = {},
            )
        }
    }
}

@MaiPreviews
@Composable
private fun MaiMediaViewFailurePreview() {
    val loader: MaiImageLoader = previewImageLoader(success = false)
    MaiPreviewSurface {
        CompositionLocalProvider(LocalMaiImageLoader provides loader) {
            MaiMediaView(
                source = MediaSource.Inline(bytes = byteArrayOf(1, 2, 3), contentType = "image/png"),
                onCopy = {},
            )
        }
    }
}

/** 预览用的图片加载器：拦截请求并直接返回一张色块或一次失败。 */
@Composable
private fun previewImageLoader(success: Boolean): MaiImageLoader {
    val context = LocalContext.current.applicationContext
    return remember(context, success) {
        MaiImageLoader(
            ImageLoader
                .Builder(context)
                .components {
                    add(
                        Interceptor { chain ->
                            if (success) {
                                SuccessResult(
                                    image = ColorImage(color = PREVIEW_IMAGE_COLOR, width = 480, height = 270),
                                    request = chain.request,
                                )
                            } else {
                                ErrorResult(
                                    image = null,
                                    request = chain.request,
                                    throwable = IllegalStateException("不支持的图片格式"),
                                )
                            }
                        },
                    )
                }.build(),
        )
    }
}

/** 预览色块的颜色（ARGB）。 */
private const val PREVIEW_IMAGE_COLOR: Int = 0xFF4C8BF5.toInt()
