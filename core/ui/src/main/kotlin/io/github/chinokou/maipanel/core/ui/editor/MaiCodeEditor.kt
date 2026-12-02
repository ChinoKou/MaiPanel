package io.github.chinokou.maipanel.core.ui.editor

import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.ExpandPolicy
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.hrm.codehigh.ast.TokenType
import com.hrm.codehigh.lexer.LanguageRegistry
import com.hrm.codehigh.lexer.Lexer
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import io.github.chinokou.maipanel.core.ui.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 带语法高亮的代码编辑器（docs/ARCHITECTURE.md §11.6 第 6 条）。
 *
 * 高亮只影响显示：[TextFieldState] 中的原文、光标与选择范围都不变。分词在计算调度器上执行，结果按
 * 当前文本缓存；超出编辑上限的文本进入只读分块模式并说明原因。语法错误的位置以 [errorOffset]
 * 标出（0 基字符下标，-1 表示位置未知）。
 *
 * @param state 输入状态。
 * @param language 语言。
 * @param readOnly 是否只读。
 * @param errorOffset 需要标出的字符位置；为空或越界时不标出。
 * @param modifier 修饰符。
 */
@Composable
public fun MaiCodeEditor(
    state: TextFieldState,
    language: CodeLanguage,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    errorOffset: Int? = null,
) {
    // 全局注册表的初始化固定在首次组合的主线程上完成（docs/ARCHITECTURE.md §11.6 第 6 条）。
    val lexer: Lexer = remember(language) { CodeLanguages.lexerOf(language) }
    val text: String = state.text.toString()
    if (text.length > MAX_EDITABLE_CHARS) {
        LargeTextPreview(text = text, modifier = modifier)
        return
    }
    val highlights: List<HighlightRange> =
        produceState(initialValue = emptyList(), text, lexer) {
            value = withContext(Dispatchers.Default) { tokenize(text = text, lexer = lexer) }
        }.value
    val styles: Map<TokenType, SpanStyle> = codeStyles()
    val danger: androidx.compose.ui.graphics.Color = MaiColor.danger
    val errorStyle: SpanStyle =
        remember(danger) {
            SpanStyle(color = danger, textDecoration = TextDecoration.Underline)
        }
    BasicTextField(
        state = state,
        modifier = modifier.fillMaxWidth(),
        readOnly = readOnly,
        textStyle = MaiTypography.code.copy(color = MaiColor.content),
        cursorBrush = SolidColor(MaiColor.content),
        outputTransformation =
            OutputTransformation {
                highlights.forEach { highlight ->
                    highlight.range.toTextRange(maxLength = length)?.let { range ->
                        addStyle(
                            spanStyle = styles.getValue(highlight.type),
                            range = range,
                            expandPolicy = ExpandPolicy.InsideOnly,
                        )
                    }
                }
                errorOffset?.let { offset -> addErrorStyle(offset = offset, style = errorStyle) }
            },
    )
}

/**
 * 只读分块显示超出编辑上限的文本。
 *
 * 编辑器组件本身不在组合中：`BasicTextField` 处理超大文本会拖慢输入，这里按固定块长交给
 * [LazyColumn]，并在顶部说明原因。
 */
@Composable
private fun LargeTextPreview(
    text: String,
    modifier: Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        MaiText(
            text = stringResource(R.string.mai_code_editor_large_readonly),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().height(MaiSpacing.page * LARGE_PREVIEW_HEIGHT_UNITS),
        ) {
            items(count = (text.length + LARGE_PREVIEW_CHARS - 1) / LARGE_PREVIEW_CHARS) { index ->
                val start: Int = index * LARGE_PREVIEW_CHARS
                val end: Int = minOf(start + LARGE_PREVIEW_CHARS, text.length)
                MaiText(text = text.substring(start, end), role = MaiTextRole.Code)
            }
        }
    }
}

/** 高亮区间：原文的闭区间范围与语法分类。 */
internal data class HighlightRange(
    val range: IntRange,
    val type: TokenType,
)

/** 闭区间的 token 范围转成开区间的 `TextRange`；当前文本已经短于该范围时返回 null。 */
internal fun IntRange.toTextRange(maxLength: Int): TextRange? {
    if (first >= maxLength || last < first) {
        return null
    }
    return TextRange(start = first, end = minOf(last + 1, maxLength))
}

/** 把文本分词成高亮区间；必须在计算调度器上调用（[MaiCodeEditor] 负责调度）。 */
internal fun tokenize(
    text: String,
    lexer: Lexer,
): List<HighlightRange> =
    lexer.tokenize(text).map { token ->
        HighlightRange(range = token.range, type = token.type)
    }

/** 语言注册表的缓存：同一语言只初始化一次，之后复用分词器（`LanguageRegistry` 是全局可变对象）。 */
internal object CodeLanguages {
    private val lock: Any = Any()

    private val lexers: MutableMap<CodeLanguage, Lexer> = mutableMapOf()

    private val initializations: MutableMap<CodeLanguage, Int> = mutableMapOf()

    private val initializedOnMain: AtomicBoolean = AtomicBoolean(false)

    /** 取得分词器；第一次取某种语言时在调用线程上完成注册表的默认语言注册。 */
    fun lexerOf(language: CodeLanguage): Lexer =
        synchronized(lock) {
            lexers.getOrPut(language) {
                initializations[language] = (initializations[language] ?: 0) + 1
                initializedOnMain.set(Looper.myLooper() == Looper.getMainLooper())
                LanguageRegistry.getOrPlain(language.tag)
            }
        }

    /** 某种语言的初始化次数；测试用来确认同一语言只初始化一次。 */
    fun initializationCount(language: CodeLanguage): Int = synchronized(lock) { initializations[language] ?: 0 }

    /** 初始化是否发生在主线程。 */
    fun initializedOnMainThread(): Boolean = initializedOnMain.get()
}

/** 编辑上限（字符数）；超过后进入只读分块模式。 */
private const val MAX_EDITABLE_CHARS: Int = 512 * 1024

/** 只读模式的块长（字符数）。 */
private const val LARGE_PREVIEW_CHARS: Int = 64 * 1024

/** 只读模式预览区高度以页面外边距为单位。 */
private const val LARGE_PREVIEW_HEIGHT_UNITS: Int = 20

/** 语法分组的颜色映射；颜色全部来自设计令牌。 */
@Composable
internal fun codeStyles(): Map<TokenType, SpanStyle> {
    val content = MaiColor.content
    val secondary = MaiColor.contentSecondary
    val info = MaiColor.info
    val success = MaiColor.success
    val warning = MaiColor.warning
    return remember(content, secondary, info, success, warning) {
        TokenType.entries.associateWith { type ->
            when (type) {
                TokenType.KEYWORD, TokenType.ANNOTATION, TokenType.DECORATOR -> {
                    SpanStyle(color = info, fontWeight = FontWeight.Medium)
                }

                TokenType.STRING -> {
                    SpanStyle(color = success)
                }

                TokenType.NUMBER -> {
                    SpanStyle(color = warning)
                }

                TokenType.COMMENT -> {
                    SpanStyle(color = secondary)
                }

                TokenType.BUILTIN -> {
                    SpanStyle(color = info)
                }

                TokenType.OPERATOR, TokenType.PUNCTUATION -> {
                    SpanStyle(color = secondary)
                }

                TokenType.TYPE, TokenType.FUNCTION, TokenType.CONSTANT, TokenType.VARIABLE -> {
                    SpanStyle(color = content, fontWeight = FontWeight.Medium)
                }

                TokenType.IDENTIFIER, TokenType.PLAIN -> {
                    SpanStyle(color = content)
                }
            }
        }
    }
}

/** 错误位置的样式：下划线。 */
private fun TextFieldBuffer.addErrorStyle(
    offset: Int,
    style: SpanStyle,
) {
    if (offset < 0 || offset >= length) {
        return
    }
    addStyle(
        spanStyle = style,
        range = TextRange(start = offset, end = offset + 1),
        expandPolicy = ExpandPolicy.InsideOnly,
    )
}

@MaiPreviews
@Composable
private fun MaiCodeEditorJsonPreview() {
    val state: TextFieldState =
        remember {
            TextFieldState(
                """
                {
                  "service": "MaiBot WebUI",
                  "uptime": 42,
                  "running": true
                }
                """.trimIndent(),
            )
        }
    MaiPreviewSurface {
        MaiCodeEditor(state = state, language = CodeLanguage.Json)
    }
}

@MaiPreviews
@Composable
private fun MaiCodeEditorPlainTextPreview() {
    val state: TextFieldState = remember { TextFieldState("纯文本响应：没有可分类的语法。") }
    MaiPreviewSurface {
        MaiCodeEditor(state = state, language = CodeLanguage.PlainText, readOnly = true)
    }
}

@MaiPreviews
@Composable
private fun MaiCodeEditorLargeTextPreview() {
    val state: TextFieldState = remember { TextFieldState("x".repeat(MAX_EDITABLE_CHARS + 1)) }
    MaiPreviewSurface {
        MaiCodeEditor(state = state, language = CodeLanguage.PlainText, readOnly = true)
    }
}
