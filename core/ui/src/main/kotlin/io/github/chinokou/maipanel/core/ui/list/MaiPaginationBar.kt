package io.github.chinokou.maipanel.core.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import io.github.chinokou.maipanel.core.ui.R

/**
 * 贴底分页栏：可选左侧每页条数切换、中间总数摘要、右侧上下页与点击直跳页码输入。
 *
 * @param page 当前页码（从 1 开始）。
 * @param totalPages 总页数（至少为 1）。
 * @param onGoToPage 跳转到目标页码回调。
 * @param modifier 修饰符。
 * @param totalItems 可选总条数；大于 0 时在中间显示总数。
 * @param totalSummaryText 可选自定义总数文本；为空时使用默认“共 N 条”。
 * @param pageSize 当前每页条数（配合 [pageSizeOptions] 使用）。
 * @param pageSizeOptions 可选每页条数选项；为空时隐藏左侧每页条数分段条。
 * @param onSelectPageSize 切换每页条数回调。
 * @param allowInlineJump 是否允许点击页码进入行内输入跳转。
 * @param bottomInset 额外底部安全留白（例如外壳悬浮底栏让位高度）。
 * @param applyNavigationBarsPadding 是否自动叠加系统底部导航栏安全留白。
 */
@Composable
public fun MaiPaginationBar(
    page: Int,
    totalPages: Int,
    onGoToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    totalItems: Int = 0,
    totalSummaryText: String? = null,
    pageSize: Int = 0,
    pageSizeOptions: List<Int> = emptyList(),
    onSelectPageSize: ((Int) -> Unit)? = null,
    allowInlineJump: Boolean = true,
    bottomInset: Dp = 0.dp,
    applyNavigationBarsPadding: Boolean = false,
) {
    val safeTotalPages: Int = totalPages.coerceAtLeast(1)
    val safePage: Int = page.coerceIn(1, safeTotalPages)
    val focusManager = LocalFocusManager.current
    var editingPage by remember { mutableStateOf(false) }
    var hadFocus by remember { mutableStateOf(false) }
    val pageFieldState: TextFieldState = rememberTextFieldState(initialText = safePage.toString())
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(editingPage, safePage) {
        if (editingPage) {
            hadFocus = false
            val text: String = safePage.toString()
            pageFieldState.edit {
                replace(0, length, text)
                selection = TextRange(0, text.length)
            }
            focusRequester.requestFocus()
        } else {
            pageFieldState.setTextAndPlaceCursorAtEnd(safePage.toString())
        }
    }

    fun commitPageEdit() {
        val target: Int? =
            clampTargetPage(
                raw = pageFieldState.text.toString(),
                currentPage = safePage,
                totalPages = safeTotalPages,
            )
        editingPage = false
        hadFocus = false
        focusManager.clearFocus()
        if (target != null) {
            onGoToPage(target)
        }
    }

    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        dock = MaiSurfaceDock.Bottom,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (applyNavigationBarsPadding) Modifier.navigationBarsPadding() else Modifier),
        ) {
            MaiDivider(engraved = false)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            start = MaiSpacing.inline,
                            end = MaiSpacing.inline,
                            top = BAR_VERTICAL_PADDING,
                            bottom = BAR_VERTICAL_PADDING + bottomInset,
                        ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                if (pageSizeOptions.isNotEmpty() && onSelectPageSize != null) {
                    Row(
                        modifier =
                            Modifier
                                .height(CONTROL_HEIGHT)
                                .clip(MaiShape.field)
                                .background(MaiColor.surfaceSunken)
                                .border(1.dp, MaiColor.border.copy(alpha = 0.65f), MaiShape.field),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        pageSizeOptions.forEachIndexed { idx, option ->
                            if (idx > 0) {
                                Box(modifier = Modifier.width(1.dp).height(16.dp).background(MaiColor.divider))
                            }
                            val active: Boolean = option == pageSize
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxHeight()
                                        .background(if (active) MaiColor.accent.copy(alpha = 0.16f) else Color.Transparent)
                                        .clickable(role = Role.RadioButton) { onSelectPageSize(option) }
                                        .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                MaiText(
                                    text = option.toString(),
                                    role = MaiTextRole.Number,
                                    tone = if (active) MaiTextTone.AccentText else MaiTextTone.Secondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                val resolvedSummary: String? =
                    totalSummaryText
                        ?: if (totalItems > 0) stringResource(R.string.mai_pagination_total, totalItems) else null
                if (!resolvedSummary.isNullOrBlank()) {
                    MaiText(
                        text = resolvedSummary,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Row(
                    modifier =
                        Modifier
                            .height(CONTROL_HEIGHT)
                            .clip(MaiShape.field)
                            .background(MaiColor.surfaceSunken)
                            .border(
                                width = 1.dp,
                                color = if (editingPage) MaiColor.accent else MaiColor.border.copy(alpha = 0.7f),
                                shape = MaiShape.field,
                            ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val canPrev: Boolean = safePage > 1
                    val canNext: Boolean = safePage < safeTotalPages
                    Box(
                        modifier =
                            Modifier
                                .fillMaxHeight()
                                .width(NAV_BUTTON_WIDTH)
                                .clickable(enabled = canPrev, role = Role.Button) {
                                    editingPage = false
                                    onGoToPage(safePage - 1)
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        MaiIcon(
                            ref = MaiIcons.Navigation.back,
                            contentDescription = stringResource(R.string.mai_pagination_prev),
                            tint = if (canPrev) MaiColor.content else MaiColor.contentDisabled,
                            modifier = Modifier.size(NAV_ICON_SIZE),
                        )
                    }
                    Box(modifier = Modifier.width(1.dp).height(16.dp).background(MaiColor.divider))

                    if (allowInlineJump && editingPage) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .background(MaiColor.screen)
                                    .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            BasicTextField(
                                state = pageFieldState,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                inputTransformation =
                                    InputTransformation {
                                        val digits: String = asCharSequence().filter(Char::isDigit).take(5).toString()
                                        if (digits != asCharSequence().toString()) {
                                            replace(0, length, digits)
                                        }
                                    },
                                textStyle = MaiTypography.number.copy(color = MaiColor.screenText, textAlign = TextAlign.Center),
                                cursorBrush = SolidColor(MaiColor.accent),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                                onKeyboardAction = { commitPageEdit() },
                                modifier =
                                    Modifier
                                        .widthIn(min = 28.dp, max = 52.dp)
                                        .focusRequester(focusRequester)
                                        .onFocusChanged { fs ->
                                            if (fs.isFocused) {
                                                hadFocus = true
                                            } else if (hadFocus && editingPage) {
                                                commitPageEdit()
                                            }
                                        },
                            )
                            MaiText(
                                text = "/ $safeTotalPages",
                                role = MaiTextRole.Number,
                                tone = MaiTextTone.ScreenSecondary,
                                maxLines = 1,
                            )
                        }
                    } else {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .then(
                                        if (allowInlineJump && safeTotalPages > 1) {
                                            Modifier.clickable(role = Role.Button) { editingPage = true }
                                        } else {
                                            Modifier
                                        },
                                    ).padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            MaiText(
                                text = "$safePage / $safeTotalPages",
                                role = MaiTextRole.Number,
                                tone = MaiTextTone.Content,
                                maxLines = 1,
                            )
                        }
                    }

                    Box(modifier = Modifier.width(1.dp).height(16.dp).background(MaiColor.divider))
                    Box(
                        modifier =
                            Modifier
                                .fillMaxHeight()
                                .width(NAV_BUTTON_WIDTH)
                                .clickable(enabled = canNext, role = Role.Button) {
                                    editingPage = false
                                    onGoToPage(safePage + 1)
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        MaiIcon(
                            ref = MaiIcons.Navigation.forward,
                            contentDescription = stringResource(R.string.mai_pagination_next),
                            tint = if (canNext) MaiColor.content else MaiColor.contentDisabled,
                            modifier = Modifier.size(NAV_ICON_SIZE),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 解析并钳制用户输入的目标页码；输入无效或与当前页相同时返回 `null`。
 */
internal fun clampTargetPage(
    raw: String,
    currentPage: Int,
    totalPages: Int,
): Int? {
    val parsed: Int = raw.trim().toIntOrNull() ?: return null
    val clamped: Int = parsed.coerceIn(1, totalPages.coerceAtLeast(1))
    return clamped.takeIf { it != currentPage }
}

private val CONTROL_HEIGHT: Dp = 34.dp
private val BAR_VERTICAL_PADDING: Dp = 7.dp
private val NAV_BUTTON_WIDTH: Dp = 30.dp
private val NAV_ICON_SIZE: Dp = 14.dp
