package io.github.chinokou.maipanel.core.ui.template

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBottomSheet
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.R
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState

/**
 * 不带标题栏与底部操作栏的编辑内容（docs/ARCHITECTURE.md §11.2）。
 *
 * 只负责编辑区、差异与提交反馈；标题栏、保存与刷新由页面提供。expanded 宽度下编辑区与 [diff]
 * 并排，其余宽度把 [diff] 放进底部面板，由编辑区下方的按钮打开。
 *
 * @param submitState 写入操作的状态。
 * @param onDismissFeedback 关闭提交反馈。
 * @param modifier 修饰符。
 * @param diff 差异或要点槽；为空时不显示。
 * @param editor 编辑区。
 */
@Composable
public fun MaiEditorContent(
    submitState: SubmitState,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
    diff: (@Composable () -> Unit)? = null,
    editor: @Composable () -> Unit,
) {
    val windowClass: MaiWindowClass = currentMaiWindowClass()
    var diffOpen: Boolean by rememberSaveable { mutableStateOf(false) }
    if (diff != null && windowClass.width == MaiWidthClass.Expanded) {
        Row(modifier = modifier.fillMaxSize()) {
            EditorPane(modifier = Modifier.weight(1f)) {
                MaiSubmitFeedback(
                    state = submitState,
                    onDismiss = onDismissFeedback,
                    contentPadding = PaddingValues(0.dp),
                )
                editor()
            }
            Box(modifier = Modifier.weight(1f).fillMaxSize().padding(MaiSpacing.page)) { diff() }
        }
    } else {
        Box(modifier = modifier.fillMaxSize()) {
            EditorPane(modifier = Modifier.fillMaxSize()) {
                MaiSubmitFeedback(
                    state = submitState,
                    onDismiss = onDismissFeedback,
                    contentPadding = PaddingValues(0.dp),
                )
                editor()
                if (diff != null) {
                    MaiButton(
                        text = stringResource(R.string.mai_editor_diff_open),
                        onClick = { diffOpen = true },
                        style = MaiButtonStyle.Text,
                    )
                }
            }
            if (diff != null && diffOpen) {
                MaiBottomSheet(
                    expanded = true,
                    onExpandedChange = { expanded -> diffOpen = expanded },
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) { diff() }
            }
        }
    }
}

@Composable
private fun EditorPane(
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = MaiSpacing.page,
                    end = MaiSpacing.page,
                    top = MaiSpacing.inline / 2,
                    bottom = MaiSpacing.page,
                ),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        content()
    }
}
