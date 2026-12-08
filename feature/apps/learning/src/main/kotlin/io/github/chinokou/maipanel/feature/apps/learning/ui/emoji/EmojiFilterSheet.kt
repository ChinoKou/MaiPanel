package io.github.chinokou.maipanel.feature.apps.learning.ui.emoji

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiSortOrder
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiStatusFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiViewLayout
import io.github.chinokou.maipanel.feature.apps.learning.domain.normalizeEmojiPageSize
import io.github.chinokou.maipanel.feature.apps.learning.ui.EmojiUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.CollapsibleChoiceSelector

/**
 * 表情包筛选与排版浮层（参照麦麦日志分组卡片布局）。
 *
 * 分组顺序依次为：筛选与排序（状态、格式、排序字段与方向，支持一键重置）-> 排版与展示（三列网格/详情列表、动图直接播放、每页数量）。
 */
@Composable
internal fun EmojiFilterSheet(
    visible: Boolean,
    state: EmojiUiState,
    onDismiss: () -> Unit,
    onSelectStatus: (EmojiStatusFilter) -> Unit,
    onSelectFormat: (String?) -> Unit,
    onSelectSortBy: (EmojiSortBy) -> Unit,
    onSelectSortOrder: (EmojiSortOrder) -> Unit,
    onSelectViewLayout: (EmojiViewLayout) -> Unit,
    onToggleAutoPlayAnimated: (Boolean) -> Unit,
    onSelectPageSize: (Int) -> Unit,
    onResetFilters: () -> Unit,
) {
    val adoptedLabel = stringResource(R.string.learning_emoji_status_adopted)
    val knownLabel = stringResource(R.string.learning_emoji_status_known)
    val unknownLabel = stringResource(R.string.learning_emoji_status_unknown)
    val discardedLabel = stringResource(R.string.learning_emoji_status_discarded)
    val allLabel = stringResource(R.string.learning_emoji_status_all)

    val statusOptions =
        remember(state.stats, adoptedLabel, knownLabel, unknownLabel, discardedLabel, allLabel) {
            listOf(
                MaiChoiceOption(
                    id = EmojiStatusFilter.Adopted.name,
                    label = adoptedLabel,
                    description = "已注册可供麦麦发送的表情包",
                    badge = state.stats.adopted.toString(),
                ),
                MaiChoiceOption(
                    id = EmojiStatusFilter.Known.name,
                    label = knownLabel,
                    description = "已识别情绪，尚未注册",
                    badge = state.stats.known.toString(),
                ),
                MaiChoiceOption(
                    id = EmojiStatusFilter.Unknown.name,
                    label = unknownLabel,
                    description = "尚未完成识别的表情包",
                    badge = state.stats.unknown.toString(),
                ),
                MaiChoiceOption(
                    id = EmojiStatusFilter.Discarded.name,
                    label = discardedLabel,
                    description = "已封禁不再使用的表情包",
                    badge = state.stats.discarded.toString(),
                ),
                MaiChoiceOption(
                    id = EmojiStatusFilter.All.name,
                    label = allLabel,
                    description = "展示全部状态的表情包",
                    badge = state.stats.total.toString(),
                ),
            )
        }

    val formatOptions =
        remember(state.stats.formats) {
            buildList {
                add(MaiChoiceOption(id = FORMAT_ALL_ID, label = "全部格式"))
                state.stats.formats.entries
                    .sortedByDescending { it.value }
                    .forEach { (fmt, count) ->
                        add(
                            MaiChoiceOption(
                                id = fmt,
                                label = fmt.uppercase(),
                                badge = count.toString(),
                            ),
                        )
                    }
            }
        }

    val sortOptions =
        remember {
            listOf(
                MaiChoiceOption(id = EmojiSortBy.RegisterTime.name, label = "注册时间"),
                MaiChoiceOption(id = EmojiSortBy.RecordTime.name, label = "记录时间"),
                MaiChoiceOption(id = EmojiSortBy.UsageCount.name, label = "使用次数"),
                MaiChoiceOption(id = EmojiSortBy.LastUsedTime.name, label = "最后使用"),
            )
        }
    val effectiveSortBy =
        if (state.sortBy == EmojiSortBy.QueryCount) EmojiSortBy.UsageCount else state.sortBy

    val sortOrderOptions =
        remember {
            listOf(
                MaiChoiceOption(
                    id = EmojiSortOrder.Desc.name,
                    label = "降序（最新 / 最多）",
                    description = "优先展示最新加入或高频使用的表情包",
                ),
                MaiChoiceOption(
                    id = EmojiSortOrder.Asc.name,
                    label = "升序（最早 / 最少）",
                    description = "优先展示较早记录或较少使用的表情包",
                ),
            )
        }

    val viewLayoutOptions =
        remember {
            listOf(
                MaiChoiceOption(
                    id = EmojiViewLayout.StandardGrid.name,
                    label = "三列网格",
                    description = "按三列方格浏览表情画面与标签",
                ),
                MaiChoiceOption(
                    id = EmojiViewLayout.DetailList.name,
                    label = "详情列表",
                    description = "逐行展示完整情绪标签、状态与时间",
                ),
            )
        }

    val pageSizeOptions =
        remember(state.columns) {
            listOf(12, 24, 36, 48, 72, 96)
                .map { raw -> normalizeEmojiPageSize(raw, state.columns, 100) }
                .distinct()
                .map { size -> MaiChoiceOption(id = size.toString(), label = "$size 张 / 页") }
        }

    MaiEditorSheet(
        visible = visible,
        title = "筛选与排版",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            // 1. 筛选与排序分组卡片
            MaiCard(
                title = "筛选与排序",
                accentColor = MaiColor.accent,
                headerTrailing =
                    if (state.hasActiveFilters) {
                        {
                            MaiButton(
                                text = "重置",
                                onClick = onResetFilters,
                                style = MaiButtonStyle.Text,
                                size = MaiButtonSize.Small,
                            )
                        }
                    } else {
                        null
                    },
                contentSpacing = MaiSpacing.inline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                CollapsibleChoiceSelector(
                    title = "表情状态",
                    options = statusOptions,
                    selectedId = state.statusFilter.name,
                    onSelect = { id -> onSelectStatus(EmojiStatusFilter.valueOf(id)) },
                    stateKey = "emoji_filter_status",
                    modified = state.statusFilter != EmojiStatusFilter.Adopted,
                )

                if (state.stats.formats.isNotEmpty()) {
                    CollapsibleChoiceSelector(
                        title = "图片格式",
                        options = formatOptions,
                        selectedId = state.formatFilter ?: FORMAT_ALL_ID,
                        onSelect = { id -> onSelectFormat(if (id == FORMAT_ALL_ID) null else id) },
                        stateKey = "emoji_filter_format",
                        modified = state.formatFilter != null,
                    )
                }

                CollapsibleChoiceSelector(
                    title = "排序依据",
                    options = sortOptions,
                    selectedId = effectiveSortBy.name,
                    onSelect = { id -> onSelectSortBy(EmojiSortBy.valueOf(id)) },
                    stateKey = "emoji_filter_sort_by",
                    modified = effectiveSortBy != EmojiSortBy.RegisterTime,
                )

                CollapsibleChoiceSelector(
                    title = "排序方向",
                    options = sortOrderOptions,
                    selectedId = state.sortOrder.name,
                    onSelect = { id -> onSelectSortOrder(EmojiSortOrder.valueOf(id)) },
                    stateKey = "emoji_filter_sort_order",
                    modified = state.sortOrder != EmojiSortOrder.Desc,
                )
            }

            // 2. 排版与展示分组卡片
            MaiCard(
                title = "排版与展示",
                accentColor = MaiColor.accent,
                contentSpacing = MaiSpacing.inline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                CollapsibleChoiceSelector(
                    title = "展示排版",
                    options = viewLayoutOptions,
                    selectedId = state.viewLayout.name,
                    onSelect = { id -> onSelectViewLayout(EmojiViewLayout.valueOf(id)) },
                    stateKey = "emoji_filter_view_layout",
                    modified = state.viewLayout != EmojiViewLayout.StandardGrid,
                )

                MaiSettingSwitch(
                    title = "列表直接播放动图",
                    subtitle = "开启后 GIF 与 WebP 动图在列表中直接播放，关闭则使用静态缩略图",
                    checked = state.autoPlayAnimated,
                    onCheckedChange = onToggleAutoPlayAnimated,
                )

                CollapsibleChoiceSelector(
                    title = "每页数量",
                    options = pageSizeOptions,
                    selectedId = state.pageSize.toString(),
                    onSelect = { id -> id.toIntOrNull()?.let(onSelectPageSize) },
                    stateKey = "emoji_filter_page_size",
                )
            }

            Spacer(modifier = Modifier.height(MaiSpacing.inline))
        }
    }
}

private const val FORMAT_ALL_ID: String = "__all__"
