package io.github.chinokou.maipanel.feature.apps.memory.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiErrorState
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryChatTargetOption
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryHealthLevel
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfileSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRuntimeOverview
import io.github.chinokou.maipanel.feature.apps.memory.ui.MemoryDeletePreviewSheetState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val memoryTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())

internal fun formatMemoryTime(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "—"
    return memoryTimeFormatter.format(Instant.ofEpochMilli(epochMillis))
}

internal fun formatByteSize(bytes: Long): String =
    when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${"%.1f".format(bytes / 1024.0)} KB"
        bytes < 1024L * 1024L * 1024L -> "${"%.1f".format(bytes / (1024.0 * 1024.0))} MB"
        else -> "${"%.2f".format(bytes / (1024.0 * 1024.0 * 1024.0))} GB"
    }

internal fun formatCompactId(raw: String): String {
    val clean = raw.trim()
    return if (clean.length <= 12) clean else "${clean.take(8)}…${clean.takeLast(4)}"
}

/** 将后端记忆记录类型原文映射为中文展示名。 */
internal fun formatRecordTypeLabel(rawType: String): String =
    when (rawType.trim().lowercase()) {
        "paragraph" -> "文本段"
        "entity" -> "实体"
        "relation" -> "关系"
        "fact" -> "事实"
        "episode" -> "情景"
        "profile", "person_profile" -> "人物画像"
        "image", "image_asset" -> "图片记忆"
        else -> rawType.ifBlank { "记录" }
    }

/** 判定记录状态是否为常规生效态（列表卡片无需重复张贴常态标签）。 */
internal fun isNormalActiveStatus(status: String): Boolean = status.trim().lowercase() in setOf("", "active", "ready", "ok")

/** 将后端记录、关系或生命周期状态原文映射为中文展示名。 */
internal fun formatRecordStatusLabel(status: String): String =
    when (status.trim().lowercase()) {
        "active" -> "生效中"
        "inactive" -> "已停用"
        "retracted" -> "已撤回"
        "conflicted" -> "存在冲突"
        "superseded" -> "已替代"
        "deleted" -> "已删除"
        "frozen" -> "已冻结"
        "protected" -> "限时保护"
        "pinned" -> "永久记住"
        "forgotten" -> "已遗忘"
        "ready" -> "已就绪"
        "pending" -> "待处理"
        "running" -> "运行中"
        "failed" -> "失败"
        "invalidated" -> "已失效"
        else -> status.ifBlank { "未知" }
    }

/** 将导入、调优或维护任务状态映射为中文展示名与状态语义。 */
internal fun formatTaskStatusMeta(status: String): Pair<String, MaiStatus> =
    when (status.trim().lowercase()) {
        "running", "preparing", "processing", "executing" -> "运行中" to MaiStatus.Info
        "queued", "pending" -> "排队中" to MaiStatus.Warning
        "completed", "done", "succeeded", "applied", "executed" -> "已完成" to MaiStatus.Success
        "restored" -> "已恢复" to MaiStatus.Success
        "failed", "error" -> "失败" to MaiStatus.Danger
        "rollback_failed" -> "回滚失败" to MaiStatus.Danger
        "cancelled", "canceled", "skipped" -> "已跳过" to MaiStatus.Neutral
        "rolled_back", "reverted" -> "已回滚" to MaiStatus.Warning
        "planned", "previewed", "awaiting_confirmation" -> "待确认" to MaiStatus.Info
        else -> status.ifBlank { "未知" } to MaiStatus.Neutral
    }

/** 将导入通道原文映射为可读中文名。 */
internal fun formatImportSourceLabel(source: String): String =
    when (source.trim().lowercase()) {
        "paste" -> "粘贴文本"
        "upload" -> "上传文件"
        "raw_scan" -> "目录扫描"
        "lpmm_openie" -> "LPMM OpenIE"
        "lpmm_convert" -> "LPMM 转换"
        "temporal_backfill" -> "时间信息回填"
        "maibot_migration" -> "旧库迁移"
        else -> source.ifBlank { "导入任务" }
    }

/** 将记忆包内容等级映射为中文名。 */
internal fun formatBundleLevelLabel(level: String): String =
    when (level.trim().lowercase()) {
        "knowledge" -> "知识包"
        "full" -> "完整包"
        else -> level.ifBlank { "记忆包" }
    }

/** 将记忆作用域映射为可读中文名。 */
internal fun formatScopeLabel(
    scopeType: String,
    scopeId: String? = null,
): String {
    val base =
        when (scopeType.trim().lowercase()) {
            "global" -> "全局"
            "chat" -> "指定聊天"
            "person" -> "人物"
            else -> scopeType.ifBlank { "默认" }
        }
    val id = scopeId?.trim().orEmpty()
    return if (id.isBlank() || scopeType.equals("global", ignoreCase = true)) base else "$base · ${formatCompactId(id)}"
}

/** 将时间线事件分类或类型原文映射为可读中文。 */
internal fun formatTimelineCategoryLabel(raw: String): String =
    when (raw.trim().lowercase()) {
        "paragraph" -> "文本段"
        "episode" -> "情景记忆"
        "profile" -> "人物画像"
        "feedback" -> "反馈纠错"
        "delete", "restore" -> "删除与恢复"
        "maintenance" -> "状态维护"
        "fact" -> "事实记录"
        else -> raw.ifBlank { "事件" }
    }

/** 将修正计划作用域映射为中文。 */
internal fun formatCorrectionScopeLabel(scope: String): String =
    when (scope.trim().lowercase()) {
        "memory" -> "记忆内容"
        "person_profile" -> "人物画像"
        else -> scope.ifBlank { "记忆内容" }
    }

/** 将风险等级原文映射为中文与状态色。 */
internal fun formatRiskLevelMeta(level: String): Pair<String, MaiStatus> =
    when (level.trim().lowercase()) {
        "low" -> "低风险" to MaiStatus.Success
        "medium" -> "中风险" to MaiStatus.Warning
        "high", "critical" -> "高风险" to MaiStatus.Danger
        else -> level.ifBlank { "待评估" } to MaiStatus.Neutral
    }

/**
 * 从人物画像 Markdown 正文中提取干净的摘要预览，剥离标题头、人物 ID、称呼别名元信息行与空白章节，
 * 让列表卡片首行直接呈现真正可读的人物特征。
 */
internal fun extractProfilePreviewText(rawText: String): String {
    if (rawText.isBlank()) return ""
    val cleanedLines =
        rawText
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { line ->
                val strippedHeading = line.trimStart('#', ' ')
                line.startsWith("#") ||
                    strippedHeading == "人物画像" ||
                    strippedHeading.startsWith("人物ID") ||
                    strippedHeading.startsWith("人物 ID") ||
                    strippedHeading.startsWith("主称呼") ||
                    strippedHeading.startsWith("别名") ||
                    strippedHeading.startsWith("person_id", ignoreCase = true) ||
                    line == "---" ||
                    line == "***"
            }.map { line ->
                line
                    .trimStart('-', '*', '>', ' ')
                    .replace("**", "")
                    .replace("__", "")
                    .replace("`", "")
                    .trim()
            }.filter { it.isNotEmpty() && it != "暂无" && it != "无" && it != "-" }
            .take(3)
            .toList()
    return cleanedLines.joinToString("；")
}

/** 清理人物画像详情 Markdown 顶部冗余的「# 人物画像」「人物ID」头行与空占位章节。 */
internal fun cleanProfileMarkdownBody(rawText: String): String {
    if (rawText.isBlank()) return ""
    val lines = rawText.lines()
    val filtered = ArrayList<String>(lines.size)
    for (line in lines) {
        val trimmed = line.trim()
        val stripped = trimmed.trimStart('#', ' ')
        val isMetaHeader =
            stripped == "人物画像" ||
                stripped.startsWith("人物ID") ||
                stripped.startsWith("人物 ID") ||
                stripped.startsWith("person_id", ignoreCase = true)
        if (!isMetaHeader) {
            filtered += line
        }
    }
    return filtered.joinToString("\n").trim()
}

internal fun healthLevelMeta(level: MemoryHealthLevel): Pair<String, MaiStatus> =
    when (level) {
        MemoryHealthLevel.Disabled -> "已停用" to MaiStatus.Neutral
        MemoryHealthLevel.Unavailable -> "核心不可用" to MaiStatus.Danger
        MemoryHealthLevel.RebuildRequired -> "需重建向量" to MaiStatus.Warning
        MemoryHealthLevel.Migrating -> "双池迁移中" to MaiStatus.Info
        MemoryHealthLevel.Recovering -> "向量恢复中" to MaiStatus.Info
        MemoryHealthLevel.Degraded -> "降级就绪" to MaiStatus.Warning
        MemoryHealthLevel.Ready -> "就绪" to MaiStatus.Success
    }

/** 统一把 [ApiError] 渲染为 [MaiErrorState]。 */
@Composable
internal fun MemoryErrorState(
    error: ApiError,
    onRetry: () -> Unit,
) {
    val (title, description) =
        when (error) {
            is ApiError.Business -> "业务操作失败" to error.message.orEmpty().ifBlank { "服务端拒绝了此次请求" }
            is ApiError.Http -> "请求失败（HTTP ${error.status}）" to error.message.orEmpty()
            is ApiError.Validation -> "参数校验未通过" to error.message.orEmpty()
            is ApiError.Unauthorized -> "会话未授权" to "请重新登录当前实例"
            is ApiError.RateLimited -> "请求过于频繁" to "请稍后再试"
            is ApiError.Contract -> "响应结构不匹配" to error.reason
            is ApiError.Network -> "网络连接异常" to "请检查当前实例网络可达性"
        }
    MaiErrorState(title = title, description = description, onRetry = onRetry)
}

/** 顶栏下方紧凑健康异常提示条。 */
@Composable
internal fun MemoryRuntimeAlertBanner(
    overview: MemoryRuntimeOverview?,
    onOpenRuntime: () -> Unit,
) {
    if (overview == null) return
    val needsAlert =
        overview.healthLevel == MemoryHealthLevel.RebuildRequired ||
            overview.healthLevel == MemoryHealthLevel.Degraded ||
            overview.healthLevel == MemoryHealthLevel.Unavailable
    if (!needsAlert) return
    val (label, status) = healthLevelMeta(overview.healthLevel)
    val detail =
        when {
            overview.vectorRebuildMessage.isNotBlank() -> overview.vectorRebuildMessage
            overview.embeddingDegradedReason.isNotBlank() -> overview.embeddingDegradedReason
            else -> "当前处于「$label」状态，点击查看运行诊断与处理建议。"
        }
    MaiBanner(
        title = "长期记忆状态：$label",
        message = detail,
        status = status,
        actionLabel = "查看诊断",
        onAction = onOpenRuntime,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * 长期记忆工作台入口卡片（与麦麦学习表达方式工作台保持一致的通栏大入口与双列紧凑入口造型）。
 */
@Composable
internal fun MemoryWorkbenchActionCard(
    title: String,
    subtitle: String,
    icon: MaiIconRef,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = MaiColor.accentText,
    accentColor: Color? = null,
    badge: String? = null,
    badgeTone: MaiTagTone = MaiTagTone.Neutral,
    compact: Boolean = false,
) {
    MaiCard(
        accentColor = accentColor,
        contentPadding =
            if (compact) {
                PaddingValues(horizontal = 12.dp, vertical = 12.dp)
            } else {
                PaddingValues(horizontal = 14.dp, vertical = 13.dp)
            },
        modifier = modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick),
    ) {
        if (compact) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiIcon(
                        ref = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )
                    MaiText(
                        text = title,
                        role = MaiTextRole.Subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                MaiText(
                    text = subtitle,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!badge.isNullOrBlank()) {
                    MaiTag(text = badge, tone = badgeTone)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiIcon(
                    ref = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    MaiText(
                        text = title,
                        role = MaiTextRole.Subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MaiText(
                        text = subtitle,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!badge.isNullOrBlank()) {
                    MaiTag(text = badge, tone = badgeTone)
                }
                MaiIcon(
                    ref = MaiIcons.Navigation.forward,
                    contentDescription = null,
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * 筛选浮层通用的可折叠单选分组，复用设计系统公有 [MaiExpandablePanel] 与 [MaiChoiceCard]（带展开折叠动画）。
 */
@Composable
internal fun MemoryCollapsibleChoiceSelector(
    title: String,
    options: List<MaiChoiceOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    stateKey: String,
    modifier: Modifier = Modifier,
    modified: Boolean = false,
) {
    var expanded by rememberSaveable(stateKey) { mutableStateOf(false) }
    var query by remember(stateKey, expanded) { mutableStateOf("") }
    val selectedOption = remember(options, selectedId) { options.firstOrNull { it.id == selectedId } }
    val filteredOptions =
        remember(options, query) {
            val q = query.trim()
            if (q.isEmpty()) {
                options
            } else {
                options.filter { opt ->
                    opt.label.contains(q, ignoreCase = true) ||
                        opt.id.contains(q, ignoreCase = true) ||
                        (opt.description?.contains(q, ignoreCase = true) == true)
                }
            }
        }

    MaiExpandablePanel(
        title = title,
        subtitle = selectedOption?.label ?: "未选择",
        expanded = expanded,
        onToggleExpanded = { expanded = !expanded },
        stateKey = stateKey,
        modifier = modifier,
        trailingSummary = {
            if (modified) {
                MaiTag(text = "已筛选", tone = MaiTagTone.Accent)
            }
        },
        contentPaddingTop = 4.dp,
        contentSpacing = 6.dp,
    ) {
        if (options.size > 6) {
            MaiInlineSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "搜索可选项…",
            )
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            filteredOptions.forEach { option ->
                MaiChoiceCard(
                    option = option,
                    selected = option.id == selectedId,
                    onClick = {
                        onSelect(option.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** 全局统一两阶段删除预览与一键恢复浮层。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryDeletePreviewSheet(
    state: MemoryDeletePreviewSheetState,
    onReasonChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onRequestExecute: (summary: String, totalItems: Int) -> Unit,
    onRestoreReceipt: (operationId: String) -> Unit,
) {
    val preview = state.preview
    val receipt = state.lastReceipt
    MaiEditorSheet(
        visible = state.visible,
        title = if (receipt != null) "抹除已完成" else "删除影响预览",
        onDismiss = onDismiss,
        confirmLabel = if (receipt != null) "完成" else "执行抹除",
        onConfirm = {
            if (receipt != null) {
                onDismiss()
            } else if (preview != null) {
                onRequestExecute(preview.selectorSummary, preview.totalItemCount)
            }
        },
        confirmEnabled =
            if (receipt != null) {
                true
            } else {
                !state.loading && !state.executing && preview != null && preview.totalItemCount > 0
            },
        dismissOnConfirm = receipt != null,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.loading) {
                MaiLoadingState(description = "正在计算删除影响范围…")
            } else if (receipt != null) {
                MaiBanner(
                    title = "已抹除 ${receipt.deletedCount} 项记录",
                    message =
                        "操作单号：${formatCompactId(receipt.operationId)}\n" +
                            "段落 ${receipt.deletedParagraphs} · 实体 ${receipt.deletedEntities} · " +
                            "关系 ${receipt.deletedRelations} · 向量 ${receipt.deletedVectors}",
                    status = MaiStatus.Success,
                )
                if (receipt.operationId.isNotBlank()) {
                    MaiButton(
                        text = "立即恢复本次删除",
                        onClick = { onRestoreReceipt(receipt.operationId) },
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (preview != null) {
                if (preview.selectorSummary.isNotBlank()) {
                    MaiText(
                        text = preview.selectorSummary,
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Secondary,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MaiTag(text = "命中总计 ${preview.totalItemCount}", tone = MaiTagTone.Status(MaiStatus.Danger))
                    MaiTag(text = "段落 ${preview.paragraphsCount}", tone = MaiTagTone.Neutral)
                    MaiTag(text = "实体 ${preview.entitiesCount}", tone = MaiTagTone.Neutral)
                    MaiTag(text = "关系 ${preview.relationsCount}", tone = MaiTagTone.Neutral)
                    MaiTag(text = "来源 ${preview.sourcesCount}", tone = MaiTagTone.Neutral)
                }
                MaiTextField(
                    value = state.reason,
                    onValueChange = onReasonChange,
                    label = "操作原因（可选，写入审计记录）",
                    placeholder = "例如：清理过期测试资料",
                    modifier = Modifier.fillMaxWidth(),
                )
                if (preview.items.isNotEmpty()) {
                    MaiText(
                        text = "受影响记录样本（最多展示前 ${preview.items.size} 条）",
                        role = MaiTextRole.Subtitle,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        preview.items.take(12).forEach { item ->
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
                                    MaiTag(text = formatRecordTypeLabel(item.itemType), tone = MaiTagTone.Muted)
                                    if (item.source.isNotBlank()) {
                                        MaiText(
                                            text = item.source,
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                MaiText(
                                    text = item.preview.ifBlank { item.label.ifBlank { formatCompactId(item.itemHash) } },
                                    role = MaiTextRole.Body,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            state.errorMessage?.let { err ->
                MaiBanner(title = "操作失败", message = err, status = MaiStatus.Danger)
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

/**
 * 参照推理记录的聊天流内联折叠选择器：
 * 默认折叠展示当前聊天名与平台/群聊摘要；展开后内置搜索框按聊天名、群号、平台、ID 实时过滤并以 `MaiChoiceCard` 点选。
 */
@Composable
internal fun MemoryChatStreamExpandableSelector(
    chatTargets: List<MemoryChatTargetOption>,
    selectedChatId: String,
    onSelectChat: (String) -> Unit,
    stateKey: String,
    modifier: Modifier = Modifier,
    emptyOptionLabel: String? = "不限聊天（全库）",
    emptyOptionDescription: String = "在所有聊天记录范围内生效",
    subtitleSuffix: String? = null,
    allowManualInput: Boolean = true,
) {
    var expanded by rememberSaveable(stateKey) { mutableStateOf(false) }
    var search by rememberSaveable("${stateKey}_q") { mutableStateOf("") }
    var manualInput by remember(selectedChatId) { mutableStateOf(selectedChatId) }

    val selectedChat =
        remember(selectedChatId, chatTargets) {
            chatTargets.firstOrNull { it.chatId == selectedChatId }
        }
    val headerTitle =
        when {
            selectedChat != null -> selectedChat.chatName.ifBlank { selectedChat.chatId }
            selectedChatId.isNotBlank() -> selectedChatId
            emptyOptionLabel != null -> emptyOptionLabel
            else -> "请选择聊天流"
        }
    val headerSubtitle =
        buildString {
            when {
                selectedChat != null -> {
                    val kind = if (selectedChat.isGroup) "群聊" else "私聊"
                    append(kind)
                    if (selectedChat.platform.isNotBlank()) append(" · ${selectedChat.platform}")
                }

                selectedChatId.isNotBlank() -> {
                    append("已指定聊天编号")
                }

                else -> {
                    append("共 ${chatTargets.size} 个可用聊天流")
                }
            }
            if (!subtitleSuffix.isNullOrBlank()) {
                append(" · $subtitleSuffix")
            }
        }

    val filtered =
        remember(chatTargets, search) {
            val q = search.trim().lowercase()
            if (q.isEmpty()) {
                chatTargets
            } else {
                chatTargets.filter { chat ->
                    chat.chatName.lowercase().contains(q) ||
                        chat.chatId.lowercase().contains(q) ||
                        chat.platform.lowercase().contains(q)
                }
            }
        }

    MaiExpandablePanel(
        title = headerTitle,
        subtitle = headerSubtitle,
        expanded = expanded,
        onToggleExpanded = { expanded = !expanded },
        leading = {
            MaiIcon(
                ref = MaiIcons.Domain.chat,
                contentDescription = null,
                tint = if (selectedChatId.isNotBlank()) MaiColor.accent else MaiColor.contentSecondary,
                modifier = Modifier.size(18.dp),
            )
        },
        stateKey = stateKey,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (chatTargets.size > 4) {
            MaiInlineSearchField(
                value = search,
                onValueChange = { search = it },
                placeholder = "搜索聊天名、平台或编号…",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (emptyOptionLabel != null && search.isBlank()) {
                MaiChoiceCard(
                    option = MaiChoiceOption(id = "", label = emptyOptionLabel, description = emptyOptionDescription),
                    selected = selectedChatId.isBlank(),
                    onClick = {
                        onSelectChat("")
                        expanded = false
                        search = ""
                    },
                )
            }
            filtered.forEach { chat ->
                val kind = if (chat.isGroup) "群聊" else "私聊"
                val desc =
                    listOfNotNull(
                        kind,
                        chat.platform.takeIf { it.isNotBlank() },
                        formatCompactId(chat.chatId),
                    ).joinToString(" · ")
                MaiChoiceCard(
                    option =
                        MaiChoiceOption(
                            id = chat.chatId,
                            label = chat.chatName.ifBlank { formatCompactId(chat.chatId) },
                            description = desc,
                        ),
                    selected = chat.chatId == selectedChatId,
                    onClick = {
                        onSelectChat(chat.chatId)
                        expanded = false
                        search = ""
                    },
                )
            }
            if (filtered.isEmpty()) {
                MaiText(
                    text = if (chatTargets.isEmpty()) "暂未获取到聊天流列表" else "无匹配聊天流",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
        }
        if (allowManualInput) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiTextField(
                    value = manualInput,
                    onValueChange = { manualInput = it },
                    label = "手动聊天编号",
                    showLabel = false,
                    placeholder = "或直接输入聊天编号",
                    modifier = Modifier.weight(1f),
                )
                MaiButton(
                    text = "应用",
                    onClick = {
                        onSelectChat(manualInput.trim())
                        expanded = false
                    },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
            }
        }
    }
}

/** 聚合画像与联系人的可搜索人物折叠选择器（支持点选或手动输入）。 */
@Composable
internal fun MemoryPersonExpandableSelector(
    profiles: List<MemoryProfileSummary>,
    persons: List<BasicPersonItem>,
    selectedPersonId: String,
    onSelectPerson: (personId: String, displayName: String) -> Unit,
    stateKey: String,
    modifier: Modifier = Modifier,
    titlePrefix: String = "选择人物",
    emptyOptionLabel: String? = "不限人物",
) {
    var expanded by rememberSaveable(stateKey) { mutableStateOf(false) }
    var search by rememberSaveable("${stateKey}_q") { mutableStateOf("") }
    var manualId by remember(selectedPersonId) { mutableStateOf(selectedPersonId) }

    val candidates =
        remember(profiles, persons) {
            val map = LinkedHashMap<String, Pair<String, String>>()
            profiles.forEach { p ->
                val name = p.personName.ifBlank { p.userNickname.ifBlank { formatCompactId(p.personId) } }
                val sub =
                    listOfNotNull(
                        p.userNickname.takeIf { it.isNotBlank() && it != name },
                        "AI 画像 v${p.profileVersion}",
                    ).joinToString(" · ")
                map[p.personId] = name to sub
            }
            persons.forEach { p ->
                if (!map.containsKey(p.personId)) {
                    val name = p.personName.ifBlank { p.nickname.ifBlank { p.userId } }
                    val sub =
                        listOfNotNull(
                            p.platform.takeIf { it.isNotBlank() },
                            p.userId.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                    map[p.personId] = name to sub
                }
            }
            map.entries.map { Triple(it.key, it.value.first, it.value.second) }
        }

    val selectedEntry = remember(selectedPersonId, candidates) { candidates.firstOrNull { it.first == selectedPersonId } }
    val headerTitle =
        when {
            selectedEntry != null -> selectedEntry.second
            selectedPersonId.isNotBlank() -> formatCompactId(selectedPersonId)
            emptyOptionLabel != null -> emptyOptionLabel
            else -> titlePrefix
        }
    val headerSubtitle =
        when {
            selectedEntry != null -> selectedEntry.third.ifBlank { formatCompactId(selectedEntry.first) }
            selectedPersonId.isNotBlank() -> "手动指定人物编号"
            else -> "共 ${candidates.size} 位可选人物"
        }

    val filtered =
        remember(candidates, search) {
            val q = search.trim().lowercase()
            if (q.isEmpty()) {
                candidates.take(40)
            } else {
                candidates
                    .filter { (id, name, sub) ->
                        name.lowercase().contains(q) || sub.lowercase().contains(q) || id.lowercase().contains(q)
                    }.take(40)
            }
        }

    MaiExpandablePanel(
        title = headerTitle,
        subtitle = headerSubtitle,
        expanded = expanded,
        onToggleExpanded = { expanded = !expanded },
        leading = {
            MaiIcon(
                ref = MaiIcons.Domain.user,
                contentDescription = null,
                tint = if (selectedPersonId.isNotBlank()) MaiColor.accent else MaiColor.contentSecondary,
                modifier = Modifier.size(18.dp),
            )
        },
        stateKey = stateKey,
        modifier = modifier.fillMaxWidth(),
    ) {
        MaiInlineSearchField(
            value = search,
            onValueChange = { search = it },
            placeholder = "搜索姓名、昵称或账号…",
            modifier = Modifier.fillMaxWidth(),
        )
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (emptyOptionLabel != null && search.isBlank()) {
                MaiChoiceCard(
                    option = MaiChoiceOption(id = "", label = emptyOptionLabel),
                    selected = selectedPersonId.isBlank(),
                    onClick = {
                        onSelectPerson("", "")
                        expanded = false
                        search = ""
                    },
                )
            }
            filtered.forEach { (id, name, sub) ->
                MaiChoiceCard(
                    option = MaiChoiceOption(id = id, label = name, description = sub.ifBlank { formatCompactId(id) }),
                    selected = id == selectedPersonId,
                    onClick = {
                        onSelectPerson(id, name)
                        expanded = false
                        search = ""
                    },
                )
            }
            if (filtered.isEmpty()) {
                MaiText(
                    text = "无匹配人物，可在下方手动填入编号",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiTextField(
                value = manualId,
                onValueChange = { manualId = it },
                label = "手动人物编号",
                showLabel = false,
                placeholder = "或直接输入人物编号",
                modifier = Modifier.weight(1f),
            )
            MaiButton(
                text = "应用",
                onClick = {
                    onSelectPerson(manualId.trim(), "")
                    expanded = false
                },
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
            )
        }
    }
}
