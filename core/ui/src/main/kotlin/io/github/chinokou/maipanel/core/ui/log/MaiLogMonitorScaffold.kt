package io.github.chinokou.maipanel.core.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiCodePreviewBox
import io.github.chinokou.maipanel.core.designsystem.component.MaiCodePreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSelect
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiSlider
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R
import io.github.chinokou.maipanel.core.ui.list.rememberScrollToBottomMetrics
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.core.ui.template.MaiMonitorTemplate
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

/**
 * 日志监控统一页面脚手架：收口实时日志与面板运行日志共用的示波屏交互、被动式自动跟随、
 * 顶部更早条目加载与阅读锚点保持、窄屏全出血与宽屏 64/36 双栏详情面板及底部详情浮层。
 *
 * @param title 顶栏标题。
 * @param onBack 返回回调；为顶层页面时传 `null`。
 * @param items 当前可见日志渲染项列表。
 * @param typography 示波屏排版配置。
 * @param searchQuery 当前关键词高亮词。
 * @param autoScroll 是否处于底部自动跟随模式。
 * @param scrollToBottomSignal 触发回到底部的递增信号。
 * @param pendingNewCount 暂停跟随时积压的新增日志数。
 * @param emptyText 日志列表为空时的提示文字。
 * @param onSetAutoScroll 切换自动跟随状态回调。
 * @param onJumpToBottom 点击回到底部按钮回调。
 * @param onSelectItem 点击某条日志打开详情回调。
 * @param hasSelectedDetail 当前是否已选中日志详情。
 * @param onClearSelectedDetail 清除日志详情回调。
 * @param detailContent 日志详情正文槽（仅在 [hasSelectedDetail] 为 true 时调用）。
 * @param modifier 修饰符。
 * @param topBarActions 顶栏右侧动作区。
 * @param filterBar 顶栏下方工具抽屉与状态横幅区。
 * @param emptyOverrideContent 当处于无实例或初始加载态时替代示波屏的全屏占位槽；为空时正常显示示波屏。
 * @param detailTitle 详情弹窗与宽屏右侧面板标题。
 * @param detailEmptyText 宽屏右侧未选中任何日志时的引导文案。
 * @param detailEmptyIcon 宽屏右侧未选中时的占位图标。
 * @param hasMoreOlder 是否存在更早的本地记录可向上滚动加载。
 * @param loadingOlder 是否正在加载更早记录。
 * @param onLoadOlder 向上滚动到顶部时加载更早记录回调。
 * @param prependedSequence 顶部插入更早记录的递增序号（用于保持滚动锚点不跳动）。
 * @param prependedAddedCount 本次顶部插入后新增的可见条数。
 * @param viewerTestTag 示波屏测试标记。
 * @param jumpButtonTag 回底按钮测试标记。
 * @param rowTagPrefix 日志行测试标记前缀。
 * @param detailSheetTag 窄屏详情浮层测试标记。
 */
@Composable
public fun MaiLogMonitorScaffold(
    title: String,
    onBack: (() -> Unit)?,
    items: List<LogRenderItem>,
    typography: LogViewerTypographyConfig,
    searchQuery: String,
    autoScroll: Boolean,
    scrollToBottomSignal: Long,
    pendingNewCount: Int,
    emptyText: String,
    onSetAutoScroll: (Boolean) -> Unit,
    onJumpToBottom: () -> Unit,
    onSelectItem: (LogRenderItem) -> Unit,
    hasSelectedDetail: Boolean,
    onClearSelectedDetail: () -> Unit,
    detailContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    topBarActions: @Composable RowScope.() -> Unit = {},
    filterBar: (@Composable () -> Unit)? = null,
    emptyOverrideContent: (@Composable () -> Unit)? = null,
    detailTitle: String = stringResource(R.string.mai_log_detail_title),
    detailEmptyText: String = stringResource(R.string.mai_log_detail_empty),
    detailEmptyIcon: MaiIconRef = MaiIcons.Domain.logs,
    hasMoreOlder: Boolean = false,
    loadingOlder: Boolean = false,
    onLoadOlder: (() -> Unit)? = null,
    prependedSequence: Long = 0L,
    prependedAddedCount: Int = 0,
    viewerTestTag: String? = null,
    jumpButtonTag: String = "",
    rowTagPrefix: String = "",
    detailSheetTag: String? = null,
) {
    val windowClass = currentMaiWindowClass()
    val listState: LazyListState = rememberLazyListState()
    val scrollMetrics by rememberScrollToBottomMetrics(listState = listState)
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var is2dUserScrolling by remember { mutableStateOf(false) }

    val isExpanded: Boolean = windowClass.width == MaiWidthClass.Expanded

    // 被动式自动跟随：处于底部且有新日志（含满容量滚动淘汰时的末尾条目变化）或手动触发回底时贴底
    val lastItemKey: String? = items.lastOrNull()?.key
    LaunchedEffect(items.size, lastItemKey, autoScroll, scrollToBottomSignal) {
        if (autoScroll && items.isNotEmpty()) {
            val targetIndex: Int = items.lastIndex
            isProgrammaticScroll = true
            try {
                listState.scrollToItem(targetIndex)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    // 顶部插入更早日志后按新增可见数补偿滚动索引，保持当前阅读位置稳定
    LaunchedEffect(prependedSequence) {
        if (prependedSequence > 0L && prependedAddedCount > 0 && items.isNotEmpty()) {
            val targetIndex: Int =
                (listState.firstVisibleItemIndex + prependedAddedCount)
                    .coerceIn(0, items.lastIndex)
            isProgrammaticScroll = true
            try {
                listState.scrollToItem(targetIndex, listState.firstVisibleItemScrollOffset)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    val currentAutoScroll by rememberUpdatedState(autoScroll)
    val currentItemCount by rememberUpdatedState(items.size)
    val currentOnSetAutoScroll by rememberUpdatedState(onSetAutoScroll)
    LaunchedEffect(listState) {
        snapshotFlow {
            (listState.isScrollInProgress || is2dUserScrolling) to scrollMetrics
        }.distinctUntilChanged()
            .collect { (userScrolling, metrics) ->
                if (userScrolling && !isProgrammaticScroll) {
                    if (currentAutoScroll && metrics.distanceItems > AUTO_SCROLL_DETACH_DISTANCE) {
                        currentOnSetAutoScroll(false)
                    } else if (!currentAutoScroll && metrics.isNearBottom && currentItemCount > 0) {
                        currentOnSetAutoScroll(true)
                    }
                }
            }
    }

    if (onLoadOlder != null) {
        val currentHasMoreOlder by rememberUpdatedState(hasMoreOlder)
        val currentLoadingOlder by rememberUpdatedState(loadingOlder)
        val currentOnLoadOlder by rememberUpdatedState(onLoadOlder)
        LaunchedEffect(listState) {
            snapshotFlow {
                Triple(
                    listState.firstVisibleItemIndex,
                    listState.firstVisibleItemScrollOffset,
                    listState.isScrollInProgress || is2dUserScrolling,
                )
            }.distinctUntilChanged()
                .collect { (firstIndex, firstOffset, userScrolling) ->
                    if (
                        !isProgrammaticScroll &&
                        userScrolling &&
                        firstIndex == 0 &&
                        firstOffset == 0 &&
                        !currentAutoScroll &&
                        currentHasMoreOlder &&
                        !currentLoadingOlder
                    ) {
                        currentOnLoadOlder()
                    }
                }
        }
    }

    MaiMonitorTemplate(
        title = title,
        onBack = onBack,
        modifier = modifier,
        topBarActions = topBarActions,
        flushFilterBar = true,
        filterBar = filterBar,
        content = {
            if (emptyOverrideContent != null) {
                emptyOverrideContent()
            } else if (isExpanded) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.section),
                ) {
                    MaiLogViewer(
                        items = items,
                        listState = listState,
                        typographyConfig = typography,
                        searchQuery = searchQuery,
                        jumpToBottomProgress = if (autoScroll) 0f else scrollMetrics.progress,
                        pendingNewCount = pendingNewCount,
                        emptyText = emptyText,
                        onSelectItem = onSelectItem,
                        onJumpToBottom = onJumpToBottom,
                        modifier =
                            Modifier
                                .weight(EXPANDED_VIEWER_WEIGHT)
                                .then(if (viewerTestTag != null) Modifier.testTag(viewerTestTag) else Modifier),
                        fullBleed = false,
                        onUserScrollActiveChanged = { active -> is2dUserScrolling = active },
                        jumpButtonTag = jumpButtonTag,
                        rowTagPrefix = rowTagPrefix,
                    )
                    Box(modifier = Modifier.weight(EXPANDED_DETAIL_WEIGHT)) {
                        if (hasSelectedDetail) {
                            MaiCard(
                                title = detailTitle,
                                headerTrailing = {
                                    MaiIconButton(
                                        icon = MaiIcons.Navigation.close,
                                        contentDescription = stringResource(R.string.mai_log_detail_close),
                                        onClick = onClearSelectedDetail,
                                        style = MaiButtonStyle.Text,
                                        size = MaiButtonSize.Small,
                                    )
                                },
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState()),
                                ) {
                                    detailContent()
                                }
                            }
                        } else {
                            MaiCard(modifier = Modifier.fillMaxSize()) {
                                MaiEmptyState(
                                    title = detailTitle,
                                    description = detailEmptyText,
                                    icon = detailEmptyIcon,
                                )
                            }
                        }
                    }
                }
            } else {
                MaiLogViewer(
                    items = items,
                    listState = listState,
                    typographyConfig = typography,
                    searchQuery = searchQuery,
                    jumpToBottomProgress = if (autoScroll) 0f else scrollMetrics.progress,
                    pendingNewCount = pendingNewCount,
                    emptyText = emptyText,
                    onSelectItem = onSelectItem,
                    onJumpToBottom = onJumpToBottom,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .then(if (viewerTestTag != null) Modifier.testTag(viewerTestTag) else Modifier),
                    fullBleed = true,
                    onUserScrollActiveChanged = { active -> is2dUserScrolling = active },
                    jumpButtonTag = jumpButtonTag,
                    rowTagPrefix = rowTagPrefix,
                )
            }
        },
    )

    if (!isExpanded) {
        MaiEditorSheet(
            visible = hasSelectedDetail,
            title = detailTitle,
            onDismiss = onClearSelectedDetail,
            confirmLabel = null,
            onConfirm = null,
            modifier = if (detailSheetTag != null) Modifier.testTag(detailSheetTag) else Modifier,
        ) {
            if (hasSelectedDetail) {
                detailContent()
            }
        }
    }
}

/**
 * 共用示波屏排版设置分组卡片：提供换行模式选择、字号与行距滑块以及可选恢复默认操作。
 */
@Composable
public fun MaiLogTypographySettingsCard(
    typography: LogViewerTypographyConfig,
    fontSizeRange: IntRange,
    lineSpacingRange: IntRange,
    onUpdateWrapMode: (LogTextWrapMode) -> Unit,
    onUpdateFontSizeSp: (Int) -> Unit,
    onUpdateLineSpacingDp: (Int) -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.mai_log_typography_card_title),
    accentColor: Color? = null,
    wrapSoftDescription: String? = null,
    wrapCompactDescription: String? = null,
    wrapScrollDescription: String? = null,
    recessedSliders: Boolean = false,
    canReset: Boolean = false,
    onReset: (() -> Unit)? = null,
    stateKeyPrefix: String = "mai_log_typography",
) {
    val wrapOptions: List<MaiChoiceOption> =
        listOf(
            MaiChoiceOption(
                id = LogTextWrapMode.Wrap.name,
                label = stringResource(R.string.mai_log_typography_wrap_soft),
                description = wrapSoftDescription,
            ),
            MaiChoiceOption(
                id = LogTextWrapMode.CompactPreview.name,
                label = stringResource(R.string.mai_log_typography_wrap_compact),
                description = wrapCompactDescription,
            ),
            MaiChoiceOption(
                id = LogTextWrapMode.SingleLineScroll.name,
                label = stringResource(R.string.mai_log_typography_wrap_scroll),
                description = wrapScrollDescription,
            ),
        )
    val fontSteps: Int = (fontSizeRange.last - fontSizeRange.first - 1).coerceAtLeast(0)
    val spacingSteps: Int = (lineSpacingRange.last - lineSpacingRange.first - 1).coerceAtLeast(0)

    MaiCard(
        title = title,
        accentColor = accentColor,
        headerTrailing =
            if (canReset && onReset != null) {
                {
                    MaiButton(
                        text = stringResource(R.string.mai_log_typography_reset),
                        onClick = onReset,
                        style = MaiButtonStyle.Text,
                        size = MaiButtonSize.Small,
                    )
                }
            } else {
                null
            },
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            MaiInlineSelect(
                title = stringResource(R.string.mai_log_typography_wrap_title),
                options = wrapOptions,
                selectedId = typography.wrapMode.name,
                onSelect = { selected ->
                    val mode: LogTextWrapMode =
                        LogTextWrapMode.entries.firstOrNull { it.name == selected } ?: LogTextWrapMode.Wrap
                    onUpdateWrapMode(mode)
                },
                stateKey = "${stateKeyPrefix}_wrap_mode",
            )
            if (recessedSliders) {
                MaiRecessedCard(
                    surfaceColor = MaiColor.surfaceSunken.copy(alpha = 0.35f),
                    contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = 6.dp),
                ) {
                    MaiSlider(
                        value = typography.fontSizeSp.toFloat(),
                        onValueChange = { raw ->
                            onUpdateFontSizeSp(raw.roundToInt().coerceIn(fontSizeRange.first, fontSizeRange.last))
                        },
                        range = fontSizeRange.first.toFloat()..fontSizeRange.last.toFloat(),
                        steps = fontSteps,
                        label = stringResource(R.string.mai_log_typography_font_size),
                        valueText = "${typography.fontSizeSp} sp",
                        framed = false,
                    )
                    MaiDivider()
                    MaiSlider(
                        value = typography.lineSpacingDp.toFloat(),
                        onValueChange = { raw ->
                            onUpdateLineSpacingDp(raw.roundToInt().coerceIn(lineSpacingRange.first, lineSpacingRange.last))
                        },
                        range = lineSpacingRange.first.toFloat()..lineSpacingRange.last.toFloat(),
                        steps = spacingSteps,
                        label = stringResource(R.string.mai_log_typography_line_spacing),
                        valueText = "${typography.lineSpacingDp} dp",
                        framed = false,
                    )
                }
            } else {
                MaiSlider(
                    value = typography.fontSizeSp.toFloat(),
                    onValueChange = { raw ->
                        onUpdateFontSizeSp(raw.roundToInt().coerceIn(fontSizeRange.first, fontSizeRange.last))
                    },
                    range = fontSizeRange.first.toFloat()..fontSizeRange.last.toFloat(),
                    steps = fontSteps,
                    label = stringResource(R.string.mai_log_typography_font_size),
                    valueText = "${typography.fontSizeSp} sp",
                )
                MaiSlider(
                    value = typography.lineSpacingDp.toFloat(),
                    onValueChange = { raw ->
                        onUpdateLineSpacingDp(raw.roundToInt().coerceIn(lineSpacingRange.first, lineSpacingRange.last))
                    },
                    range = lineSpacingRange.first.toFloat()..lineSpacingRange.last.toFloat(),
                    steps = spacingSteps,
                    label = stringResource(R.string.mai_log_typography_line_spacing),
                    valueText = "${typography.lineSpacingDp} dp",
                )
            }
        }
    }
}

/**
 * 共用日志详情内容块：上方展示下沉元数据键值区，下方用示波屏材质的可选复制代码块展示完整日志正文。
 */
@Composable
public fun MaiLogDetailBlock(
    metadataRows: List<Pair<String, String>>,
    messageText: String,
    modifier: Modifier = Modifier,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        if (metadataRows.isNotEmpty()) {
            MaiRecessedCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    metadataRows.forEach { (label, value) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                            verticalAlignment = Alignment.Top,
                        ) {
                            MaiText(
                                text = label,
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(DETAIL_LABEL_WEIGHT),
                            )
                            MaiText(
                                text = value,
                                role = MaiTextRole.Body,
                                tone = MaiTextTone.Content,
                                modifier = Modifier.weight(DETAIL_VALUE_WEIGHT),
                            )
                        }
                    }
                }
            }
        }
        MaiCodePreviewBox(
            text = messageText,
            surface = MaiCodePreviewSurface.Scope,
        )
        if (extraContent != null) {
            extraContent()
        }
    }
}

private const val DETAIL_LABEL_WEIGHT: Float = 0.28f
private const val DETAIL_VALUE_WEIGHT: Float = 0.72f

private const val AUTO_SCROLL_DETACH_DISTANCE: Float = 1.2f
private const val EXPANDED_VIEWER_WEIGHT: Float = 0.64f
private const val EXPANDED_DETAIL_WEIGHT: Float = 0.36f
