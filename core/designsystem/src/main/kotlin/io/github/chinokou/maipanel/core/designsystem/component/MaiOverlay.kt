package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.safe.requiresConfirmationText
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 对话框：标题、正文、确认与取消。
 *
 * 载体是自绘的面板材质（docs/ARCHITECTURE.md §11.4 第 3 条）：`Dialog` 加 `MaiSurface(Panel)`，
 * 不再使用 Material 的 `AlertDialog`。确认按钮的文字由调用方给出。
 *
 * @param title 标题。
 * @param text 正文。
 * @param confirmLabel 确认按钮文字。
 * @param onConfirm 确认回调。
 * @param onDismiss 取消与关闭回调。
 * @param modifier 修饰符。
 * @param dismissLabel 取消按钮文字。
 */
@Composable
public fun MaiDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String = stringResource(R.string.mai_action_cancel),
) {
    MaiDialogCard(
        title = title,
        onDismiss = onDismiss,
        modifier = modifier,
        body = { MaiText(text = text, role = MaiTextRole.Body, tone = MaiTextTone.Secondary) },
        buttons = {
            MaiButton(text = dismissLabel, onClick = onDismiss, style = MaiButtonStyle.Text)
            Spacer(modifier = Modifier.size(MaiSpacing.inline))
            MaiButton(text = confirmLabel, onClick = onConfirm)
        },
    )
}

/**
 * 自定义内容的对话框：载体与 [MaiDialog] 相同，正文与按钮由调用方给出。
 *
 * 用于需要在正文里放可滚动文字、附加说明或自定义操作的确认场景。
 *
 * @param title 标题。
 * @param onDismiss 关闭回调；外部点击、返回键与关闭按钮都走它。
 * @param modifier 修饰符。
 * @param titleTrailing 可选标题行右侧扩展槽（例如状态与刷新胶囊）。
 * @param body 正文内容。
 * @param buttons 按钮行内容，右对齐；为空时不渲染底部按钮区。
 */
@Composable
public fun MaiDialogContent(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    titleTrailing: (@Composable () -> Unit)? = null,
    body: @Composable () -> Unit,
    buttons: (@Composable () -> Unit)? = null,
) {
    MaiDialogCard(
        title = title,
        onDismiss = onDismiss,
        modifier = modifier,
        titleTrailing = titleTrailing,
        body = body,
        buttons = buttons,
    )
}

/**
 * 确认面板：风险等级、变更摘要与文案资源。
 *
 * 破坏性等级要求输入确认文字后才能确认；输入框与确认按钮的语义标记由组件提供。
 *
 * @param riskLevel 风险等级。
 * @param title 标题。
 * @param summary 变更摘要。
 * @param confirmLabel 确认按钮文字，也是要求输入的确认文字。
 * @param onConfirm 确认回调。
 * @param onDismiss 取消与关闭回调。
 * @param modifier 修饰符。
 * @param dismissLabel 取消按钮文字。
 */
@Composable
public fun MaiConfirmPanel(
    riskLevel: MaiRiskLevel,
    title: String,
    summary: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String = stringResource(R.string.mai_action_cancel),
) {
    val requiresText: Boolean = riskLevel.requiresConfirmationText
    var confirmation: String by rememberSaveable { mutableStateOf("") }
    val confirmed: Boolean = !requiresText || confirmation == confirmLabel
    MaiDialogCard(
        title = title,
        onDismiss = onDismiss,
        modifier = modifier,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                MaiText(text = summary, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
                if (requiresText) {
                    MaiText(
                        text = stringResource(R.string.mai_confirm_type_hint, confirmLabel),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.DangerText,
                    )
                    MaiTextField(
                        value = confirmation,
                        onValueChange = { confirmation = it },
                        label = confirmLabel,
                        modifier = Modifier.testTag(MaiTestTags.CONFIRM_INPUT),
                    )
                }
            }
        },
        buttons = {
            MaiButton(text = dismissLabel, onClick = onDismiss, style = MaiButtonStyle.Text)
            Spacer(modifier = Modifier.size(MaiSpacing.inline))
            MaiButton(
                text = confirmLabel,
                onClick = onConfirm,
                modifier = Modifier.testTag(MaiTestTags.CONFIRM_ACTION),
                style =
                    if (riskLevel == MaiRiskLevel.Irreversible || riskLevel == MaiRiskLevel.Destructive) {
                        MaiButtonStyle.Danger
                    } else {
                        MaiButtonStyle.Primary
                    },
                enabled = confirmed,
            )
        },
    )
}

/** 对话框的公共外壳：全屏遮罩加面板材质，标题在上、按钮在右下。 */
@Composable
private fun MaiDialogCard(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier,
    body: @Composable () -> Unit,
    buttons: (@Composable () -> Unit)?,
    titleTrailing: (@Composable () -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaiColor.floatShadow)
                    .pointerInput(onDismiss) {
                        detectTapGestures { onDismiss() }
                    },
            contentAlignment = Alignment.Center,
        ) {
            MaiSurface(
                kind = MaiSurfaceKind.Panel,
                shape = MaiShape.dialog,
                modifier =
                    modifier
                        .fillMaxWidth()
                        .padding(MaiSpacing.page)
                        .pointerInput(Unit) {
                            detectTapGestures { }
                        },
                contentPadding = PaddingValues(MaiSpacing.section),
            ) {
                Column {
                    if (titleTrailing == null) {
                        MaiText(text = title, role = MaiTextRole.Subtitle)
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiText(
                                text = title,
                                role = MaiTextRole.Subtitle,
                                modifier = Modifier.weight(1f),
                            )
                            titleTrailing()
                        }
                    }
                    Spacer(modifier = Modifier.height(MaiSpacing.field))
                    Box(modifier = Modifier.weight(1f, fill = false)) {
                        body()
                    }
                    if (buttons != null) {
                        Spacer(modifier = Modifier.height(MaiSpacing.section))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            buttons()
                        }
                    }
                }
            }
        }
    }
}

/**
 * 底部面板手柄的散热栅格（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * 导航底部面板与页面内 [MaiBottomSheet] 共用同一份栅格绘制；栅格是装饰，内容描述说明这是拖拽条。
 *
 * @param modifier 修饰符。
 */
@Composable
public fun MaiSheetHeatGrille(modifier: Modifier = Modifier) {
    val slatColor = MaiColor.border
    val slatWidth = MaiComponentMetrics.sheetHandleSlatWidth
    val slatCount = 7
    val description: String = stringResource(R.string.mai_bottom_sheet_handle)
    Row(
        modifier =
            modifier
                .size(
                    width = MaiComponentMetrics.sheetHandleWidth,
                    height = MaiComponentMetrics.sheetHandleHeight,
                ).semantics { contentDescription = description },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(slatCount) {
            Box(
                modifier =
                    Modifier
                        .size(width = slatWidth, height = MaiComponentMetrics.sheetHandleHeight)
                        .background(color = slatColor),
            )
        }
    }
}

/**
 * 底部面板：半展开与全展开两种状态。
 *
 * 容器是面板材质，手柄是散热栅格；展开状态由调用方保存，切换时内容仍在组合中，因此选择与输入
 * 不会丢失。导航底部面板的外观由 `core:navigation` 的 `BottomSheetAppearance` 提供，两者不嵌套。
 *
 * @param expanded 是否全展开。
 * @param onExpandedChange 展开状态变化回调。
 * @param modifier 修饰符。
 * @param content 面板内容。
 */
@Composable
public fun MaiBottomSheet(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val stateText: String =
        stringResource(
            if (expanded) R.string.mai_bottom_sheet_expanded else R.string.mai_bottom_sheet_collapsed,
        )
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        dock = MaiSurfaceDock.Bottom,
        shape = bottomSheetShape(),
        modifier = modifier.fillMaxWidth().fillMaxHeight(if (expanded) 1f else 0.5f),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag(MaiTestTags.BOTTOM_SHEET_HANDLE)
                        .minimumInteractiveComponentSize()
                        .clickable { onExpandedChange(!expanded) }
                        .semantics {
                            role = Role.Button
                            stateDescription = stateText
                        }.padding(vertical = MaiSpacing.inline),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiSheetHeatGrille()
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
                content = content,
            )
        }
    }
}

/** 底部面板顶部圆角；令牌角值为零时保持直角，底部始终贴紧窗口边缘不留圆角缝隙。 */
@Composable
private fun bottomSheetShape(): Shape {
    val corner: Dp = LocalMaiThemeTokens.current.depth.cornerExtraLarge
    return if (corner == 0.dp) {
        RectangleShape
    } else {
        RoundedCornerShape(topStart = corner, topEnd = corner, bottomEnd = 0.dp, bottomStart = 0.dp)
    }
}

@MaiPreviews
@Composable
private fun MaiDialogPreview() {
    MaiPreviewSurface {
        MaiDialog(
            title = "删除记录",
            text = "删除后无法恢复，确定继续吗？",
            confirmLabel = "删除",
            onConfirm = {},
            onDismiss = {},
        )
    }
}

/** 只读等级：只列出变更摘要。 */
@MaiPreviews
@Composable
private fun MaiConfirmPanelReadOnlyPreview() {
    MaiPreviewSurface {
        MaiConfirmPanel(
            riskLevel = MaiRiskLevel.ReadOnly,
            title = "查看原始响应",
            summary = "只读操作，不改变实例状态。",
            confirmLabel = "查看",
            onConfirm = {},
            onDismiss = {},
        )
    }
}

/** 可撤销写入等级：只列出变更摘要。 */
@MaiPreviews
@Composable
private fun MaiConfirmPanelReversiblePreview() {
    MaiPreviewSurface {
        MaiConfirmPanel(
            riskLevel = MaiRiskLevel.Reversible,
            title = "关闭自动采集",
            summary = "关闭后停止向磁盘追加新的本机记录。",
            confirmLabel = "关闭",
            onConfirm = {},
            onDismiss = {},
        )
    }
}

/** 不可撤销写入等级：确认后无法撤销。 */
@MaiPreviews
@Composable
private fun MaiConfirmPanelIrreversiblePreview() {
    MaiPreviewSurface {
        MaiConfirmPanel(
            riskLevel = MaiRiskLevel.Irreversible,
            title = "删除单条记录",
            summary = "删除后无法撤销。",
            confirmLabel = "删除",
            onConfirm = {},
            onDismiss = {},
        )
    }
}

/** 破坏性等级：要求输入确认文字。 */
@MaiPreviews
@Composable
private fun MaiConfirmPanelDestructivePreview() {
    MaiPreviewSurface {
        MaiConfirmPanel(
            riskLevel = MaiRiskLevel.Destructive,
            title = "清空本机数据",
            summary = "将删除全部实例档案与本地设置。服务端数据不受影响。",
            confirmLabel = "清空",
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@MaiPreviews
@Composable
private fun MaiBottomSheetCollapsedPreview() {
    MaiPreviewSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            MaiBottomSheet(expanded = false, onExpandedChange = {}) {
                MaiText(text = "半展开状态的面板内容", role = MaiTextRole.Body)
                Spacer(modifier = Modifier.height(MaiSpacing.field))
                MaiText(text = "切换展开状态时这里的输入与选择保持不变。", tone = MaiTextTone.Secondary)
            }
        }
    }
}

@MaiPreviews
@Composable
private fun MaiBottomSheetExpandedPreview() {
    MaiPreviewSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            MaiBottomSheet(expanded = true, onExpandedChange = {}) {
                MaiText(text = "全展开状态的面板内容", role = MaiTextRole.Body)
                Spacer(modifier = Modifier.height(MaiSpacing.field))
                MaiText(text = "切换展开状态时这里的输入与选择保持不变。", tone = MaiTextTone.Secondary)
            }
        }
    }
}
