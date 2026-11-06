package io.github.chinokou.maipanel.core.ui.template

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.R
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass.Compact
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass.Expanded
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass.Medium

/** compact 宽度下显示的窗格（docs/ARCHITECTURE.md §11.2）。 */
public enum class MaiWorkspacePane {
    /** 列表窗格。 */
    List,

    /** 编辑器窗格。 */
    Editor,

    /** 详情或预览窗格。 */
    Detail,
}

/**
 * 工作区模板：列表、编辑器与详情（或预览）的多窗格组合（docs/ARCHITECTURE.md §11.2）。
 *
 * expanded 宽度三栏并排，medium 宽度为列表与纵向叠放的编辑器、详情两栏，compact 宽度一次显示
 * 一个窗格，用顶部的窗格切换按钮逐级进入；初始窗格由 [initialPane] 给出。
 *
 * @param title 页面标题。
 * @param modifier 修饰符。
 * @param onBack 返回回调；为空时不显示返回按钮，用于没有上一页的状态说明页。
 * @param initialPane compact 宽度初始显示的窗格，默认是列表。
 * @param list 列表窗格。
 * @param editor 编辑器窗格。
 * @param detail 详情或预览窗格。
 */
@Composable
public fun MaiWorkspaceTemplate(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    initialPane: MaiWorkspacePane = MaiWorkspacePane.List,
    list: @Composable () -> Unit,
    editor: @Composable () -> Unit,
    detail: @Composable () -> Unit,
) {
    val windowClass: MaiWindowClass = currentMaiWindowClass()
    MaiScaffold(
        modifier = modifier,
        topBar = { MaiTopBar(title = title, onBack = onBack) },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (windowClass.width) {
                Expanded -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.width(PANE_WIDTH).fillMaxHeight()) { list() }
                        VerticalPaneDivider()
                        Box(modifier = Modifier.weight(EDITOR_WEIGHT).fillMaxHeight()) { editor() }
                        VerticalPaneDivider()
                        Box(modifier = Modifier.weight(EDITOR_WEIGHT).fillMaxHeight()) { detail() }
                    }
                }

                Medium -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.width(PANE_WIDTH).fillMaxHeight()) { list() }
                        VerticalPaneDivider()
                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { editor() }
                            HorizontalPaneDivider()
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { detail() }
                        }
                    }
                }

                Compact -> {
                    var selected: Int by rememberSaveable { mutableIntStateOf(initialPane.paneIndex) }
                    Column(modifier = Modifier.fillMaxSize()) {
                        PaneSelector(
                            selected = selected,
                            onSelect = { pane -> selected = pane },
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (selected) {
                                PANE_LIST -> list()
                                PANE_EDITOR -> editor()
                                else -> detail()
                            }
                        }
                    }
                }
            }
        }
    }
}

/** compact 宽度的窗格切换按钮。 */
@Composable
private fun PaneSelector(
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(MaiSpacing.page)) {
        listOf(
            PANE_LIST to stringResource(R.string.mai_workspace_pane_list),
            PANE_EDITOR to stringResource(R.string.mai_workspace_pane_editor),
            PANE_DETAIL to stringResource(R.string.mai_workspace_pane_detail),
        ).forEach { (pane, label) ->
            MaiButton(
                text = label,
                onClick = { onSelect(pane) },
                style = if (selected == pane) MaiButtonStyle.Primary else MaiButtonStyle.Secondary,
                modifier =
                    Modifier.semantics {
                        this.selected = selected == pane
                        role = Role.Tab
                    },
            )
        }
    }
}

@Composable
private fun VerticalPaneDivider() {
    Box(modifier = Modifier.fillMaxHeight().width(PANE_DIVIDER).background(MaiColor.divider))
}

@Composable
private fun HorizontalPaneDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(PANE_DIVIDER).background(MaiColor.divider))
}

/** 列表窗格宽度。 */
private val PANE_WIDTH: Dp
    @Composable get() = MaiSpacing.page * 20

/** 窗格分隔线宽度。 */
private val PANE_DIVIDER = 1.dp

/** 编辑器与详情在 expanded 宽度下的宽度权重。 */
private const val EDITOR_WEIGHT: Float = 1.2f

private const val PANE_LIST: Int = 0
private const val PANE_EDITOR: Int = 1
private const val PANE_DETAIL: Int = 2

/** 窗格取值与 compact 宽度的切换按钮下标对应。 */
private val MaiWorkspacePane.paneIndex: Int
    get() =
        when (this) {
            MaiWorkspacePane.List -> PANE_LIST
            MaiWorkspacePane.Editor -> PANE_EDITOR
            MaiWorkspacePane.Detail -> PANE_DETAIL
        }

@MaiPreviews
@Composable
private fun MaiWorkspaceTemplatePreview() {
    MaiPreviewSurface {
        MaiWorkspaceTemplate(
            title = "工作区",
            list = { MaiText(text = "列表") },
            editor = { MaiText(text = "编辑器") },
            detail = { MaiText(text = "详情") },
        )
    }
}
