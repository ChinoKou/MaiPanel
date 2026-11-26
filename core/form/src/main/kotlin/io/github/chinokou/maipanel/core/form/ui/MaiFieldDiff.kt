package io.github.chinokou.maipanel.core.form.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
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
