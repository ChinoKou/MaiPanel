package io.github.chinokou.maipanel.core.ui.media

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.ui.R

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
