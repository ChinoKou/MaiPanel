package io.github.chinokou.maipanel.core.designsystem.icon

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 图标属性到标识的映射与两套变体的完整性（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * 75 个属性与标识的映射逐项对应；每个标识在圆头与方头两套变体里都能解析出 24dp 的矢量。
 */
class MaiIconsTest {
    private val mapping: List<Pair<MaiIconRef, String>> =
        listOf(
            MaiIcons.Navigation.back to "back",
            MaiIcons.Navigation.forward to "forward",
            MaiIcons.Navigation.close to "close",
            MaiIcons.Navigation.menu to "menu",
            MaiIcons.Navigation.expand to "expand",
            MaiIcons.Navigation.collapse to "collapse",
            MaiIcons.Navigation.home to "home",
            MaiIcons.Navigation.settings to "settings",
            MaiIcons.Navigation.scrollToBottom to "scroll-to-bottom",
            MaiIcons.Action.add to "add",
            MaiIcons.Action.edit to "edit",
            MaiIcons.Action.delete to "delete",
            MaiIcons.Action.save to "save",
            MaiIcons.Action.copy to "copy",
            MaiIcons.Action.refresh to "refresh",
            MaiIcons.Action.search to "search",
            MaiIcons.Action.filter to "filter",
            MaiIcons.Action.sort to "sort",
            MaiIcons.Action.notifications to "bell",
            MaiIcons.Action.more to "more",
            MaiIcons.Action.show to "eye",
            MaiIcons.Action.hide to "eye-off",
            MaiIcons.Action.test to "test",
            MaiIcons.Action.download to "download",
            MaiIcons.Action.pause to "pause",
            MaiIcons.Action.play to "play",
            MaiIcons.Status.success to "check",
            MaiIcons.Status.warning to "warning",
            MaiIcons.Status.error to "error",
            MaiIcons.Status.info to "info",
            MaiIcons.Status.loading to "refresh",
            MaiIcons.Domain.connection to "connection",
            MaiIcons.Domain.server to "server",
            MaiIcons.Domain.chat to "chat",
            MaiIcons.Domain.memory to "memory",
            MaiIcons.Domain.plugins to "plugins",
            MaiIcons.Domain.monitor to "monitor",
            MaiIcons.Domain.logs to "logs",
            MaiIcons.Domain.statistics to "stats",
            MaiIcons.Domain.expert to "expert",
            MaiIcons.Domain.lock to "lock",
            MaiIcons.Domain.theme to "theme",
            MaiIcons.Domain.language to "language",
            MaiIcons.Domain.config to "config",
            MaiIcons.Domain.models to "models",
            MaiIcons.BotSettings.module to "bot-module",
            MaiIcons.BotSettings.overview to "bot-overview",
            MaiIcons.BotSettings.identity to "bot-identity",
            MaiIcons.BotSettings.personality to "bot-personality",
            MaiIcons.BotSettings.chat to "bot-chat",
            MaiIcons.BotSettings.replyTiming to "bot-reply-timing",
            MaiIcons.BotSettings.replyStyle to "bot-reply-style",
            MaiIcons.BotSettings.memory to "bot-memory",
            MaiIcons.BotSettings.messages to "bot-messages",
            MaiIcons.BotSettings.sharedGroups to "bot-shared-groups",
            MaiIcons.BotSettings.allSections to "bot-all-sections",
            MaiIcons.BotSettings.source to "bot-source",
            MaiIcons.BotSettings.capabilities to "bot-capabilities",
            MaiIcons.BotSettings.expression to "bot-expression",
            MaiIcons.BotSettings.jargon to "bot-jargon",
            MaiIcons.BotSettings.emoji to "bot-emoji",
            MaiIcons.BotSettings.desktopPet to "bot-desktop-pet",
            MaiIcons.BotSettings.visual to "bot-visual",
            MaiIcons.BotSettings.messageReceive to "bot-message-receive",
            MaiIcons.BotSettings.voice to "bot-voice",
            MaiIcons.BotSettings.keywordReaction to "bot-keyword",
            MaiIcons.BotSettings.responsePostProcess to "bot-post-process",
            MaiIcons.BotSettings.chineseTypo to "bot-typo",
            MaiIcons.BotSettings.responseSplitter to "bot-splitter",
            MaiIcons.BotSettings.http to "bot-http",
            MaiIcons.BotSettings.webui to "bot-webui",
            MaiIcons.BotSettings.plugin to "bot-plugin",
            MaiIcons.BotSettings.pluginRuntime to "bot-plugin-runtime",
            MaiIcons.BotSettings.log to "bot-log",
            MaiIcons.BotSettings.debug to "bot-debug",
            MaiIcons.BotSettings.telemetry to "bot-telemetry",
            MaiIcons.BotSettings.maimMessage to "bot-maim-message",
            MaiIcons.BotSettings.experimental to "bot-experimental",
            MaiIcons.BotSettings.agent to "bot-agent",
            MaiIcons.BotSettings.computer to "bot-computer",
            MaiIcons.BotSettings.files to "bot-files",
        )

    @Test
    fun everyPropertyMapsToTheExpectedIdentifier() {
        assertEquals(81, mapping.size)
        mapping.forEach { (ref, expectedId) -> assertEquals(expectedId, ref.id) }
    }

    @Test
    fun allIconPropertiesResolveInBothVariants() {
        val round: MaiIconSet = maiIconSet(MaiIconVariant.Round)
        val square: MaiIconSet = maiIconSet(MaiIconVariant.Square)
        mapping.forEach { (ref, _) ->
            val roundVector: ImageVector = round.vector(ref)
            val squareVector: ImageVector = square.vector(ref)
            assertNotNull("圆头变体缺少 ${ref.id}", roundVector)
            assertNotNull("方头变体缺少 ${ref.id}", squareVector)
            assertTrue("图标 ${ref.id} 没有宽度", roundVector.defaultWidth.value > 0f)
            assertTrue("图标 ${ref.id} 没有高度", roundVector.defaultHeight.value > 0f)
            assertEquals("图标 ${ref.id} 的视口宽度", 24f, roundVector.viewportWidth, 0.001f)
            assertEquals("图标 ${ref.id} 的视口高度", 24f, roundVector.viewportHeight, 0.001f)
        }
    }

    @Test
    fun navigationAndSortIconsAreAutoMirrored() {
        val mirrored: List<MaiIconRef> =
            listOf(
                MaiIcons.Navigation.back,
                MaiIcons.Navigation.forward,
                MaiIcons.Navigation.close,
                MaiIcons.Navigation.menu,
                MaiIcons.Navigation.expand,
                MaiIcons.Navigation.collapse,
                MaiIcons.Action.sort,
            )
        val round: MaiIconSet = maiIconSet(MaiIconVariant.Round)
        val square: MaiIconSet = maiIconSet(MaiIconVariant.Square)

        mirrored.forEach { ref ->
            assertTrue("图标 ${ref.id} 未声明镜像", round.vector(ref).autoMirror)
            assertTrue("图标 ${ref.id} 的方头变体未声明镜像", square.vector(ref).autoMirror)
        }
    }

    @Test
    fun nonDirectionalIconsAreNotMirrored() {
        val round: MaiIconSet = maiIconSet(MaiIconVariant.Round)
        val nonDirectional: List<MaiIconRef> =
            listOf(
                MaiIcons.Status.success,
                MaiIcons.Status.warning,
                MaiIcons.Status.error,
                MaiIcons.Domain.chat,
                MaiIcons.BotSettings.module,
                MaiIcons.BotSettings.overview,
                MaiIcons.BotSettings.identity,
                MaiIcons.BotSettings.personality,
                MaiIcons.BotSettings.chat,
                MaiIcons.BotSettings.memory,
                MaiIcons.BotSettings.capabilities,
                MaiIcons.BotSettings.expression,
                MaiIcons.BotSettings.keywordReaction,
                MaiIcons.BotSettings.pluginRuntime,
                MaiIcons.BotSettings.agent,
            )

        nonDirectional.forEach { ref ->
            assertTrue("图标 ${ref.id} 不应声明镜像", !round.vector(ref).autoMirror)
        }
    }

    @Test
    fun unknownIdentifierFails() {
        val failure: Throwable? =
            runCatching { maiIconSet(MaiIconVariant.Round).vector(MaiIconRef("not-an-icon")) }.exceptionOrNull()

        assertTrue("缺标识时应当抛出 IllegalStateException", failure is IllegalStateException)
    }

    @Test
    fun statusLoadingSharesTheRefreshIcon() {
        assertEquals(MaiIcons.Action.refresh.id, MaiIcons.Status.loading.id)
    }

    @Test
    fun squareVariantUsesSquareStrokeCapSoDotStrokesRemainVisible() {
        val square: MaiIconSet = maiIconSet(MaiIconVariant.Square)
        val dotIcons: List<MaiIconRef> =
            listOf(
                MaiIcons.Status.info,
                MaiIcons.Status.warning,
                MaiIcons.Status.error,
                MaiIcons.Domain.server,
            )
        dotIcons.forEach { ref ->
            val strokePaths: List<VectorPath> =
                square
                    .vector(ref)
                    .root
                    .filterIsInstance<VectorPath>()
                    .filter { path -> path.stroke != null }
            assertTrue("图标 ${ref.id} 应当包含描边路径", strokePaths.isNotEmpty())
            strokePaths.forEach { path ->
                assertEquals(
                    "方头变体必须使用 StrokeCap.Square 保留短点笔画：${ref.id}",
                    StrokeCap.Square,
                    path.strokeLineCap,
                )
            }
        }
    }
}
