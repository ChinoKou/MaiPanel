package io.github.chinokou.maipanel.feature.apps.memory.ui.transfer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiMeter
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryChatTargetOption
import io.github.chinokou.maipanel.feature.apps.memory.ui.ImportWizardMode
import io.github.chinokou.maipanel.feature.apps.memory.ui.MemoryTransferUiState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryChatStreamExpandableSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryCollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatBundleLevelLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatByteSize
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCompactId

/** 新建导入向导二级页（7 类导入方式 + 路径别名校验 + 高级参数折叠）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryImportWizardScreen(
    state: MemoryTransferUiState,
    chatTargets: List<MemoryChatTargetOption>,
    onUpdate: ((MemoryTransferUiState) -> MemoryTransferUiState) -> Unit,
    onPickUploadFiles: () -> Unit,
    onRemoveUploadFile: (Int) -> Unit,
    onCheckPath: (alias: String, relativePath: String, mustExist: Boolean) -> Unit,
    onSubmit: () -> Unit,
) {
    var expandAdvanced by remember { mutableStateOf(false) }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MaiSpacing.page, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val modeOptions =
            remember {
                listOf(
                    MaiChoiceOption(ImportWizardMode.Paste.name, ImportWizardMode.Paste.title, "直接粘贴文本或 OpenIE JSON 内容"),
                    MaiChoiceOption(ImportWizardMode.Upload.name, ImportWizardMode.Upload.title, "从手机上传 txt / md / json 文件"),
                    MaiChoiceOption(ImportWizardMode.RawScan.name, ImportWizardMode.RawScan.title, "扫描服务端指定目录下的资料文件"),
                    MaiChoiceOption(ImportWizardMode.LpmmOpenie.name, ImportWizardMode.LpmmOpenie.title, "导入已抽取好的 LPMM OpenIE 数据"),
                    MaiChoiceOption(ImportWizardMode.LpmmConvert.name, ImportWizardMode.LpmmConvert.title, "将 LPMM 存储格式转换为可导入目录"),
                    MaiChoiceOption(ImportWizardMode.TemporalBackfill.name, ImportWizardMode.TemporalBackfill.title, "为已有记录补齐事件时间信息"),
                    MaiChoiceOption(
                        ImportWizardMode.MaiBotMigration.name,
                        ImportWizardMode.MaiBotMigration.title,
                        "从旧版 MaiBot SQLite 数据库迁移",
                    ),
                )
            }
        MaiCard(
            title = "选择导入方式",
            accentColor = MaiColor.accent,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            contentSpacing = 10.dp,
        ) {
            MemoryCollapsibleChoiceSelector(
                title = "导入方式",
                options = modeOptions,
                selectedId = state.wizardMode.name,
                onSelect = { name ->
                    val chosen = ImportWizardMode.entries.firstOrNull { it.name == name } ?: ImportWizardMode.Paste
                    onUpdate { it.copy(wizardMode = chosen, wizardResolvedPath = null) }
                },
                stateKey = "mem_import_wizard_mode",
            )
        }

        MaiCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            contentSpacing = 10.dp,
        ) {
            MaiText(text = state.wizardMode.title, role = MaiTextRole.Subtitle)
            when (state.wizardMode) {
                ImportWizardMode.Paste -> {
                    MaiTextField(
                        value = state.wizardName,
                        onValueChange = { v -> onUpdate { it.copy(wizardName = v) } },
                        label = "任务名称（可选）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MaiTextField(
                        value = state.wizardContentText,
                        onValueChange = { v -> onUpdate { it.copy(wizardContentText = v) } },
                        label = "粘贴文本或 OpenIE JSON 正文（上限 ${state.settings.maxPasteChars} 字）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ScopeAndInputModeBlock(state = state, chatTargets = chatTargets, onUpdate = onUpdate)
                }

                ImportWizardMode.Upload -> {
                    MaiTextField(
                        value = state.wizardName,
                        onValueChange = { v -> onUpdate { it.copy(wizardName = v) } },
                        label = "任务名称（可选）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MaiButton(
                        text = "选取待上传文件（支持多选 txt / md / json）",
                        onClick = onPickUploadFiles,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.wizardUploadFiles.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.wizardUploadFiles.forEachIndexed { idx, file ->
                                MaiCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    contentSpacing = 0.dp,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            MaiText(text = file.fileName, role = MaiTextRole.Body)
                                            MaiText(
                                                text = formatByteSize(file.bytes.size.toLong()),
                                                role = MaiTextRole.Caption,
                                                tone = MaiTextTone.Secondary,
                                            )
                                        }
                                        MaiButton(
                                            text = "移除",
                                            onClick = { onRemoveUploadFile(idx) },
                                            style = MaiButtonStyle.Text,
                                            size = MaiButtonSize.Small,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    state.wizardUploadProgress?.let { (done, total) ->
                        val ratio = if (total > 0L) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                        MaiMeter(fraction = ratio, modifier = Modifier.fillMaxWidth())
                    }
                    ScopeAndInputModeBlock(state = state, chatTargets = chatTargets, onUpdate = onUpdate)
                }

                ImportWizardMode.RawScan -> {
                    PathAliasSelector(
                        alias = state.wizardPathAlias,
                        relativePath = state.wizardRelativePath,
                        onAliasChange = { a -> onUpdate { it.copy(wizardPathAlias = a) } },
                        onRelativeChange = { p -> onUpdate { it.copy(wizardRelativePath = p) } },
                        onCheck = { onCheckPath(state.wizardPathAlias, state.wizardRelativePath, true) },
                    )
                    MaiSettingSwitch(
                        title = "递归扫描子目录",
                        checked = state.wizardRecursive,
                        onCheckedChange = { c -> onUpdate { it.copy(wizardRecursive = c) } },
                    )
                    ScopeAndInputModeBlock(state = state, chatTargets = chatTargets, onUpdate = onUpdate)
                }

                ImportWizardMode.LpmmOpenie -> {
                    PathAliasSelector(
                        alias = state.wizardPathAlias,
                        relativePath = state.wizardRelativePath,
                        onAliasChange = { a -> onUpdate { it.copy(wizardPathAlias = a) } },
                        onRelativeChange = { p -> onUpdate { it.copy(wizardRelativePath = p) } },
                        onCheck = { onCheckPath(state.wizardPathAlias, state.wizardRelativePath, true) },
                    )
                    MaiSettingSwitch(
                        title = "包含目录内全部 JSON 文件",
                        checked = state.wizardIncludeAllJson,
                        onCheckedChange = { c -> onUpdate { it.copy(wizardIncludeAllJson = c) } },
                    )
                    ScopeAndInputModeBlock(state = state, chatTargets = chatTargets, onUpdate = onUpdate, showInputMode = false)
                }

                ImportWizardMode.LpmmConvert -> {
                    MaiText(text = "源 LPMM 存储路径", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                    PathAliasSelector(
                        alias = state.wizardPathAlias,
                        relativePath = state.wizardRelativePath,
                        onAliasChange = { a -> onUpdate { it.copy(wizardPathAlias = a) } },
                        onRelativeChange = { p -> onUpdate { it.copy(wizardRelativePath = p) } },
                        onCheck = { onCheckPath(state.wizardPathAlias, state.wizardRelativePath, true) },
                    )
                    MaiText(text = "目标输出目录（须为空）", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                    PathAliasSelector(
                        alias = state.wizardTargetAlias,
                        relativePath = state.wizardTargetRelativePath,
                        onAliasChange = { a -> onUpdate { it.copy(wizardTargetAlias = a) } },
                        onRelativeChange = { p -> onUpdate { it.copy(wizardTargetRelativePath = p) } },
                        onCheck = { onCheckPath(state.wizardTargetAlias, state.wizardTargetRelativePath, false) },
                    )
                }

                ImportWizardMode.TemporalBackfill -> {
                    MaiSettingSwitch(
                        title = "仅演练不写入",
                        subtitle = "开启后只预览将回填的条数，不改动现有数据。",
                        checked = state.wizardDryRun,
                        onCheckedChange = { c -> onUpdate { it.copy(wizardDryRun = c) } },
                    )
                    MaiSettingSwitch(
                        title = "禁止回退到创建时间",
                        checked = state.wizardNoCreatedFallback,
                        onCheckedChange = { c -> onUpdate { it.copy(wizardNoCreatedFallback = c) } },
                    )
                    MaiTextField(
                        value = state.wizardLimitText,
                        onValueChange = { v -> onUpdate { it.copy(wizardLimitText = v) } },
                        label = "本批处理条数上限（可选正整数）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                ImportWizardMode.MaiBotMigration -> {
                    MaiTextField(
                        value = state.wizardSourceDb,
                        onValueChange = { v -> onUpdate { it.copy(wizardSourceDb = v) } },
                        label = "旧版数据库路径",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MaiText(
                        text = "目标数据目录：${state.settings.maibotTargetDataDir.ifBlank { "使用服务端默认目录" }}",
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                    MaiSettingSwitch(
                        title = "预演模式（不写入磁盘）",
                        checked = state.wizardDryRun,
                        onCheckedChange = { c -> onUpdate { it.copy(wizardDryRun = c) } },
                    )
                    MaiSettingSwitch(
                        title = "仅校验数据完整性",
                        checked = state.wizardVerifyOnly,
                        onCheckedChange = { c -> onUpdate { it.copy(wizardVerifyOnly = c) } },
                    )
                }
            }
        }

        state.wizardResolvedPath?.let { resolved ->
            val kindText =
                when {
                    resolved.isDir -> "目录"
                    resolved.isFile -> "文件"
                    else -> "未创建"
                }
            val existsText = if (resolved.exists) "已存在" else "不存在"
            MaiBanner(
                title = "路径校验通过",
                message = "${resolved.resolvedPath}（$existsText · $kindText）",
                status = MaiStatus.Success,
            )
        }

        val dedupeOptions =
            remember {
                listOf(
                    MaiChoiceOption("content_hash", "按内容哈希去重", "自动跳过已导入过的相同正文"),
                    MaiChoiceOption("manifest", "按导入清单去重", "仅跳过同一导入清单中已处理的条目"),
                    MaiChoiceOption("none", "不去重", "强制全部重新处理并写入"),
                )
            }
        val dedupeLabel = dedupeOptions.firstOrNull { it.id == state.wizardDedupePolicy }?.label ?: "按内容哈希去重"
        MaiExpandablePanel(
            title = "高级选项（可选）",
            subtitle = "${if (state.wizardLlmEnabled) "启用模型抽取" else "跳过模型抽取"} · $dedupeLabel",
            expanded = expandAdvanced,
            onToggleExpanded = { expandAdvanced = !expandAdvanced },
            stateKey = "mem_wizard_adv_panel",
            modifier = Modifier.fillMaxWidth(),
        ) {
            MaiSettingSwitch(
                title = "启用大模型抽取",
                checked = state.wizardLlmEnabled,
                onCheckedChange = { c -> onUpdate { it.copy(wizardLlmEnabled = c) } },
            )
            MemoryCollapsibleChoiceSelector(
                title = "去重策略",
                options = dedupeOptions,
                selectedId = state.wizardDedupePolicy,
                onSelect = { k -> onUpdate { it.copy(wizardDedupePolicy = k) } },
                stateKey = "mem_wizard_dedupe",
                modified = state.wizardDedupePolicy != "content_hash",
            )
        }

        val canSubmit =
            when (state.wizardMode) {
                ImportWizardMode.Paste -> state.wizardContentText.isNotBlank()
                ImportWizardMode.Upload -> state.wizardUploadFiles.isNotEmpty()
                else -> true
            }
        MaiButton(
            text = if (state.wizardSubmitting) "提交中…" else "创建并启动导入任务",
            onClick = onSubmit,
            enabled = !state.wizardSubmitting && canSubmit,
            style = MaiButtonStyle.Primary,
            size = MaiButtonSize.Medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ScopeAndInputModeBlock(
    state: MemoryTransferUiState,
    chatTargets: List<MemoryChatTargetOption>,
    onUpdate: ((MemoryTransferUiState) -> MemoryTransferUiState) -> Unit,
    showInputMode: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (showInputMode) {
            MaiSegmentedBar(
                options =
                    listOf(
                        MaiSegmentedOption("text", "纯文本"),
                        MaiSegmentedOption("json", "OpenIE JSON"),
                    ),
                selectedId = state.wizardInputMode,
                onSelect = { mode -> onUpdate { it.copy(wizardInputMode = mode) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        MaiSegmentedBar(
            options =
                listOf(
                    MaiSegmentedOption("global", "全局记忆"),
                    MaiSegmentedOption("chat", "指定聊天"),
                ),
            selectedId = state.wizardScopeType,
            onSelect = { scope -> onUpdate { it.copy(wizardScopeType = scope) } },
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.wizardScopeType == "chat") {
            MemoryChatStreamExpandableSelector(
                chatTargets = chatTargets,
                selectedChatId = state.wizardChatId,
                onSelectChat = { chatId -> onUpdate { it.copy(wizardChatId = chatId) } },
                stateKey = "mem_wizard_chat",
                emptyOptionLabel = null,
            )
        }
    }
}

@Composable
private fun PathAliasSelector(
    alias: String,
    relativePath: String,
    onAliasChange: (String) -> Unit,
    onRelativeChange: (String) -> Unit,
    onCheck: () -> Unit,
) {
    val aliasOptions =
        remember {
            listOf(
                MaiChoiceOption("raw", "原始目录", "读取服务端白名单原始文本目录"),
                MaiChoiceOption("lpmm", "LPMM 目录", "读取旧版 LPMM 数据与导出文件"),
                MaiChoiceOption("maibot", "旧库目录", "读取宿主旧版数据库目录"),
                MaiChoiceOption("converted", "转换输出目录", "读取已转换的中间文件目录"),
            )
        }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MemoryCollapsibleChoiceSelector(
            title = "白名单目录",
            options = aliasOptions,
            selectedId = alias,
            onSelect = onAliasChange,
            stateKey = "mem_wizard_path_alias",
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiTextField(
                value = relativePath,
                onValueChange = onRelativeChange,
                label = "相对路径（不含上级跳转或盘符）",
                modifier = Modifier.weight(1f),
            )
            MaiButton(text = "检查", onClick = onCheck, style = MaiButtonStyle.Secondary, size = MaiButtonSize.Medium)
        }
    }
}

/** 记忆包导出与下载三级页。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryBundleExportScreen(
    state: MemoryTransferUiState,
    chatTargets: List<MemoryChatTargetOption>,
    onUpdate: ((MemoryTransferUiState) -> MemoryTransferUiState) -> Unit,
    onRunExport: (preview: Boolean) -> Unit,
    onDownloadAndSave: (fileName: String) -> Unit,
) {
    val contentLevelOptions =
        remember {
            listOf(
                MaiChoiceOption("knowledge", "知识包", "仅导出提炼后的段落、实体、关系与事实，体积更轻"),
                MaiChoiceOption("full", "完整包", "导出完整长期记忆与全部关联上下文元数据"),
            )
        }
    val selectorTypeOptions =
        remember {
            listOf(
                MaiChoiceOption("all", "全部内容", "导出当前长期记忆库中的全部内容"),
                MaiChoiceOption("source", "按来源", "按来源标识筛选，多项用逗号分隔"),
                MaiChoiceOption("chat", "按聊天", "限定导出指定聊天流的关联记忆"),
                MaiChoiceOption("import_task", "按导入任务", "导出指定导入任务写入的记忆内容"),
                MaiChoiceOption("package", "按已安装包", "导出指定已安装记忆包对应的内容"),
                MaiChoiceOption("image", "按图片", "导出指定图片资产及其关联记忆"),
            )
        }
    val selectorValueLabel =
        when (state.exportSelectorType) {
            "source" -> "来源标识（多项用逗号分隔）"
            "import_task" -> "导入任务编号（多项用逗号分隔）"
            "package" -> "已安装记忆包编号（多项用逗号分隔）"
            "image" -> "图片资产编号（多项用逗号分隔）"
            else -> "范围标识（多项用逗号分隔）"
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MaiSpacing.page, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MaiCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            contentSpacing = 10.dp,
        ) {
            MaiText(text = "导出范围与内容级别", role = MaiTextRole.Subtitle)
            MemoryCollapsibleChoiceSelector(
                title = "内容级别",
                options = contentLevelOptions,
                selectedId = state.exportContentLevel,
                onSelect = { level -> onUpdate { it.copy(exportContentLevel = level) } },
                stateKey = "mem_bundle_export_level",
            )
            MemoryCollapsibleChoiceSelector(
                title = "导出范围",
                options = selectorTypeOptions,
                selectedId = state.exportSelectorType,
                onSelect = { selectorType ->
                    onUpdate { current ->
                        current.copy(
                            exportSelectorType = selectorType,
                            exportSelectorValue = if (selectorType == current.exportSelectorType) current.exportSelectorValue else "",
                        )
                    }
                },
                stateKey = "mem_bundle_export_scope",
                modified = state.exportSelectorType != "all",
            )
            if (state.exportSelectorType == "chat") {
                MemoryChatStreamExpandableSelector(
                    chatTargets = chatTargets,
                    selectedChatId = state.exportSelectorValue,
                    onSelectChat = { chatId -> onUpdate { it.copy(exportSelectorValue = chatId) } },
                    stateKey = "mem_bundle_export_chat",
                    emptyOptionLabel = null,
                )
            } else if (state.exportSelectorType != "all") {
                MaiTextField(
                    value = state.exportSelectorValue,
                    onValueChange = { v -> onUpdate { it.copy(exportSelectorValue = v) } },
                    label = selectorValueLabel,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        MaiCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            contentSpacing = 10.dp,
        ) {
            MaiText(text = "记忆包信息与附件", role = MaiTextRole.Subtitle)
            MaiTextField(
                value = state.exportPkgName,
                onValueChange = { v -> onUpdate { it.copy(exportPkgName = v) } },
                label = "记忆包名称",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MaiTextField(
                    value = state.exportPkgVersion,
                    onValueChange = { v -> onUpdate { it.copy(exportPkgVersion = v) } },
                    label = "版本号",
                    modifier = Modifier.weight(1f),
                )
                MaiTextField(
                    value = state.exportPkgAuthor,
                    onValueChange = { v -> onUpdate { it.copy(exportPkgAuthor = v) } },
                    label = "作者",
                    modifier = Modifier.weight(1f),
                )
            }
            MaiTextField(
                value = state.exportPkgDescription,
                onValueChange = { v -> onUpdate { it.copy(exportPkgDescription = v) } },
                label = "内容说明",
                modifier = Modifier.fillMaxWidth(),
            )
            MaiSettingSwitch(
                title = "包含向量数据",
                checked = state.exportIncludeVectors,
                onCheckedChange = { c -> onUpdate { it.copy(exportIncludeVectors = c) } },
            )
            MaiSettingSwitch(
                title = "包含图片资产",
                checked = state.exportIncludeImages,
                onCheckedChange = { c -> onUpdate { it.copy(exportIncludeImages = c) } },
            )
            MaiSettingSwitch(
                title = "包含图片关联文本",
                checked = state.exportIncludeImageRelated,
                onCheckedChange = { c -> onUpdate { it.copy(exportIncludeImageRelated = c) } },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MaiButton(
                text = "预览导出",
                onClick = { onRunExport(true) },
                enabled = !state.exportBusy,
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Medium,
                modifier = Modifier.weight(1f),
            )
            MaiButton(
                text = if (state.exportBusy) "导出中…" else "生成记忆包",
                onClick = { onRunExport(false) },
                enabled = !state.exportBusy,
                style = MaiButtonStyle.Primary,
                size = MaiButtonSize.Medium,
                modifier = Modifier.weight(1f),
            )
        }

        state.bundleDownloadProgress?.let { (done, total) ->
            val ratio = if (total > 0L) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
            MaiMeter(fraction = ratio, modifier = Modifier.fillMaxWidth())
        }

        state.exportResult?.let { res ->
            MaiCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                contentSpacing = 8.dp,
            ) {
                MaiText(
                    text = if (res.preview) "导出预览结果" else "导出完成：${res.fileName}",
                    role = MaiTextRole.Subtitle,
                )
                res.sizeBytes?.let { sz ->
                    MaiText(text = "归档体积：${formatByteSize(sz)}", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                }
                res.uncompressedSizeBytes?.let { sz ->
                    MaiText(text = "未压缩预计：${formatByteSize(sz)}", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    res.counts.forEach { (k, v) ->
                        MaiTag(text = "${formatBundleCountKey(k)} $v", tone = MaiTagTone.Muted)
                    }
                }
                if (!res.preview && res.fileName.isNotBlank()) {
                    MaiButton(
                        text = "下载并保存到本机",
                        onClick = { onDownloadAndSave(res.fileName) },
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

/** 记忆包预检与安装三级页。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryBundleImportScreen(
    state: MemoryTransferUiState,
    chatTargets: List<MemoryChatTargetOption>,
    onPickBundleFile: () -> Unit,
    onUpdate: ((MemoryTransferUiState) -> MemoryTransferUiState) -> Unit,
    onExecuteInstall: () -> Unit,
) {
    val scopeOptions =
        remember {
            listOf(
                MaiChoiceOption("global", "全局范围", "写入全局长期记忆空间"),
                MaiChoiceOption("chat", "指定聊天", "限定写入某个聊天流对应的作用域"),
            )
        }
    val modeOptions =
        remember {
            listOf(
                MaiChoiceOption("merge", "合并安装", "保留现有记忆并与记忆包增量合并"),
                MaiChoiceOption("restore", "覆盖恢复", "以记忆包内容覆盖目标范围内的现有记忆"),
            )
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MaiSpacing.page, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MaiButton(
            text = "选取 .amembundle 文件并自动预检",
            onClick = onPickBundleFile,
            enabled = !state.importBundleBusy,
            style = MaiButtonStyle.Primary,
            size = MaiButtonSize.Medium,
            modifier = Modifier.fillMaxWidth(),
        )

        if (state.importBundleFileName.isNotBlank()) {
            MaiText(text = "已选文件：${state.importBundleFileName}", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
        }

        state.importBundlePreview?.let { prev ->
            MaiCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                contentSpacing = 8.dp,
            ) {
                MaiText(
                    text = "预检报告：${prev.packageName.ifBlank { prev.fileName }} ${prev.packageVersion}",
                    role = MaiTextRole.Subtitle,
                )
                MaiText(
                    text = "内容级别：${formatBundleLevelLabel(prev.contentLevel)}",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    prev.counts.forEach { (k, v) -> MaiTag(text = "${formatBundleCountKey(k)} $v", tone = MaiTagTone.Muted) }
                }
            }

            MaiCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                contentSpacing = 10.dp,
            ) {
                MaiText(text = "安装范围与方式", role = MaiTextRole.Subtitle)
                MemoryCollapsibleChoiceSelector(
                    title = "安装范围",
                    options = scopeOptions,
                    selectedId = state.importBundleScopeType,
                    onSelect = { scope -> onUpdate { it.copy(importBundleScopeType = scope) } },
                    stateKey = "mem_bundle_import_scope",
                )
                if (state.importBundleScopeType == "chat") {
                    MemoryChatStreamExpandableSelector(
                        chatTargets = chatTargets,
                        selectedChatId = state.importBundleChatId,
                        onSelectChat = { chatId -> onUpdate { it.copy(importBundleChatId = chatId) } },
                        stateKey = "mem_bundle_import_chat",
                        emptyOptionLabel = null,
                    )
                }
                MemoryCollapsibleChoiceSelector(
                    title = "安装方式",
                    options = modeOptions,
                    selectedId = state.importBundleMode,
                    onSelect = { mode -> onUpdate { it.copy(importBundleMode = mode) } },
                    stateKey = "mem_bundle_import_mode",
                    modified = state.importBundleMode == "restore",
                )
                MaiButton(
                    text = if (state.importBundleBusy) "安装中…" else "确认安装记忆包",
                    onClick = onExecuteInstall,
                    enabled = !state.importBundleBusy,
                    style = if (state.importBundleMode == "restore") MaiButtonStyle.Danger else MaiButtonStyle.Primary,
                    size = MaiButtonSize.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        state.importBundleResult?.let { done ->
            val insertedSummary =
                done.inserted.entries.joinToString(" · ") { "${formatBundleCountKey(it.key)} ${it.value}" }
            MaiBanner(
                title = if (done.alreadyInstalled) "同版本记忆包已存在" else "记忆包安装完成",
                message = "安装编号 ${formatCompactId(
                    done.installationId,
                )}${if (insertedSummary.isNotBlank()) " · 写入 $insertedSummary" else ""}",
                status = MaiStatus.Success,
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

private fun formatBundleCountKey(raw: String): String =
    when (raw.lowercase()) {
        "paragraphs" -> "文本段"
        "entities" -> "实体"
        "relations" -> "关系"
        "facts", "claims" -> "事实"
        "episodes" -> "情景"
        "profiles" -> "画像"
        "images", "assets" -> "图片"
        "vectors" -> "向量"
        else -> raw
    }
