package io.github.chinokou.maipanel.feature.apps.memory.ui.explore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.runtime.mutableIntStateOf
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterChip
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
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
import io.github.chinokou.maipanel.core.ui.graph.MaiGraphCanvas
import io.github.chinokou.maipanel.core.ui.graph.MaiGraphData
import io.github.chinokou.maipanel.core.ui.graph.MaiGraphEdge
import io.github.chinokou.maipanel.core.ui.graph.MaiGraphLayoutMode
import io.github.chinokou.maipanel.core.ui.graph.MaiGraphNode
import io.github.chinokou.maipanel.core.ui.graph.MaiGraphNodeCategory
import io.github.chinokou.maipanel.core.ui.graph.MaiGraphSelection
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryDeleteSelectorSpec
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryEvidenceGraph
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGraphEdgeSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGraphNodeSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGraphSnapshot
import io.github.chinokou.maipanel.feature.apps.memory.ui.GraphCanvasViewMode
import io.github.chinokou.maipanel.feature.apps.memory.ui.MemoryExploreUiState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryCollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryErrorState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCompactId
import kotlin.math.ln

private enum class GraphCreateKind(
    val label: String,
) {
    Node("新增实体"),
    Edge("新增关系"),
}

/**
 * 全屏交互式知识图谱工作台：
 * 默认优先展示由真实关系串联的核心实体网络，点选节点先弹出底部轻量预览卡，
 * 支持一键切入三层证据子图（段落 -> 关系 -> 实体）或切换关系排行列表。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryGraphFullScreen(
    state: MemoryExploreUiState,
    searchDrawerExpanded: Boolean,
    settingsSheetOpen: Boolean,
    addSheetOpen: Boolean,
    onOpenAddSheet: () -> Unit,
    onDismissSettingsSheet: () -> Unit,
    onDismissAddSheet: () -> Unit,
    onSetViewMode: (GraphCanvasViewMode) -> Unit,
    onSetConnectedOnly: (Boolean) -> Unit,
    onToggleListMode: () -> Unit,
    onSelectLimit: (Int) -> Unit,
    onSelectPreviewNode: (String?) -> Unit,
    onOpenNodeEvidenceGraph: (String) -> Unit,
    onActivateEvidenceGraph: (MemoryEvidenceGraph, String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onInspectNode: (String) -> Unit,
    onInspectEdge: (source: String, target: String) -> Unit,
    onInspectParagraph: (String) -> Unit,
    onDismissDetail: () -> Unit,
    onCreateNode: (name: String, reason: String) -> Unit,
    onRenameNode: (oldName: String, newName: String, reason: String) -> Unit,
    onDeleteNodeDirect: (name: String, reason: String) -> Unit,
    onCreateEdge: (subject: String, predicate: String, objectName: String, confidence: Double, reason: String) -> Unit,
    onUpdateEdgeWeight: (hash: String, subject: String, objectName: String, weight: Double, reason: String) -> Unit,
    onDeleteEdgeDirect: (hash: String, subject: String, objectName: String, reason: String) -> Unit,
    onRequestDeletePreview: (mode: String, selector: MemoryDeleteSelectorSpec) -> Unit,
    onRetry: () -> Unit,
) {
    var selection by remember { mutableStateOf<MaiGraphSelection>(MaiGraphSelection.None) }

    val activeEvidenceGraph: MemoryEvidenceGraph? = state.activeEvidenceGraph
    val snapshotOrNull = (state.graphContent as? ContentState.Content)?.value
    val filteredSnapshot =
        remember(snapshotOrNull, state.graphConnectedOnly) {
            snapshotOrNull?.filterForCanvas(connectedOnly = state.graphConnectedOnly)
        }

    val isEvidenceMode = state.graphViewMode == GraphCanvasViewMode.EvidenceGraph && activeEvidenceGraph != null

    val bottomStatusSummary =
        when {
            isEvidenceMode -> {
                val prefix =
                    state.activeEvidenceLabel
                        .takeIf { it.isNotBlank() }
                        ?.let { "$it · " }
                        .orEmpty()
                "${prefix}${activeEvidenceGraph.nodes.size} 节点 / ${activeEvidenceGraph.edges.size} 连线"
            }

            filteredSnapshot != null && snapshotOrNull != null -> {
                "${filteredSnapshot.nodes.size} 节点 / ${filteredSnapshot.edges.size} 关系 · 全库 ${snapshotOrNull.totalNodes}"
            }

            else -> {
                ""
            }
        }

    Column(
        modifier = Modifier.fillMaxSize(),
    ) {
        // 顶栏展开的全库搜索栏
        AnimatedVisibility(visible = searchDrawerExpanded) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiInlineSearchField(
                        value = state.graphSearchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = "搜索全库实体或关系名称…",
                        onSubmit = onSearch,
                        modifier = Modifier.weight(1f),
                    )
                    MaiButton(
                        text = "定位",
                        onClick = onSearch,
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Small,
                    )
                }
                state.graphSearchResult?.takeIf { it.items.isNotEmpty() }?.let { searchRes ->
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        searchRes.items.take(10).forEach { hit ->
                            MaiFilterChip(
                                label = hit.title.take(18),
                                selected = false,
                                onClick = {
                                    if (hit.isEntity) {
                                        val targetName = hit.entityName.ifBlank { hit.title }
                                        selection = MaiGraphSelection.Node(targetName)
                                        onSelectPreviewNode(targetName)
                                        onInspectNode(targetName)
                                    } else {
                                        onInspectEdge(hit.subject, hit.objectName)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            when (val content = state.graphContent) {
                is ContentState.Loading -> {
                    MaiLoadingState(description = "正在加载知识图谱…")
                }

                is ContentState.Failed -> {
                    MemoryErrorState(error = content.error, onRetry = onRetry)
                }

                is ContentState.Empty -> {
                    MaiEmptyState(title = "知识图谱为空", description = "尚未抽取任何实体或关系。")
                }

                is ContentState.Content -> {
                    val snapshot = content.value
                    val activeSnapshot = filteredSnapshot ?: snapshot
                    val graphData: MaiGraphData =
                        remember(activeSnapshot, activeEvidenceGraph, isEvidenceMode) {
                            if (isEvidenceMode) {
                                activeEvidenceGraph.toMaiGraphData()
                            } else {
                                activeSnapshot.toMaiGraphData()
                            }
                        }

                    if (state.graphShowListMode) {
                        GraphRankedList(
                            snapshot = snapshot,
                            onFocusOnCanvas = { nodeId ->
                                selection = MaiGraphSelection.Node(nodeId)
                                onSelectPreviewNode(nodeId)
                                onToggleListMode()
                            },
                            onInspectNode = onInspectNode,
                            onInspectEdge = onInspectEdge,
                        )
                    } else if (graphData.nodes.isEmpty()) {
                        MaiEmptyState(title = "无可绘制节点", description = "点选实体或调整图谱筛选条件查看。")
                    } else {
                        MaiGraphCanvas(
                            data = graphData,
                            selection = selection,
                            onSelect = { sel ->
                                selection = sel
                                when (sel) {
                                    is MaiGraphSelection.Node -> {
                                        if (isEvidenceMode) {
                                            val evNode = activeEvidenceGraph.nodes.firstOrNull { it.id == sel.nodeId }
                                            if (evNode != null) {
                                                when (evNode.type.lowercase()) {
                                                    "paragraph" -> if (evNode.hash.isNotBlank()) onInspectParagraph(evNode.hash)
                                                    else -> onInspectNode(evNode.entityName.ifBlank { evNode.content })
                                                }
                                            }
                                        } else {
                                            // 实体图轻触节点：先高亮一跳关系并弹出底部轻预览卡，避免误触直接弹窗遮屏。
                                            onSelectPreviewNode(sel.nodeId)
                                        }
                                    }

                                    is MaiGraphSelection.Edge -> {
                                        onSelectPreviewNode(null)
                                        if (isEvidenceMode) {
                                            val evEdge = activeEvidenceGraph.edges.firstOrNull { it.id == sel.edgeId }
                                            if (evEdge != null) {
                                                val srcNode = activeEvidenceGraph.nodes.firstOrNull { it.id == evEdge.source }
                                                val dstNode = activeEvidenceGraph.nodes.firstOrNull { it.id == evEdge.target }
                                                when {
                                                    srcNode != null && srcNode.type.equals("paragraph", ignoreCase = true) &&
                                                        srcNode.hash.isNotBlank() -> {
                                                        onInspectParagraph(srcNode.hash)
                                                    }

                                                    dstNode != null && dstNode.type.equals("paragraph", ignoreCase = true) &&
                                                        dstNode.hash.isNotBlank() -> {
                                                        onInspectParagraph(dstNode.hash)
                                                    }

                                                    else -> {
                                                        val srcName = srcNode?.entityName?.ifBlank { srcNode.content } ?: evEdge.source
                                                        val dstName = dstNode?.entityName?.ifBlank { dstNode.content } ?: evEdge.target
                                                        onInspectEdge(srcName, dstName)
                                                    }
                                                }
                                            }
                                        } else {
                                            val edge = activeSnapshot.edges.firstOrNull { it.id == sel.edgeId }
                                            if (edge != null) {
                                                onInspectEdge(edge.source, edge.target)
                                            }
                                        }
                                    }

                                    MaiGraphSelection.None -> {
                                        onSelectPreviewNode(null)
                                    }
                                }
                            },
                            layoutMode =
                                if (isEvidenceMode) {
                                    MaiGraphLayoutMode.LayeredHierarchy
                                } else {
                                    MaiGraphLayoutMode.ForceDirected
                                },
                            focusNodeId = if (isEvidenceMode) null else state.graphFocusNodeId,
                            focusRequestToken = if (isEvidenceMode) 0 else state.graphFocusToken,
                            statusSummary = bottomStatusSummary,
                            footerLeadingActionLabel = if (isEvidenceMode) "返回关系网" else null,
                            onFooterLeadingAction =
                                if (isEvidenceMode) {
                                    {
                                        selection = MaiGraphSelection.None
                                        onSetViewMode(GraphCanvasViewMode.EntityGraph)
                                    }
                                } else {
                                    null
                                },
                            modifier = Modifier.fillMaxSize(),
                        )

                        // 证据子图顶部图例
                        if (isEvidenceMode) {
                            Row(
                                modifier =
                                    Modifier
                                        .align(Alignment.TopStart)
                                        .padding(horizontal = MaiSpacing.page, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                MaiTag(text = "绿 · 原文段落", tone = MaiTagTone.Status(MaiStatus.Success))
                                MaiTag(text = "橙 · 关系三元组", tone = MaiTagTone.Status(MaiStatus.Warning))
                                MaiTag(text = "蓝 · 涉及实体", tone = MaiTagTone.Status(MaiStatus.Info))
                            }
                        }

                        // 底部轻量预览卡：点击画布节点后显示相邻关系摘要，再决定打开详情或三层证据子图
                        val previewNodeId = state.graphSelectedPreviewNodeId
                        val previewNode =
                            remember(previewNodeId, activeSnapshot) {
                                previewNodeId?.let { id -> activeSnapshot.nodes.firstOrNull { it.id == id } }
                            }
                        val previewEdges =
                            remember(previewNodeId, activeSnapshot) {
                                if (previewNodeId == null) {
                                    emptyList()
                                } else {
                                    activeSnapshot.edges
                                        .filter { it.source == previewNodeId || it.target == previewNodeId }
                                        .sortedByDescending { it.evidenceCount }
                                }
                            }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !isEvidenceMode && previewNode != null,
                            enter = slideInVertically { it / 2 } + fadeIn(),
                            exit = slideOutVertically { it / 2 } + fadeOut(),
                            modifier =
                                Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = MaiSpacing.page, end = MaiSpacing.page, bottom = 62.dp),
                        ) {
                            previewNode?.let { node ->
                                GraphNodeQuickPreviewCard(
                                    node = node,
                                    connectedEdges = previewEdges,
                                    onOpenEvidence = {
                                        selection = MaiGraphSelection.None
                                        onOpenNodeEvidenceGraph(node.id)
                                    },
                                    onInspectDetail = { onInspectNode(node.id) },
                                    onSelectNeighbor = { neighborId ->
                                        selection = MaiGraphSelection.Node(neighborId)
                                        onSelectPreviewNode(neighborId)
                                    },
                                    onDismiss = {
                                        selection = MaiGraphSelection.None
                                        onSelectPreviewNode(null)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (state.graphDetailLoading) {
                MaiCard(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    contentSpacing = 0.dp,
                ) {
                    MaiText(text = "正在加载节点详情…", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                }
            }
        }
    }

    // 视图与节点过滤设置浮层
    if (settingsSheetOpen) {
        val viewModeOptions =
            remember {
                listOf(
                    MaiChoiceOption(id = "entity", label = "实体关系网", description = "展示实体之间的关联网络"),
                    MaiChoiceOption(id = "evidence", label = "三层证据子图", description = "按原文段落 -> 关系 -> 实体展开支撑证据"),
                )
            }
        val limitOptions =
            remember {
                listOf(120, 240, 500, 1500).map { limit ->
                    MaiChoiceOption(id = limit.toString(), label = "最多 $limit 个节点")
                }
            }
        MaiEditorSheet(
            visible = true,
            title = "图谱筛选与操作",
            onDismiss = onDismissSettingsSheet,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MaiCard(
                    title = "显示范围",
                    accentColor = MaiColor.accent,
                    contentPadding = PaddingValues(14.dp),
                    contentSpacing = 10.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MaiSettingSwitch(
                        title = "仅展示有关系连线的实体",
                        subtitle = "自动过滤无连线的零散孤立节点，聚焦真实知识关系网",
                        checked = state.graphConnectedOnly,
                        onCheckedChange = onSetConnectedOnly,
                    )
                    MemoryCollapsibleChoiceSelector(
                        title = "图谱视图",
                        options = viewModeOptions,
                        selectedId = if (state.graphViewMode == GraphCanvasViewMode.EvidenceGraph) "evidence" else "entity",
                        onSelect = { id ->
                            onSetViewMode(
                                if (id == "evidence") GraphCanvasViewMode.EvidenceGraph else GraphCanvasViewMode.EntityGraph,
                            )
                        },
                        stateKey = "mem_graph_view_mode",
                        modified = state.graphViewMode == GraphCanvasViewMode.EvidenceGraph,
                    )
                    if (!state.graphConnectedOnly) {
                        MemoryCollapsibleChoiceSelector(
                            title = "孤立模式节点上限",
                            options = limitOptions,
                            selectedId = state.graphNodeLimit.toString(),
                            onSelect = { id -> id.toIntOrNull()?.let(onSelectLimit) },
                            stateKey = "mem_graph_node_limit",
                            modified = state.graphNodeLimit != 500,
                        )
                    }
                }
                MaiButton(
                    text = "新增实体或关系",
                    onClick = {
                        onDismissSettingsSheet()
                        onOpenAddSheet()
                    },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    // 新增实体 / 关系统一浮层
    if (addSheetOpen) {
        var createKind by remember { mutableStateOf(GraphCreateKind.Node) }
        var nodeName by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf("") }
        var predicate by remember { mutableStateOf("") }
        var objectName by remember { mutableStateOf("") }
        var confidence by remember { mutableStateOf("1.0") }
        var reason by remember { mutableStateOf("") }

        val parsedConf = confidence.trim().toDoubleOrNull()
        val canConfirm =
            !state.graphMutating &&
                when (createKind) {
                    GraphCreateKind.Node -> {
                        nodeName.isNotBlank()
                    }

                    GraphCreateKind.Edge -> {
                        subject.isNotBlank() &&
                            predicate.isNotBlank() &&
                            objectName.isNotBlank() &&
                            parsedConf != null &&
                            parsedConf in 0.0..1.0
                    }
                }

        MaiEditorSheet(
            visible = true,
            title = "新增图谱内容",
            onDismiss = onDismissAddSheet,
            confirmLabel = "创建",
            onConfirm = {
                when (createKind) {
                    GraphCreateKind.Node -> {
                        onCreateNode(nodeName.trim(), reason.trim())
                    }

                    GraphCreateKind.Edge -> {
                        onCreateEdge(
                            subject.trim(),
                            predicate.trim(),
                            objectName.trim(),
                            parsedConf ?: 1.0,
                            reason.trim(),
                        )
                    }
                }
                onDismissAddSheet()
            },
            confirmEnabled = canConfirm,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MaiSegmentedBar(
                    options = GraphCreateKind.entries.map { MaiSegmentedOption(it.name, it.label) },
                    selectedId = createKind.name,
                    onSelect = { id -> createKind = GraphCreateKind.entries.firstOrNull { it.name == id } ?: GraphCreateKind.Node },
                )
                when (createKind) {
                    GraphCreateKind.Node -> {
                        MaiTextField(
                            value = nodeName,
                            onValueChange = { nodeName = it },
                            label = "实体名称",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    GraphCreateKind.Edge -> {
                        MaiTextField(
                            value = subject,
                            onValueChange = { subject = it },
                            label = "起始实体（主语）",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        MaiTextField(
                            value = predicate,
                            onValueChange = { predicate = it },
                            label = "关系描述（谓语）",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        MaiTextField(
                            value = objectName,
                            onValueChange = { objectName = it },
                            label = "目标实体（宾语）",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        MaiTextField(
                            value = confidence,
                            onValueChange = { input ->
                                if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                                    confidence = input
                                }
                            },
                            label = "置信度（0.0 到 1.0）",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                MaiTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "备注原因（可选）",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    // 节点详情浮层
    state.selectedNodeDetail?.let { node ->
        var renameInput by remember(node.id) { mutableStateOf(node.name) }
        MaiEditorSheet(
            visible = true,
            title = "实体：${node.name}",
            onDismiss = onDismissDetail,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val hashSuffix = if (node.hash.isNotBlank()) " · 编号 ${formatCompactId(node.hash)}" else ""
                MaiText(
                    text = "出现 ${node.appearanceCount} 次 · 有效证据 ${node.activeEvidenceCount} 条$hashSuffix",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                node.evidenceGraph?.let { evGraph ->
                    MaiButton(
                        text = "在画布展开三层证据子图",
                        onClick = {
                            onActivateEvidenceGraph(evGraph, node.name)
                            onDismissDetail()
                        },
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Small,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiTextField(
                        value = renameInput,
                        onValueChange = { renameInput = it },
                        label = "重命名实体",
                        modifier = Modifier.weight(1f),
                    )
                    MaiButton(
                        text = "改名",
                        onClick = { onRenameNode(node.name, renameInput, "图谱工作台重命名") },
                        enabled = !state.graphMutating && renameInput.isNotBlank() && renameInput != node.name,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MaiButton(
                        text = "删除节点",
                        onClick = { onDeleteNodeDirect(node.name, "图谱删除节点") },
                        enabled = !state.graphMutating,
                        style = MaiButtonStyle.Danger,
                        size = MaiButtonSize.Small,
                        modifier = Modifier.weight(1f),
                    )
                    MaiButton(
                        text = "预览删除（含段落）",
                        onClick = {
                            onDismissDetail()
                            onRequestDeletePreview(
                                "entity",
                                MemoryDeleteSelectorSpec.EntityNames(
                                    names = listOf(node.name),
                                    includeSupportingParagraphs = true,
                                ),
                            )
                        },
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (node.relations.isNotEmpty()) {
                    MaiText(text = "关联关系（${node.relations.size}）", role = MaiTextRole.Subtitle)
                    node.relations.take(12).forEach { rel ->
                        MaiText(
                            text = "• ${rel.subject} —[${rel.predicate}]→ ${rel.objectName}（${"%.2f".format(rel.confidence)}）",
                            role = MaiTextRole.Caption,
                        )
                    }
                }
                if (node.paragraphs.isNotEmpty()) {
                    MaiText(text = "支撑原文段落（${node.paragraphs.size}）", role = MaiTextRole.Subtitle)
                    node.paragraphs.take(6).forEach { para ->
                        MaiCard(
                            modifier = Modifier.fillMaxWidth().clickable { onInspectParagraph(para.hash) },
                            contentPadding = PaddingValues(10.dp),
                            contentSpacing = 0.dp,
                        ) {
                            MaiText(text = para.preview, role = MaiTextRole.Caption, maxLines = 3)
                        }
                    }
                }
            }
        }
    }

    // 边详情浮层
    state.selectedEdgeDetail?.let { detail ->
        val firstRel = detail.relations.firstOrNull()
        var weightText by remember(detail.edge.id) {
            mutableStateOf("%.2f".format(firstRel?.confidence ?: detail.edge.weight))
        }
        MaiEditorSheet(
            visible = true,
            title = "关系：${detail.edge.source} → ${detail.edge.target}",
            onDismiss = onDismissDetail,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MaiText(
                    text = "关系数 ${detail.edge.relationCount} · 证据 ${detail.edge.evidenceCount} 条 · 权重 ${"%.2f".format(detail.edge.weight)}",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                detail.evidenceGraph?.let { evGraph ->
                    MaiButton(
                        text = "在画布展开三层证据子图",
                        onClick = {
                            onActivateEvidenceGraph(evGraph, "${detail.edge.source} → ${detail.edge.target}")
                            onDismissDetail()
                        },
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Small,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiTextField(
                        value = weightText,
                        onValueChange = { input ->
                            if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                                weightText = input
                            }
                        },
                        label = "置信度权重（0.0 到 1.0）",
                        modifier = Modifier.weight(1f),
                    )
                    MaiButton(
                        text = "应用",
                        onClick = {
                            weightText.toDoubleOrNull()?.let { w ->
                                onUpdateEdgeWeight(
                                    firstRel?.hash.orEmpty(),
                                    detail.edge.source,
                                    detail.edge.target,
                                    w.coerceIn(0.0, 1.0),
                                    "图谱调整权重",
                                )
                            }
                        },
                        enabled = !state.graphMutating && weightText.toDoubleOrNull() != null,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MaiButton(
                        text = "删除关系边",
                        onClick = {
                            onDeleteEdgeDirect(
                                firstRel?.hash.orEmpty(),
                                detail.edge.source,
                                detail.edge.target,
                                "图谱删除边",
                            )
                        },
                        enabled = !state.graphMutating,
                        style = MaiButtonStyle.Danger,
                        size = MaiButtonSize.Small,
                        modifier = Modifier.weight(1f),
                    )
                    if (detail.edge.relationHashes.isNotEmpty()) {
                        MaiButton(
                            text = "预览删除",
                            onClick = {
                                onDismissDetail()
                                onRequestDeletePreview("relation", MemoryDeleteSelectorSpec.Hashes(detail.edge.relationHashes))
                            },
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Small,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                detail.relations.forEach { rel ->
                    MaiText(text = "• ${rel.subject} —[${rel.predicate}]→ ${rel.objectName}", role = MaiTextRole.Body)
                }
            }
        }
    }

    // 段落详情浮层
    state.selectedParagraphDetail?.let { para ->
        MaiEditorSheet(
            visible = true,
            title = "证据原文段落",
            onDismiss = onDismissDetail,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MaiText(
                    text = "实体 ${para.entityCount} · 关系 ${para.relationCount}",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                MaiText(text = para.content, role = MaiTextRole.Body)
                MaiButton(
                    text = "预览删除此文本段",
                    onClick = {
                        onDismissDetail()
                        onRequestDeletePreview("paragraph", MemoryDeleteSelectorSpec.Hashes(listOf(para.hash)))
                    },
                    style = MaiButtonStyle.Danger,
                    size = MaiButtonSize.Small,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GraphNodeQuickPreviewCard(
    node: MemoryGraphNodeSummary,
    connectedEdges: List<MemoryGraphEdgeSummary>,
    onOpenEvidence: () -> Unit,
    onInspectDetail: () -> Unit,
    onSelectNeighbor: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    MaiCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = MaiColor.accent,
        contentPadding = PaddingValues(12.dp),
        contentSpacing = 8.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                MaiText(
                    text = node.name,
                    role = MaiTextRole.Subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val totalEvidence = connectedEdges.sumOf { it.evidenceCount }
                MaiText(
                    text = "${connectedEdges.size} 条关联关系 · $totalEvidence 条支撑证据",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MaiButton(
                    text = "证据子图",
                    onClick = onOpenEvidence,
                    style = MaiButtonStyle.Primary,
                    size = MaiButtonSize.Small,
                )
                MaiButton(
                    text = "详情",
                    onClick = onInspectDetail,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
                MaiButton(
                    text = "收起",
                    onClick = onDismiss,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
            }
        }
        if (connectedEdges.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                connectedEdges.take(6).forEach { edge ->
                    val other = if (edge.source == node.id) edge.target else edge.source
                    val chipText =
                        if (edge.label.isNotBlank()) {
                            "${edge.label} · $other"
                        } else {
                            other
                        }
                    MaiFilterChip(
                        label = chipText.take(22),
                        selected = false,
                        onClick = { onSelectNeighbor(other) },
                    )
                }
            }
        }
    }
}

/** 关系排行与核心实体列表模式：默认按支撑证据数从高到低排列，单手快速阅览全部知识关系。 */
@Composable
private fun GraphRankedList(
    snapshot: MemoryGraphSnapshot,
    onFocusOnCanvas: (String) -> Unit,
    onInspectNode: (String) -> Unit,
    onInspectEdge: (String, String) -> Unit,
) {
    var listTab by remember { mutableIntStateOf(0) }
    val rankedEdges =
        remember(snapshot.edges) {
            snapshot.edges.sortedWith(
                compareByDescending<MemoryGraphEdgeSummary> { it.evidenceCount }
                    .thenByDescending { it.relationCount }
                    .thenBy { it.source },
            )
        }
    val rankedNodes =
        remember(snapshot.nodes, snapshot.edges) {
            val degreeCount = HashMap<String, Int>()
            val evidenceSum = HashMap<String, Int>()
            for (edge in snapshot.edges) {
                degreeCount[edge.source] = (degreeCount[edge.source] ?: 0) + 1
                degreeCount[edge.target] = (degreeCount[edge.target] ?: 0) + 1
                evidenceSum[edge.source] = (evidenceSum[edge.source] ?: 0) + edge.evidenceCount
                evidenceSum[edge.target] = (evidenceSum[edge.target] ?: 0) + edge.evidenceCount
            }
            snapshot.nodes
                .filter { (degreeCount[it.id] ?: 0) > 0 }
                .ifEmpty { snapshot.nodes.take(120) }
                .sortedWith(
                    compareByDescending<MemoryGraphNodeSummary> { degreeCount[it.id] ?: 0 }
                        .thenByDescending { evidenceSum[it.id] ?: 0 }
                        .thenBy { it.name },
                ).map { node ->
                    Triple(node, degreeCount[node.id] ?: 0, evidenceSum[node.id] ?: 0)
                }
        }

    Column(modifier = Modifier.fillMaxSize()) {
        MaiSegmentedBar(
            options =
                listOf(
                    MaiSegmentedOption("0", "关系榜（${rankedEdges.size}）"),
                    MaiSegmentedOption("1", "核心实体（${rankedNodes.size}）"),
                ),
            selectedId = listTab.toString(),
            onSelect = { id -> listTab = id.toIntOrNull() ?: 0 },
            modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = 6.dp),
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (listTab == 0) {
                if (rankedEdges.isEmpty()) {
                    item(key = "no_edges") {
                        MaiEmptyState(title = "暂无关系边", description = "当前知识图谱尚未形成实体关系。")
                    }
                } else {
                    items(rankedEdges, key = { "edge_${it.id}" }) { edge ->
                        MaiCard(
                            modifier = Modifier.fillMaxWidth().clickable { onInspectEdge(edge.source, edge.target) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            contentSpacing = 6.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MaiText(
                                    text = "${edge.source} → ${edge.target}",
                                    role = MaiTextRole.Subtitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (edge.label.isNotBlank()) {
                                    MaiTag(text = edge.label, tone = MaiTagTone.Status(MaiStatus.Info))
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MaiText(
                                    text = "${edge.relationCount} 条关系 · ${edge.evidenceCount} 条证据",
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                                MaiFilterChip(
                                    label = "画布定位",
                                    selected = false,
                                    onClick = { onFocusOnCanvas(edge.source) },
                                )
                            }
                        }
                    }
                }
            } else {
                items(rankedNodes, key = { "node_${it.first.id}" }) { (node, deg, evSum) ->
                    MaiCard(
                        modifier = Modifier.fillMaxWidth().clickable { onInspectNode(node.id) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        contentSpacing = 4.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                MaiText(text = node.name, role = MaiTextRole.Subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                MaiText(
                                    text = "$deg 条关联关系 · $evSum 条支撑证据",
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                            MaiFilterChip(
                                label = "画布定位",
                                selected = false,
                                onClick = { onFocusOnCanvas(node.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 根据用户筛选过滤孤立节点，确保有真实关系时默认聚焦核心连通实体网络。 */
internal fun MemoryGraphSnapshot.filterForCanvas(connectedOnly: Boolean): MemoryGraphSnapshot {
    if (!connectedOnly || edges.isEmpty()) {
        return this
    }
    val connectedIds = HashSet<String>(edges.size * 2)
    for (edge in edges) {
        connectedIds += edge.source
        connectedIds += edge.target
    }
    val nodeById = nodes.associateBy { it.id }
    val keptNodes =
        connectedIds.map { id ->
            nodeById[id] ?: MemoryGraphNodeSummary(id = id, name = id, attributesPretty = "")
        }
    return copy(nodes = keptNodes)
}

private fun MemoryGraphSnapshot.toMaiGraphData(): MaiGraphData {
    val degreeMap = HashMap<String, Int>()
    val evidenceMap = HashMap<String, Int>()
    for (edge in edges) {
        degreeMap[edge.source] = (degreeMap[edge.source] ?: 0) + 1
        degreeMap[edge.target] = (degreeMap[edge.target] ?: 0) + 1
        evidenceMap[edge.source] = (evidenceMap[edge.source] ?: 0) + edge.evidenceCount
        evidenceMap[edge.target] = (evidenceMap[edge.target] ?: 0) + edge.evidenceCount
    }
    val topHubId = degreeMap.maxByOrNull { it.value }?.key
    return MaiGraphData(
        nodes =
            nodes.map { n ->
                val deg = degreeMap[n.id] ?: 0
                val ev = evidenceMap[n.id] ?: 0
                val weight = (1f + ln((deg + 1).toDouble()).toFloat() * 1.6f + ln((ev + 1).toDouble()).toFloat() * 0.45f).coerceIn(1f, 8f)
                MaiGraphNode(
                    id = n.id,
                    label = n.name,
                    category = if (n.id == topHubId && deg >= 3) MaiGraphNodeCategory.Focus else MaiGraphNodeCategory.Primary,
                    weight = weight,
                    emphasized = n.id == topHubId && deg >= 3,
                )
            },
        edges =
            edges.map { e ->
                val scaledWeight = (1f + ln((e.evidenceCount + 1).toDouble()).toFloat() * 0.65f).coerceIn(0.8f, 4f)
                MaiGraphEdge(
                    id = e.id,
                    sourceId = e.source,
                    targetId = e.target,
                    label = e.label,
                    weight = scaledWeight,
                    directed = true,
                )
            },
    )
}

private fun MemoryEvidenceGraph.toMaiGraphData(): MaiGraphData =
    MaiGraphData(
        nodes =
            nodes.map { n ->
                val cat =
                    when {
                        n.entityName in focusEntities -> MaiGraphNodeCategory.Focus
                        n.type.equals("paragraph", ignoreCase = true) -> MaiGraphNodeCategory.Evidence
                        n.type.equals("relation", ignoreCase = true) -> MaiGraphNodeCategory.Secondary
                        else -> MaiGraphNodeCategory.Primary
                    }
                val limit = if (cat == MaiGraphNodeCategory.Evidence) 34 else 22
                MaiGraphNode(
                    id = n.id,
                    label = n.content.take(limit) + if (n.content.length > limit) "…" else "",
                    category = cat,
                    emphasized = cat == MaiGraphNodeCategory.Focus,
                )
            },
        edges =
            edges.map { e ->
                MaiGraphEdge(
                    id = e.id,
                    sourceId = e.source,
                    targetId = e.target,
                    label = formatEvidenceEdgeLabel(e.label),
                    weight = e.weight.toFloat().coerceIn(0.8f, 3.5f),
                    directed = true,
                )
            },
    )

private fun formatEvidenceEdgeLabel(raw: String): String =
    when (raw.trim().lowercase()) {
        "mentions" -> "提及"
        "supports" -> "支撑"
        "subject" -> "主体"
        "object" -> "客体"
        else -> raw
    }
