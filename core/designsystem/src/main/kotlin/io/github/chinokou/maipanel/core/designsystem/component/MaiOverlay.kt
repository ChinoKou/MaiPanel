package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.safe.requiresConfirmationText
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiElevation
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 对话框：标题、正文、确认与取消。
 *
 * 确认按钮的文字由调用方给出。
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
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { MaiText(text = title, role = MaiTextRole.Subtitle) },
        text = { MaiText(text = text, role = MaiTextRole.Body, tone = MaiTextTone.Secondary) },
        confirmButton = {
            TextButton(onClick = onConfirm) { MaiText(text = confirmLabel, role = MaiTextRole.Body) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { MaiText(text = dismissLabel, role = MaiTextRole.Body) }
        },
        shape = MaiShape.dialog,
        containerColor = MaiColor.surface,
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
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { MaiText(text = title, role = MaiTextRole.Subtitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                MaiText(text = summary, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
                if (requiresText) {
                    MaiText(
                        text = stringResource(R.string.mai_confirm_type_hint, confirmLabel),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Danger,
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
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = confirmed,
                modifier = Modifier.testTag(MaiTestTags.CONFIRM_ACTION),
            ) {
                MaiText(text = confirmLabel, role = MaiTextRole.Body)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { MaiText(text = dismissLabel, role = MaiTextRole.Body) }
        },
        shape = MaiShape.dialog,
        containerColor = MaiColor.surface,
    )
}

/**
 * 底部面板：半展开与全展开两种状态。
 *
 * 展开状态由调用方保存，切换时内容仍在组合中，因此选择与输入不会丢失。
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
    val handleDescription: String = stringResource(R.string.mai_bottom_sheet_handle)
    Surface(
        modifier = modifier.fillMaxWidth().fillMaxHeight(if (expanded) 1f else 0.5f),
        shape = MaiShape.sheet,
        color = MaiColor.surface,
        tonalElevation = MaiElevation.sheet,
        contentColor = MaiColor.content,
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
                            contentDescription = handleDescription
                            role = Role.Button
                            stateDescription = stateText
                        }.padding(vertical = MaiSpacing.inline),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(width = 32.dp, height = 4.dp)
                            .background(color = MaiColor.border, shape = MaiShape.pill),
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
                content = content,
            )
        }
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
            title = "切换自动保存",
            summary = "关闭后不会自动保存草稿。",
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
            summary = "将删除全部实例档案、设置与草稿。服务端数据不受影响。",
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
