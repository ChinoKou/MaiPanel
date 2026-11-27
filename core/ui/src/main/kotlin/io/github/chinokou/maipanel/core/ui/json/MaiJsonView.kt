package io.github.chinokou.maipanel.core.ui.json

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hrm.codehigh.ast.TokenType
import com.hrm.codehigh.lexer.Lexer
import io.github.chinokou.maipanel.core.common.json.StructuredJsonDocument
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import io.github.chinokou.maipanel.core.ui.R
import io.github.chinokou.maipanel.core.ui.editor.CodeLanguage
import io.github.chinokou.maipanel.core.ui.editor.CodeLanguages
import io.github.chinokou.maipanel.core.ui.editor.codeStyles
import io.github.chinokou.maipanel.core.ui.editor.toTextRange
import io.github.chinokou.maipanel.core.ui.editor.tokenize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_HIGHLIGHT_CHARS: Int = 32_768
private const val RAW_COLLAPSE_LINE_LIMIT: Int = 24
private const val RAW_PREVIEW_LINES: Int = 18

/**
 * 通用语法高亮 JSON 源码展示组件。
 *
 * 采用单层集成容器承载可选标题栏与高亮 JSON 源码，文本区支持长按选择，超长内容默认按行数折叠并支持一键展开。
 *
 * @param document 经 `:core:contract` 美化整理的 JSON 文档。
 * @param modifier 修饰符。
 * @param title 可选顶部标题。
 * @param framed 是否绘制外层下沉容器边框；嵌入已有外框时可设为 `false`。
 * @param showToolbar 是否显示顶部标题栏。
 * @param headerLeading 顶部栏左侧自定义内容，传入后替换默认标题槽位。
 */
@Composable
public fun MaiJsonView(
    document: StructuredJsonDocument,
    modifier: Modifier = Modifier,
    title: String? = null,
    framed: Boolean = true,
    showToolbar: Boolean = true,
    headerLeading: (@Composable RowScope.() -> Unit)? = null,
) {
    MaiJsonView(
        jsonText = document.prettyText,
        modifier = modifier,
        title = title,
        framed = framed,
        showToolbar = showToolbar,
        headerLeading = headerLeading,
    )
}

/**
 * 直接接收格式化 JSON 文本的语法高亮源码展示组件。
 *
 * @param jsonText 已美化的 JSON 字符串。
 * @param modifier 修饰符。
 * @param title 可选顶部标题。
 * @param framed 是否绘制外层下沉容器边框。
 * @param showToolbar 是否显示顶部标题栏。
 * @param headerLeading 顶部栏左侧自定义内容，传入后替换默认标题槽位。
 */
@Composable
public fun MaiJsonView(
    jsonText: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    framed: Boolean = true,
    showToolbar: Boolean = true,
    headerLeading: (@Composable RowScope.() -> Unit)? = null,
) {
    val docHash: Int = jsonText.hashCode()
    val shouldShowHeader: Boolean =
        showToolbar && (headerLeading != null || !title.isNullOrBlank())

    val containerModifier: Modifier =
        if (framed) {
            modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken)
                .border(1.dp, MaiColor.border.copy(alpha = 0.45f), MaiShape.field)
        } else {
            modifier.fillMaxWidth()
        }

    Column(modifier = containerModifier) {
        if (shouldShowHeader) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(if (framed) MaiColor.surface.copy(alpha = 0.55f) else Color.Transparent)
                        .padding(
                            horizontal = if (framed) 10.dp else 0.dp,
                            vertical = if (framed) 5.dp else 3.dp,
                        ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (headerLeading != null) {
                    headerLeading()
                } else if (!title.isNullOrBlank()) {
                    MaiText(
                        text = title,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
            if (framed) {
                MaiDivider(engraved = false)
            }
        }

        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (framed) 10.dp else 0.dp,
                        vertical = if (framed) 8.dp else 2.dp,
                    ),
        ) {
            HighlightedRawJsonBlock(
                text = jsonText,
                docScopeKey = docHash,
            )
        }
    }
}

@Composable
private fun HighlightedRawJsonBlock(
    text: String,
    docScopeKey: Int,
) {
    val content = MaiColor.content
    val secondary = MaiColor.contentSecondary
    val info = MaiColor.info
    val styles: Map<TokenType, SpanStyle> = codeStyles()
    val lexer: Lexer = remember { CodeLanguages.lexerOf(CodeLanguage.Json) }

    val lineCount: Int = remember(text) { if (text.isBlank()) 1 else text.count { it == '\n' } + 1 }
    val collapsible: Boolean = lineCount > RAW_COLLAPSE_LINE_LIMIT
    var rawExpanded by rememberSaveable(docScopeKey, "raw-expand") { mutableStateOf(false) }

    val displayedText: String =
        remember(text, collapsible, rawExpanded) {
            if (!collapsible || rawExpanded) {
                text
            } else {
                text.lineSequence().take(RAW_PREVIEW_LINES).joinToString("\n") + "\n…"
            }
        }

    val highlighted: AnnotatedString by produceState(
        initialValue = AnnotatedString(displayedText),
        key1 = displayedText,
        key2 = styles,
    ) {
        value =
            if (displayedText.length > MAX_HIGHLIGHT_CHARS || displayedText.isBlank()) {
                AnnotatedString(displayedText)
            } else {
                withContext(Dispatchers.Default) {
                    val tokens = tokenize(text = displayedText, lexer = lexer)
                    buildAnnotatedString {
                        append(displayedText)
                        tokens.forEach { token ->
                            val tr = token.range.toTextRange(displayedText.length) ?: return@forEach
                            val style = styles[token.type] ?: SpanStyle(color = content)
                            addStyle(style = style, start = tr.start, end = tr.end)
                        }
                        if (tokens.isEmpty()) {
                            addStyle(SpanStyle(color = info), start = 0, end = displayedText.length.coerceAtMost(0))
                        }
                    }
                }
            }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SelectionContainer {
            BasicText(
                text = if (displayedText.isBlank()) AnnotatedString("{}") else highlighted,
                style = MaiTypography.code.copy(color = if (displayedText.isBlank()) secondary else content),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (collapsible) {
            MaiText(
                text =
                    if (rawExpanded) {
                        stringResource(R.string.mai_json_collapse_raw)
                    } else {
                        stringResource(R.string.mai_json_expand_raw_lines, lineCount)
                    },
                role = MaiTextRole.Caption,
                tone = MaiTextTone.AccentText,
                modifier =
                    Modifier
                        .clip(MaiShape.field)
                        .clickable(role = Role.Button) { rawExpanded = !rawExpanded }
                        .padding(vertical = 2.dp),
            )
        }
    }
}
