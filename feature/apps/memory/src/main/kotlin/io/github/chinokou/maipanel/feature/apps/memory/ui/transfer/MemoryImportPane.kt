package io.github.chinokou.maipanel.feature.apps.memory.ui.transfer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiFoldCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiMeter
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.json.MaiJsonView
import io.github.chinokou.maipanel.core.ui.list.MaiPaginationBar
import io.github.chinokou.maipanel.core.ui.markdown.MaiMarkdown
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryBundleInstalledItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportTaskDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportTaskSummary
import io.github.chinokou.maipanel.feature.apps.memory.ui.MemoryTransferUiState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryCollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryErrorState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatBundleLevelLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCompactId
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatImportSourceLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatMemoryTime
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordStatusLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatScopeLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatTaskStatusMeta

/**
 * 二级专页：导入中心（任务队列管理 + 独立「新建导入」入口，状态与来源筛选收进右上角筛选浮层）。
 */
@Composable
internal fun MemoryImportQueueScreen(
    state: MemoryTransferUiState,
    onOpenNewImport: () -> Unit,
    onOpenTaskDetail: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRefreshing = state.tasksContent is ContentState.Loading

    MaiPullToRefresh(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        when (val content = state.tasksContent) {
            is ContentState.Loading -> {
                MaiLoadingState(description = "正在加载导入任务队列…")
            }

            is ContentState.Failed -> {
                MemoryErrorState(error = content.error, onRetry = onRefresh)
            }

            is ContentState.Empty -> {
                MaiEmptyState(
                    title = "暂无导入任务",
                    description = "支持粘贴文本、上传文件、目录扫描或迁移旧库。",
                    actionLabel = "新建导入",
                    onAction = onOpenNewImport,
                )
            }

            is ContentState.Content -> {
                val allTasks = content.value
                val filtered =
                    allTasks.filter { task ->
                        val statusOk =
                            when (state.taskStatusFilter) {
                                "active" -> task.isActive
                                "completed" -> task.status.equals("completed", ignoreCase = true)
                                "failed" -> task.status.equals("failed", ignoreCase = true)
                                else -> true
                            }
                        val sourceOk =
                            state.taskSourceFilter == "all" ||
                                task.source.equals(state.taskSourceFilter, ignoreCase = true)
                        statusOk && sourceOk
                    }
                val hasActiveFilters = state.taskStatusFilter != "all" || state.taskSourceFilter != "all"

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "import_toolbar") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiText(
                                text =
                                    if (hasActiveFilters) {
                                        "筛选命中 ${filtered.size} / ${allTasks.size} 项任务"
                                    } else {
                                        "共 ${allTasks.size} 项导入任务"
                                    },
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                            MaiButton(
                                text = "新建导入",
                                icon = MaiIcons.Action.add,
                                onClick = onOpenNewImport,
                                style = if (allTasks.isEmpty()) MaiButtonStyle.Primary else MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                            )
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "queue_empty") {
                            MaiEmptyState(
                                title = if (allTasks.isEmpty()) "暂无导入任务" else "当前筛选下无导入任务",
                                description =
                                    if (allTasks.isEmpty()) {
                                        "点击上方「新建导入」发起文本、文件或旧库导入任务。"
                                    } else {
                                        "可点击右上角筛选按钮调整任务状态或导入来源。"
                                    },
                            )
                        }
                    } else {
                        items(filtered, key = { it.taskId }) { task ->
                            ImportTaskSummaryCard(task = task, onClick = { onOpenTaskDetail(task.taskId) })
                        }
                    }
                }
            }
        }
    }
}

/** 导入任务筛选浮层：按任务状态与导入来源两项独立折叠选择，带一键重置。 */
@Composable
internal fun MemoryImportFilterSheet(
    visible: Boolean,
    statusFilter: String,
    sourceFilter: String,
    onSelectStatus: (String) -> Unit,
    onSelectSource: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val hasActive = statusFilter != "all" || sourceFilter != "all"
    val statusOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "all", label = "全部状态"),
                MaiChoiceOption(id = "active", label = "进行中"),
                MaiChoiceOption(id = "completed", label = "已完成"),
                MaiChoiceOption(id = "failed", label = "失败"),
            )
        }
    val sourceOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "all", label = "全部来源"),
                MaiChoiceOption(id = "paste", label = "粘贴文本"),
                MaiChoiceOption(id = "upload", label = "上传文件"),
                MaiChoiceOption(id = "raw_scan", label = "目录扫描"),
                MaiChoiceOption(id = "lpmm_openie", label = "LPMM OpenIE"),
                MaiChoiceOption(id = "lpmm_convert", label = "LPMM 转换"),
                MaiChoiceOption(id = "temporal_backfill", label = "时间信息回填"),
                MaiChoiceOption(id = "maibot_migration", label = "旧库迁移"),
            )
        }
    MaiEditorSheet(
        visible = visible,
        title = "筛选导入任务",
        onDismiss = onDismiss,
    ) {
        MaiCard(
            title = "任务筛选条件",
            accentColor = MaiColor.accent,
            headerTrailing = {
                if (hasActive) {
                    MaiButton(
                        text = "重置",
                        onClick = {
                            onSelectStatus("all")
                            onSelectSource("all")
                        },
                        style = MaiButtonStyle.Text,
                        size = MaiButtonSize.Small,
                    )
                }
            },
            contentPadding = PaddingValues(14.dp),
            contentSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            MemoryCollapsibleChoiceSelector(
                title = "任务状态",
                options = statusOptions,
                selectedId = statusFilter,
                onSelect = onSelectStatus,
                stateKey = "mem_imp_status_filter",
                modified = statusFilter != "all",
            )
            MemoryCollapsibleChoiceSelector(
                title = "导入来源",
                options = sourceOptions,
                selectedId = sourceFilter,
                onSelect = onSelectSource,
                stateKey = "mem_imp_source_filter",
                modified = sourceFilter != "all",
            )
        }
    }
}

/**
 * 二级专页：已安装记忆包管理。
 * 导出与安装入口放至顶栏，正文聚焦已安装列表管理。
 */
@Composable
internal fun MemoryBundlesScreen(
    state: MemoryTransferUiState,
    onUninstallBundle: (MemoryBundleInstalledItem) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRefreshing = state.bundlesContent is ContentState.Loading

    MaiPullToRefresh(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        when (val content = state.bundlesContent) {
            is ContentState.Loading -> {
                MaiLoadingState(description = "正在加载已安装记忆包…")
            }

            is ContentState.Failed -> {
                MemoryErrorState(error = content.error, onRetry = onRefresh)
            }

            is ContentState.Empty -> {
                MaiEmptyState(title = "暂无已安装记忆包", description = "点击右上角图标安装 .amembundle 或导出当前记忆库。")
            }

            is ContentState.Content -> {
                if (content.value.isEmpty()) {
                    MaiEmptyState(title = "尚未安装任何记忆包", description = "可从本机安装 .amembundle 或导出当前记忆库。")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(content.value, key = { it.installationId }) { bundle ->
                            MaiCard(
                                contentPadding = PaddingValues(14.dp),
                                contentSpacing = 6.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MaiText(
                                        text = "${bundle.name} v${bundle.version}",
                                        role = MaiTextRole.Subtitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    MaiTag(
                                        text = formatBundleLevelLabel(bundle.contentLevel),
                                        tone = MaiTagTone.Accent,
                                    )
                                }
                                MaiText(
                                    text =
                                        "${formatScopeLabel(bundle.scopeType, bundle.chatId)} · " +
                                            "文本段 ${bundle.paragraphCount} · 图片 ${bundle.imageReady}/${bundle.imageAssets}",
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MaiText(
                                        text =
                                            "图片检索：${formatRecordStatusLabel(bundle.imageRetrievalStatus)} · " +
                                                "安装于 ${formatMemoryTime(bundle.installedAtMillis)}",
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    MaiButton(
                                        text = "卸载",
                                        onClick = { onUninstallBundle(bundle) },
                                        style = MaiButtonStyle.Danger,
                                        size = MaiButtonSize.Small,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 全局挂载的记忆导入指南浮层（确保在任务队列与导入向导页均可正常弹出）。 */
@Composable
internal fun MemoryImportGuideSheet(
    visible: Boolean,
    guideMarkdown: String?,
    onDismiss: () -> Unit,
) {
    MaiEditorSheet(
        visible = visible,
        title = "记忆导入说明文档",
        onDismiss = onDismiss,
    ) {
        if (guideMarkdown == null) {
            MaiLoadingState(description = "正在加载导入说明…")
        } else {
            MaiMarkdown(content = guideMarkdown, onLinkResult = {})
        }
    }
}

@Composable
private fun ImportTaskSummaryCard(
    task: MemoryImportTaskSummary,
    onClick: () -> Unit,
) {
    val (statusLabel, status) = formatTaskStatusMeta(task.status)
    MaiCard(
        contentPadding = PaddingValues(14.dp),
        contentSpacing = 6.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiText(
                text = "${formatImportSourceLabel(task.source)} · ${formatCompactId(task.taskId)}",
                role = MaiTextRole.Subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            MaiTag(text = statusLabel, tone = MaiTagTone.Status(status))
        }
        MaiMeter(
            fraction = task.progress.toFloat().coerceIn(0f, 1f),
            modifier = Modifier.fillMaxWidth(),
        )
        val stepText = if (task.currentStep.isNotBlank()) " · 阶段：${task.currentStep}" else ""
        MaiText(
            text = "分块 ${task.doneChunks}/${task.totalChunks}（失败 ${task.failedChunks}）$stepText",
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (task.taskError.isNotBlank()) {
            MaiText(
                text = task.taskError,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.DangerText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 三级详情页：导入任务详情与文件分块分页。 */
@Composable
internal fun MemoryImportTaskDetailScreen(
    taskId: String,
    state: MemoryTransferUiState,
    onRetryLoad: () -> Unit,
    onSelectFileChunks: (fileId: String, offset: Int) -> Unit,
    onCancelTask: () -> Unit,
    onRetryTask: (fileConcurrency: Int?, chunkConcurrency: Int?) -> Unit,
) {
    var expandParams by remember(taskId) { mutableStateOf(false) }
    var expandRetryOptions by remember(taskId) { mutableStateOf(false) }
    var fileConcInput by remember(taskId) { mutableStateOf("") }
    var chunkConcInput by remember(taskId) { mutableStateOf("") }

    when (val content = state.taskDetailContent) {
        is ContentState.Loading -> {
            MaiLoadingState(description = "正在加载导入任务详情…")
        }

        is ContentState.Failed -> {
            MemoryErrorState(error = content.error, onRetry = onRetryLoad)
        }

        is ContentState.Empty -> {
            MaiEmptyState(title = "任务不存在", description = "未找到任务 ${formatCompactId(taskId)}。")
        }

        is ContentState.Content -> {
            val detail: MemoryImportTaskDetail = content.value
            val summary = detail.summary
            val (statusLabel, status) = formatTaskStatusMeta(summary.status)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "task_summary") {
                    MaiCard(
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 8.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiText(
                                text = formatImportSourceLabel(summary.source),
                                role = MaiTextRole.Subtitle,
                            )
                            MaiTag(text = statusLabel, tone = MaiTagTone.Status(status))
                        }
                        MaiMeter(
                            fraction = summary.progress.toFloat().coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        MaiText(
                            text =
                                "单号 ${formatCompactId(summary.taskId)} · 文件 ${summary.fileCount} · " +
                                    "分块 ${summary.doneChunks}/${summary.totalChunks}（失败 ${summary.failedChunks}）",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                        if (summary.taskError.isNotBlank()) {
                            MaiText(text = summary.taskError, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
                        }
                        if (summary.isActive) {
                            MaiButton(
                                text = "取消导入任务",
                                onClick = onCancelTask,
                                style = MaiButtonStyle.Danger,
                                size = MaiButtonSize.Small,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else if (summary.failedChunks > 0 || summary.status.equals("failed", ignoreCase = true)) {
                            MaiFoldCard(
                                title = "高级并发设置（可选）",
                                expanded = expandRetryOptions,
                                onToggle = { expandRetryOptions = !expandRetryOptions },
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MaiTextField(
                                        value = fileConcInput,
                                        onValueChange = { fileConcInput = it },
                                        label = "文件并发",
                                        modifier = Modifier.weight(1f),
                                    )
                                    MaiTextField(
                                        value = chunkConcInput,
                                        onValueChange = { chunkConcInput = it },
                                        label = "分块并发",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            MaiButton(
                                text = "重试失败分块",
                                onClick = {
                                    onRetryTask(fileConcInput.trim().toIntOrNull(), chunkConcInput.trim().toIntOrNull())
                                },
                                style = MaiButtonStyle.Primary,
                                size = MaiButtonSize.Small,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                item(key = "task_params") {
                    MaiFoldCard(
                        title = "参数快照",
                        expanded = expandParams,
                        onToggle = { expandParams = !expandParams },
                    ) {
                        MaiJsonView(document = detail.paramsDocument, showToolbar = false)
                    }
                }

                item(key = "task_files_header") {
                    MaiText(
                        text = "文件列表（${detail.files.size}）· 点击查看分块",
                        role = MaiTextRole.Label,
                        tone = MaiTextTone.Secondary,
                    )
                }
                items(detail.files, key = { it.fileId }) { file ->
                    val selected = state.selectedTaskFileId == file.fileId
                    val (fileStatusLabel, fileStatus) = formatTaskStatusMeta(file.status)
                    MaiCard(
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 4.dp,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelectFileChunks(file.fileId, 0) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiText(
                                text = file.name.ifBlank { formatCompactId(file.fileId) },
                                role = MaiTextRole.Subtitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            MaiTag(
                                text = fileStatusLabel,
                                tone = if (selected) MaiTagTone.Accent else MaiTagTone.Status(fileStatus),
                            )
                        }
                        MaiText(
                            text = "分块 ${file.doneChunks}/${file.totalChunks}（失败 ${file.failedChunks}）",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                        if (file.fileError.isNotBlank()) {
                            MaiText(text = file.fileError, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
                        }
                    }
                }

                if (state.chunksLoading) {
                    item(key = "chunks_loading") { MaiLoadingState(description = "正在分页读取分块明细…") }
                } else {
                    state.chunksPage?.let { page ->
                        val pageSize = page.limit.coerceAtLeast(1)
                        val chunkPage = (page.offset / pageSize) + 1
                        val chunkTotalPages = ((page.total + pageSize - 1) / pageSize).coerceAtLeast(1)
                        item(key = "chunks_header") {
                            MaiText(
                                text = "分块明细（共 ${page.total} 块）",
                                role = MaiTextRole.Label,
                                tone = MaiTextTone.Secondary,
                            )
                        }
                        items(page.items, key = { it.chunkId.ifBlank { "${page.fileId}_${it.index}" } }) { chunk ->
                            val (chunkStatusLabel, chunkStatus) = formatTaskStatusMeta(chunk.status)
                            MaiCard(
                                contentPadding = PaddingValues(12.dp),
                                contentSpacing = 4.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MaiText(text = "第 ${chunk.index + 1} 块", role = MaiTextRole.Label)
                                    MaiTag(
                                        text = chunkStatusLabel,
                                        tone =
                                            if (chunk.chunkError.isNotBlank()) {
                                                MaiTagTone.Status(MaiStatus.Danger)
                                            } else {
                                                MaiTagTone.Status(chunkStatus)
                                            },
                                    )
                                }
                                if (chunk.contentPreview.isNotBlank()) {
                                    MaiText(
                                        text = chunk.contentPreview,
                                        role = MaiTextRole.Body,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (chunk.chunkError.isNotBlank()) {
                                    MaiText(
                                        text = chunk.chunkError,
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.DangerText,
                                    )
                                }
                            }
                        }
                        if (page.total > pageSize) {
                            item(key = "chunks_pagination") {
                                MaiPaginationBar(
                                    page = chunkPage,
                                    totalPages = chunkTotalPages,
                                    onGoToPage = { target ->
                                        onSelectFileChunks(page.fileId, ((target - 1).coerceAtLeast(0)) * pageSize)
                                    },
                                    totalItems = page.total,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
