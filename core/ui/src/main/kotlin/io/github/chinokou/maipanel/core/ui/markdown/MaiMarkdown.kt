package io.github.chinokou.maipanel.core.ui.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mikepenz.markdown.compose.components.MarkdownComponentModel
import com.mikepenz.markdown.compose.components.MarkdownComponents
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownParagraph
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.ImageData
import com.mikepenz.markdown.model.ImageTransformer
import com.mikepenz.markdown.model.ImageWidth
import com.mikepenz.markdown.model.PlaceholderConfig
import com.mikepenz.markdown.model.markdownPadding
import com.mikepenz.markdown.utils.resolveImageAlt
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import io.github.chinokou.maipanel.core.ui.R
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.link.isHttpLink
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode

/**
 * Markdown 渲染（docs/ARCHITECTURE.md §11.6 第 10 条）。
 *
 * 外部图片不发起请求：段落中的行内图片不显示，也不留占位；独立成段的图片显示一行替代文字。
 * 链接在组合函数体内读取 [LocalLinkOpener]，只有 `http` 与 `https` 交给它；其他 scheme 与相对链接
 * 直接以 [LinkResult.Unsupported] 调用 [onLinkResult]。结果不是 [LinkResult.Opened] 时交给调用方显示提示。
 *
 * 库类型只在本文件内出现（R10）。解析是异步的，测试需要等待内容出现。
 *
 * @param content Markdown 文本。
 * @param onLinkResult 链接未打开时的结果回调。
 * @param modifier 修饰符。
 * @param framed 是否包裹在下沉文档容器内（与 `MaiJsonView` 同风格，适用于卡片内嵌的 Markdown 数据区）。
 * @param title 文档容器顶部标题；仅在 [framed] 为 `true` 时生效。
 * @param headerTrailing 文档容器顶栏右侧自定义操作槽位；仅在 [framed] 为 `true` 时生效。
 */
@Suppress("ModifierParameter") // 组件放在卡片内使用，默认铺满可用宽度；调用方传入的修饰符排在其后。
@Composable
public fun MaiMarkdown(
    content: String,
    onLinkResult: (LinkResult) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    framed: Boolean = false,
    title: String? = null,
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
) {
    // 在组合函数体内读取：库的默认链接监听器会吞掉点击回调抛出的异常，默认值抛出的错误到不了界面。
    val linkOpener: LinkOpener = LocalLinkOpener.current
    val currentOnLinkResult: State<(LinkResult) -> Unit> = rememberUpdatedState(onLinkResult)
    val uriHandler: UriHandler =
        remember(linkOpener) {
            object : UriHandler {
                override fun openUri(uri: String) {
                    val result: LinkResult =
                        if (isHttpLink(uri)) {
                            linkOpener.open(uri)
                        } else {
                            LinkResult.Unsupported
                        }
                    if (result != LinkResult.Opened) {
                        currentOnLinkResult.value(result)
                    }
                }
            }
        }
    val components: MarkdownComponents = remember { noExternalImageComponents() }
    val codeSurfaceColor = if (framed) MaiColor.surface else MaiColor.surfaceSunken
    val markdownBody: @Composable (Modifier) -> Unit = { bodyModifier ->
        CompositionLocalProvider(LocalUriHandler provides uriHandler) {
            Markdown(
                content = content,
                colors =
                    markdownColor(
                        text = MaiColor.content,
                        codeBackground = codeSurfaceColor,
                        inlineCodeBackground = codeSurfaceColor,
                        dividerColor = MaiColor.divider,
                        tableBackground = MaiColor.surface,
                        highlightText = MaiColor.content,
                        highlightBackground = codeSurfaceColor,
                    ),
                typography =
                    markdownTypography(
                        h1 = MaiTypography.subtitle.copy(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
                        h2 = MaiTypography.subtitle.copy(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
                        h3 = MaiTypography.body.copy(fontWeight = FontWeight.SemiBold),
                        h4 = MaiTypography.label,
                        h5 = MaiTypography.label,
                        h6 = MaiTypography.caption,
                        text = MaiTypography.body,
                        code = MaiTypography.code,
                        inlineCode = MaiTypography.code,
                        quote = MaiTypography.body.copy(color = MaiColor.contentSecondary),
                        paragraph = MaiTypography.body,
                        ordered = MaiTypography.body,
                        bullet = MaiTypography.body,
                        list = MaiTypography.body,
                        textLink =
                            TextLinkStyles(
                                style = SpanStyle(color = MaiColor.info, textDecoration = TextDecoration.Underline),
                            ),
                        table = MaiTypography.body,
                        alertTitle = MaiTypography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                    ),
                padding =
                    markdownPadding(
                        block = 6.dp,
                        list = 2.dp,
                        listItemTop = 2.dp,
                        listItemBottom = 2.dp,
                    ),
                modifier = bodyModifier,
                imageTransformer = NoExternalImagesTransformer,
                components = components,
            )
        }
    }

    if (!framed) {
        markdownBody(modifier)
        return
    }

    val showHeader = !title.isNullOrBlank() || headerTrailing != null
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken)
                .border(1.dp, MaiColor.border.copy(alpha = 0.45f), MaiShape.field),
    ) {
        if (showHeader) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(MaiColor.surface.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!title.isNullOrBlank()) {
                    MaiText(
                        text = title,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (headerTrailing != null) {
                    headerTrailing()
                }
            }
            MaiDivider(engraved = false)
        }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            SelectionContainer {
                markdownBody(Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * 段落组件：独立成段的图片显示替代文字，其余段落交给库的段落组件。
 *
 * 行内图片与文字混排时不显示：默认实现下独立成段的图片不会走 `image` 组件，只有覆盖段落才能读到
 * 替代文字。
 */
private fun noExternalImageComponents(): MarkdownComponents =
    markdownComponents(
        paragraph = { model: MarkdownComponentModel ->
            val image: ASTNode? = model.node.soloImageChild()
            if (image == null) {
                MarkdownParagraph(content = model.content, node = model.node, style = model.typography.paragraph)
            } else {
                val alt: String = image.resolveImageAlt(model.content).orEmpty()
                MaiText(
                    text =
                        if (alt.isEmpty()) {
                            stringResource(R.string.mai_markdown_image)
                        } else {
                            stringResource(R.string.mai_markdown_image_alt, alt)
                        },
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    )

/** 段落的子节点只有一个 `IMAGE` 时返回该节点；其余情况返回 null。 */
private fun ASTNode.soloImageChild(): ASTNode? {
    val meaningful: List<ASTNode> =
        children.filter { child ->
            child.type != MarkdownTokenTypes.EOL && child.type != MarkdownTokenTypes.WHITE_SPACE
        }
    val only: ASTNode = meaningful.singleOrNull() ?: return null
    return only.takeIf { node -> node.type == MarkdownElementTypes.IMAGE }
}

/** 不加载外部图片的图片转换器：`transform` 返回 null，占位尺寸为零。 */
private object NoExternalImagesTransformer : ImageTransformer {
    @Composable
    override fun transform(link: String): ImageData? = null

    override fun placeholderConfig(
        link: String,
        density: Density,
        containerSize: Size,
        imageWidth: ImageWidth,
        imageSize: Size,
        imageSizeChanged: ((link: String, Size) -> Unit)?,
    ): PlaceholderConfig = PlaceholderConfig(size = Size.Zero)
}

/** 预览用的链接入口：不启动任何外部界面。 */
private val PreviewLinkOpener: LinkOpener = LinkOpener { LinkResult.Opened }

@MaiPreviews
@Composable
private fun MaiMarkdownPreview() {
    MaiPreviewSurface {
        CompositionLocalProvider(LocalLinkOpener provides PreviewLinkOpener) {
            MaiMarkdown(
                content =
                    "# 版本更新\n\n" +
                        "正文与 **加粗** 文本，以及 [官方文档](https://example.com/docs) 链接。\n\n" +
                        "![更新示意图](https://example.com/update.png)\n\n" +
                        "段落中的图片 ![行内示意图](https://example.com/inline.png) 不显示。",
                onLinkResult = {},
            )
        }
    }
}
