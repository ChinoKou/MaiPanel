package io.github.chinokou.maipanel.core.ui.media

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** 灯箱单张图片条目描述（支持高清原图/动图与首帧缩略图占位）。 */
public data class MaiLightboxItem(
    public val source: MediaSource,
    public val previewSource: MediaSource? = null,
    public val title: String = "",
    public val subtitle: String = "",
    public val suggestedFileName: String = "",
    public val mimeType: String? = null,
)

/**
 * 单图全屏灯箱对话框：支持以触点为中心的双击缩放、双指缩放平移边界约束、
 * 下拉关闭手势、单击沉浸切换与一键无损保存到系统相册（含 GIF 动图）。
 */
@Composable
public fun MaiImageLightboxDialog(
    source: MediaSource,
    onDismiss: () -> Unit,
    title: String = "",
    onSave: (() -> Unit)? = null,
    previewSource: MediaSource? = null,
    suggestedFileName: String = "",
    mimeType: String? = null,
) {
    val item =
        remember(source, previewSource, title, suggestedFileName, mimeType) {
            MaiLightboxItem(
                source = source,
                previewSource = previewSource,
                title = title,
                suggestedFileName = suggestedFileName,
                mimeType = mimeType,
            )
        }
    MaiImageGalleryLightbox(
        items = listOf(item),
        initialIndex = 0,
        onDismiss = onDismiss,
        onCustomSave = onSave?.let { custom -> { _ -> custom() } },
    )
}

/**
 * 多图全屏相册灯箱：支持 `HorizontalPager` 流畅左右滑页、双指与双击缩放、下拉关闭、
 * 单击沉浸与内置原图无损保存到系统相册（`Pictures/MaiPanel`），可选附加底部快捷操作栏。
 */
@Composable
public fun MaiImageGalleryLightbox(
    items: List<MaiLightboxItem>,
    initialIndex: Int,
    onDismiss: () -> Unit,
    onPageChanged: ((Int) -> Unit)? = null,
    onCustomSave: ((Int) -> Unit)? = null,
    bottomActions: (@Composable RowScope.(index: Int, item: MaiLightboxItem) -> Unit)? = null,
) {
    if (items.isEmpty()) return

    val context = LocalContext.current
    val imageLoader: MaiImageLoader = LocalMaiImageLoader.current
    val scope = rememberCoroutineScope()
    val safeInitialIndex = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitialIndex, pageCount = { items.size })

    var chromeVisible by remember { mutableStateOf(true) }
    var dismissProgress by remember { mutableFloatStateOf(0f) }
    var saving by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastIsError by remember { mutableStateOf(false) }

    val savedText = stringResource(R.string.mai_lightbox_saved)
    val saveFailedText = stringResource(R.string.mai_lightbox_save_failed)

    LaunchedEffect(pagerState.currentPage) {
        onPageChanged?.invoke(pagerState.currentPage)
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2_600L)
            toastMessage = null
        }
    }

    val currentIndex = pagerState.currentPage.coerceIn(0, items.lastIndex)
    val currentItem = items[currentIndex]

    fun triggerSaveCurrent() {
        if (onCustomSave != null) {
            onCustomSave(currentIndex)
            return
        }
        if (saving) return
        saving = true
        scope.launch {
            try {
                val raw = imageLoader.loadRawBytes(currentItem.source)
                if (raw == null || raw.bytes.isEmpty()) {
                    toastIsError = true
                    toastMessage = saveFailedText
                } else {
                    val fileName =
                        currentItem.suggestedFileName
                            .ifBlank { currentItem.title }
                            .ifBlank { "maipanel_${System.currentTimeMillis()}" }
                    val ok =
                        saveImageToGallery(
                            context = context,
                            bytes = raw.bytes,
                            suggestedFileName = fileName,
                            mimeType = currentItem.mimeType ?: raw.contentType,
                        )
                    toastIsError = !ok
                    toastMessage = if (ok) savedText else saveFailedText
                }
            } finally {
                saving = false
            }
        }
    }

    val backdropAlpha = (1f - dismissProgress * 0.72f).coerceIn(0.18f, 1f)

    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = backdropAlpha)),
        ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                pageSpacing = 12.dp,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                ZoomableGalleryPage(
                    item = items[page],
                    imageLoader = imageLoader,
                    isActivePage = page == pagerState.currentPage,
                    onTap = { chromeVisible = !chromeVisible },
                    onDismissProgressChange = { progress -> dismissProgress = progress },
                    onDismiss = onDismiss,
                )
            }

            // 顶部渐变控制栏
            AnimatedVisibility(
                visible = chromeVisible && dismissProgress < 0.05f,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                                ),
                            ).statusBarsPadding()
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
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        val headerTitle =
                            if (items.size > 1) {
                                "${currentIndex + 1} / ${items.size}" +
                                    currentItem.title
                                        .takeIf(String::isNotBlank)
                                        ?.let { " · $it" }
                                        .orEmpty()
                            } else {
                                currentItem.title
                            }
                        if (headerTitle.isNotBlank()) {
                            MaiText(
                                text = headerTitle,
                                role = MaiTextRole.Label,
                                tone = MaiTextTone.ScreenContent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (currentItem.subtitle.isNotBlank()) {
                            MaiText(
                                text = currentItem.subtitle,
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.ScreenSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    MaiButton(
                        text =
                            if (saving) {
                                stringResource(R.string.mai_lightbox_saving)
                            } else {
                                stringResource(R.string.mai_lightbox_save)
                            },
                        onClick = ::triggerSaveCurrent,
                        enabled = !saving,
                        icon = MaiIcons.Action.download,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
            }

            // 底部快捷操作栏（可选）
            if (bottomActions != null) {
                AnimatedVisibility(
                    visible = chromeVisible && dismissProgress < 0.05f,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                                    ),
                                ).navigationBarsPadding()
                                .padding(horizontal = MaiSpacing.page, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        bottomActions(currentIndex, currentItem)
                    }
                }
            }

            // 保存状态轻量气泡
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            bottom = if (bottomActions != null) 72.dp else 28.dp,
                            start = MaiSpacing.page,
                            end = MaiSpacing.page,
                        ),
            ) {
                toastMessage?.let { msg ->
                    Box(
                        modifier =
                            Modifier
                                .clip(MaiShape.pill)
                                .background(
                                    if (toastIsError) {
                                        MaiColor.danger.copy(alpha = 0.92f)
                                    } else {
                                        Color(0xE622252A)
                                    },
                                ).padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        MaiText(
                            text = msg,
                            role = MaiTextRole.Caption,
                            tone = if (toastIsError) MaiTextTone.OnDanger else MaiTextTone.ScreenContent,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableGalleryPage(
    item: MaiLightboxItem,
    imageLoader: MaiImageLoader,
    isActivePage: Boolean,
    onTap: () -> Unit,
    onDismissProgressChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val scaleAnim = remember(item.source) { Animatable(1f) }
    val offsetAnim = remember(item.source) { Animatable(Offset.Zero, Offset.VectorConverter) }
    val dismissOffsetY = remember(item.source) { Animatable(0f) }
    var fullImageLoaded by remember(item.source) { mutableStateOf(false) }

    // 离开当前页时静默重置缩放状态
    LaunchedEffect(isActivePage) {
        if (!isActivePage && (scaleAnim.value != 1f || offsetAnim.value != Offset.Zero)) {
            scaleAnim.snapTo(1f)
            offsetAnim.snapTo(Offset.Zero)
            dismissOffsetY.snapTo(0f)
        }
    }

    fun clampOffset(
        target: Offset,
        scale: Float,
    ): Offset {
        if (scale <= 1f || containerSize.width <= 0 || containerSize.height <= 0) return Offset.Zero
        val maxX = ((containerSize.width * (scale - 1f)) / 2f).coerceAtLeast(0f)
        val maxY = ((containerSize.height * (scale - 1f)) / 2f).coerceAtLeast(0f)
        return Offset(
            x = target.x.coerceIn(-maxX, maxX),
            y = target.y.coerceIn(-maxY, maxY),
        )
    }

    val fullModel: Any =
        when (val src = item.source) {
            is MediaSource.Inline -> src.bytes
            is MediaSource.SessionPath -> src
        }
    val previewModel: Any? =
        when (val preview = item.previewSource) {
            null -> null
            is MediaSource.Inline -> preview.bytes
            is MediaSource.SessionPath -> preview
        }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .onSizeChanged { containerSize = it }
                .pointerInput(item.source) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { tapPos ->
                            scope.launch {
                                val current = scaleAnim.value
                                if (current > 1.15f) {
                                    launch {
                                        scaleAnim.animateTo(
                                            targetValue = 1f,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        )
                                    }
                                    launch {
                                        offsetAnim.animateTo(
                                            targetValue = Offset.Zero,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        )
                                    }
                                } else {
                                    val targetScale = DOUBLE_TAP_ZOOM
                                    val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                                    val rawOffset = (center - tapPos) * (targetScale - 1f)
                                    val clamped = clampOffset(rawOffset, targetScale)
                                    launch {
                                        scaleAnim.animateTo(
                                            targetValue = targetScale,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        )
                                    }
                                    launch {
                                        offsetAnim.animateTo(
                                            targetValue = clamped,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        )
                                    }
                                }
                            }
                        },
                    )
                }.pointerInput(item.source) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var isDismissDragging = false
                        var isMultiTouch = false
                        var touchSlopExceeded = false
                        var accumulatedX = 0f
                        var accumulatedY = 0f
                        val touchSlop = viewConfiguration.touchSlop

                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                isMultiTouch = true
                                isDismissDragging = false
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val prevScale = scaleAnim.value
                                val nextScale = (prevScale * zoomChange).coerceIn(0.85f, MAX_ZOOM)
                                val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                                val zoomFactor = if (prevScale > 0f) nextScale / prevScale else 1f
                                val rawOffset =
                                    if (nextScale > 1f) {
                                        val focalDelta = (centroid - center) * (1f - zoomFactor)
                                        offsetAnim.value * zoomFactor + panChange + focalDelta
                                    } else {
                                        Offset.Zero
                                    }
                                val clamped = clampOffset(rawOffset, nextScale.coerceAtLeast(1f))
                                scope.launch {
                                    scaleAnim.snapTo(nextScale)
                                    offsetAnim.snapTo(clamped)
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            } else if (pressedCount == 1 && !isMultiTouch) {
                                val panChange = event.calculatePan()
                                val currentScale = scaleAnim.value
                                if (currentScale > 1.01f) {
                                    // 放大态：在边界内消耗拖动，触及左右边缘时放行给外层 HorizontalPager 切页
                                    val candidate = offsetAnim.value + panChange
                                    val clamped = clampOffset(candidate, currentScale)
                                    val hitHorizontalEdge =
                                        abs(panChange.x) > abs(panChange.y) &&
                                            abs(clamped.x - offsetAnim.value.x) < 0.5f &&
                                            abs(panChange.x) > 1f
                                    if (!hitHorizontalEdge) {
                                        scope.launch { offsetAnim.snapTo(clamped) }
                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) change.consume()
                                        }
                                    }
                                } else {
                                    // 1x 状态：横向滑动留给 HorizontalPager，仅纵向拖动触发下拉关闭
                                    accumulatedX += panChange.x
                                    accumulatedY += panChange.y
                                    if (!touchSlopExceeded &&
                                        (abs(accumulatedX) > touchSlop || abs(accumulatedY) > touchSlop)
                                    ) {
                                        touchSlopExceeded = true
                                        isDismissDragging = abs(accumulatedY) > abs(accumulatedX) * 1.15f && accumulatedY > 0f
                                    }
                                    if (isDismissDragging) {
                                        val nextY = (dismissOffsetY.value + panChange.y).coerceAtLeast(0f)
                                        val progress = (nextY / 420f).coerceIn(0f, 1f)
                                        onDismissProgressChange(progress)
                                        scope.launch { dismissOffsetY.snapTo(nextY) }
                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) change.consume()
                                        }
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        // 松手后执行弹性复位或关闭
                        if (isDismissDragging) {
                            if (dismissOffsetY.value > 220f) {
                                onDismissProgressChange(1f)
                                onDismiss()
                            } else {
                                onDismissProgressChange(0f)
                                scope.launch {
                                    dismissOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            }
                        } else if (scaleAnim.value < 1f || scaleAnim.value > MAX_SETTLED_ZOOM) {
                            val settledScale = scaleAnim.value.coerceIn(1f, MAX_SETTLED_ZOOM)
                            val settledOffset = clampOffset(offsetAnim.value, settledScale)
                            scope.launch {
                                launch {
                                    scaleAnim.animateTo(
                                        targetValue = settledScale,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                                launch {
                                    offsetAnim.animateTo(
                                        targetValue = settledOffset,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            }
                        }
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        val dismissFraction = (dismissOffsetY.value / 420f).coerceIn(0f, 1f)
        val dismissScale = 1f - dismissFraction * 0.24f
        val effectiveScale = scaleAnim.value * dismissScale
        val imageModifier =
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = effectiveScale
                    scaleY = effectiveScale
                    translationX = offsetAnim.value.x
                    translationY = offsetAnim.value.y + dismissOffsetY.value
                }

        if (previewModel != null && !fullImageLoaded) {
            AsyncImage(
                model = previewModel,
                imageLoader = imageLoader.imageLoader,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = imageModifier,
            )
        }

        AsyncImage(
            model = fullModel,
            imageLoader = imageLoader.imageLoader,
            contentDescription = item.title.ifBlank { stringResource(R.string.mai_media_image_description) },
            contentScale = ContentScale.Fit,
            onState = { state ->
                fullImageLoaded = state is AsyncImagePainter.State.Success
            },
            modifier = imageModifier,
        )

        if (!fullImageLoaded) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.72f),
                strokeWidth = 2.dp,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

private const val DOUBLE_TAP_ZOOM: Float = 2.5f
private const val MAX_SETTLED_ZOOM: Float = 5.0f
private const val MAX_ZOOM: Float = 5.5f
