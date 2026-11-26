package io.github.chinokou.maipanel.core.ui.template

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiBottomSheet
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.R
import io.github.chinokou.maipanel.core.ui.state.SubmitState

/**
 * 编辑器模板：编辑区、差异或要点区与固定在底部的保存与放弃（docs/ARCHITECTURE.md §11.2）。
 *
 * expanded 宽度下编辑区与 [diff] 并排；其余宽度把 [diff] 放进底部面板，由编辑区下方的按钮打开。
 * [saveRequiresChanges] 为 true 且 [dirty] 为 false 时保存不可用；提交中保存按钮显示进度并禁用。
 *
 * @param title 页面标题。
 * @param saveState 写入操作的状态。
 * @param dirty 是否有未保存的修改。
 * @param saveLabel 保存按钮的文字。
 * @param onSave 保存回调。
 * @param onDiscard 放弃与返回回调；为空时不显示放弃按钮与返回按钮。
 * @param modifier 修饰符。
 * @param saveRequiresChanges 没有修改时是否禁用保存。
 * @param diff 差异或要点槽；为空时不显示。
 * @param editor 编辑区。
 */
@Composable
public fun MaiEditorTemplate(
    title: String,
    saveState: SubmitState,
    dirty: Boolean,
    saveLabel: String,
    onSave: () -> Unit,
    onDiscard: (() -> Unit)?,
    modifier: Modifier = Modifier,
    saveRequiresChanges: Boolean = true,
    diff: (@Composable () -> Unit)? = null,
    editor: @Composable () -> Unit,
) {
    val windowClass: MaiWindowClass = currentMaiWindowClass()
    var diffOpen: Boolean by rememberSaveable { mutableStateOf(false) }
    MaiScaffold(
        modifier = modifier,
        topBar = { MaiTopBar(title = title, onBack = onDiscard) },
        bottomBar = {
            EditorActions(
                saveState = saveState,
                saveEnabled = !saveRequiresChanges || dirty,
                saveLabel = saveLabel,
                onSave = onSave,
                onDiscard = onDiscard,
            )
        },
    ) { padding ->
        if (diff != null && windowClass.width == MaiWidthClass.Expanded) {
            Row(modifier = Modifier.fillMaxSize().padding(padding)) {
                EditorPane(modifier = Modifier.weight(1f)) { editor() }
                Box(modifier = Modifier.weight(1f).fillMaxSize().padding(MaiSpacing.page)) { diff() }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    EditorPane(modifier = Modifier.weight(1f)) {
                        editor()
                        if (diff != null) {
                            Spacer(modifier = Modifier.height(MaiSpacing.section))
                            MaiButton(
                                text = stringResource(R.string.mai_editor_diff_open),
                                onClick = { diffOpen = true },
                                style = MaiButtonStyle.Text,
                            )
                        }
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
                .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.page),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        content()
    }
}

@Composable
private fun EditorActions(
    saveState: SubmitState,
    saveEnabled: Boolean,
    saveLabel: String,
    onSave: () -> Unit,
    onDiscard: (() -> Unit)?,
) {
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        dock = MaiSurfaceDock.Bottom,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onDiscard != null) {
                MaiButton(
                    text = stringResource(R.string.mai_editor_discard),
                    onClick = onDiscard,
                    style = MaiButtonStyle.Secondary,
                )
                Spacer(modifier = Modifier.width(MaiSpacing.inline))
            }
            MaiButton(
                text = saveLabel,
                onClick = onSave,
                enabled = saveEnabled,
                loading = saveState is SubmitState.Submitting,
            )
        }
    }
}

@MaiPreviews
@Composable
private fun MaiEditorTemplatePreview() {
    MaiPreviewSurface {
        MaiEditorTemplate(
            title = "编辑记录",
            saveState = SubmitState.Idle,
            dirty = true,
            saveLabel = "保存",
            onSave = {},
            onDiscard = {},
            diff = {
                MaiListRow(title = "名称", subtitle = "修改前：旧名称")
                MaiListRow(title = "地址", subtitle = "修改前：http://192.168.1.2:8001")
            },
            editor = {
                MaiTextField(value = "新名称", onValueChange = {}, label = "名称")
                MaiTextField(value = "http://192.168.1.2:8001", onValueChange = {}, label = "地址")
            },
        )
    }
}

@MaiPreviews
@Composable
private fun MaiEditorTemplateSavingPreview() {
    MaiPreviewSurface {
        MaiEditorTemplate(
            title = "编辑记录",
            saveState = SubmitState.Submitting,
            dirty = true,
            saveLabel = "保存",
            onSave = {},
            onDiscard = {},
            editor = { MaiText(text = "保存中的编辑页") },
        )
    }
}
