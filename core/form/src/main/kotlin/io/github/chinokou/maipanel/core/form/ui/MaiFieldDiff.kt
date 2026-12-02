package io.github.chinokou.maipanel.core.form.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.R
import io.github.chinokou.maipanel.core.form.model.FieldDiff
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.textValue
import kotlinx.serialization.json.JsonPrimitive

/**
 * 差异面板的内容（docs/ARCHITECTURE.md §11.6 第 7 条、§11.2 第 1 条）。
 *
 * 每个修改过的字段一行，显示基线、当前值与服务端重新读取后的新基线；密码字段只显示“已修改”。
 *
 * @param entries 差异项。
 * @param modifier 修饰符。
 */
@Composable
public fun MaiFieldDiff(
    entries: List<FieldDiff>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        entries.forEachIndexed { index, entry ->
            val title: String = entry.labelRes?.let { res -> stringResource(res) } ?: entry.label
            if (entry.secret) {
                MaiListRow(title = title, subtitle = stringResource(R.string.form_password_modified))
            } else if (entry.changedOnly) {
                MaiListRow(
                    title = title,
                    subtitle =
                        listOf(
                            stringResource(R.string.form_diff_saved_value),
                            stringResource(R.string.form_diff_new_value),
                        ).joinToString(separator = " · "),
                )
            } else {
                MaiListRow(
                    title = title,
                    subtitle = diffText(entry),
                )
            }
            if (index < entries.lastIndex) {
                MaiDivider(horizontalInset = MaiSpacing.page)
            }
        }
    }
}

/**
 * 差异确认对话框：统一展示基线变化说明、可滚动的 [MaiFieldDiff] 字段列表与取消/确认操作按钮。
 *
 * @param entries 差异项列表。
 * @param onConfirm 确认提交回调。
 * @param onDismiss 取消或关闭回调。
 * @param modifier 修饰符。
 * @param title 对话框标题。
 * @param description 可选上方说明文案（例如基线冲突提示）。
 * @param confirmLabel 确认按钮文字。
 * @param dismissLabel 取消按钮文字。
 */
@Composable
public fun MaiFieldDiffDialog(
    entries: List<FieldDiff>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.form_diff_dialog_title),
    description: String? = null,
    confirmLabel: String = stringResource(R.string.form_diff_dialog_confirm),
    dismissLabel: String = stringResource(R.string.form_diff_dialog_cancel),
) {
    MaiDialogContent(
        title = title,
        onDismiss = onDismiss,
        modifier = modifier,
        body = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                if (!description.isNullOrBlank()) {
                    MaiText(
                        text = description,
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Secondary,
                    )
                }
                MaiFieldDiff(entries = entries)
            }
        },
        buttons = {
            MaiButton(
                text = dismissLabel,
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
            MaiButton(
                text = confirmLabel,
                onClick = onConfirm,
            )
        },
    )
}

@Composable
private fun diffText(entry: FieldDiff): String {
    val baseline: String =
        stringResource(R.string.form_diff_baseline, entry.baseline.textValue().ifEmpty { EMPTY_VALUE })
    val current: String =
        stringResource(R.string.form_diff_current, entry.current.textValue().ifEmpty { EMPTY_VALUE })
    val server: String? =
        entry.server?.let { value ->
            stringResource(R.string.form_diff_server, value.textValue().ifEmpty { EMPTY_VALUE })
        }
    return listOfNotNull(baseline, current, server).joinToString(separator = " · ")
}

private const val EMPTY_VALUE: String = "—"

@MaiPreviews
@Composable
private fun MaiFieldDiffPreview() {
    MaiPreviewSurface {
        MaiFieldDiff(
            entries =
                listOf(
                    FieldDiff(
                        path = FieldPath(listOf("bot", "nickname")),
                        label = "机器人昵称",
                        baseline = JsonPrimitive("麦麦"),
                        current = JsonPrimitive("麦子"),
                        server = JsonPrimitive("麦麦"),
                    ),
                    FieldDiff(
                        path = FieldPath(listOf("bot", "api_key")),
                        label = "访问密钥",
                        baseline = null,
                        current = null,
                        secret = true,
                    ),
                ),
        )
    }
}
