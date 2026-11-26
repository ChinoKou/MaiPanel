package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.testCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 组合页规格与目录的一致性（docs/ARCHITECTURE.md §11.8）。 */
class ComposedPagesTest {
    private val catalog = testCatalog

    @Test
    fun pageIdsAndTabIdsAreUnique() {
        assertEquals(
            ComposedPageId.entries.size,
            ComposedPages.all
                .map { spec -> spec.pageId }
                .distinct()
                .size,
        )
        assertEquals(
            ComposedPages.all.size,
            ComposedPages.all
                .map { spec -> spec.tabId }
                .distinct()
                .size,
        )
    }

    @Test
    fun everySpecHasAComposedTabWithOneFixedPage() {
        ComposedPages.all.forEach { spec ->
            val tab = requireNotNull(catalog.tab(spec.tabId)) { "目录中没有页签：${spec.tabId}" }
            assertEquals("${spec.tabId} 的编辑域类型", EditScopeKind.Composed, tab.scopeKind)
            assertEquals("${spec.tabId} 应只有一个固定页面", 1, tab.tree.pages.size)
            val page: DisplayPage = tab.tree.pages.single()
            assertEquals(spec.pageId.value, page.id)
            assertEquals(DisplayPageKind.SpecialPage, page.kind)
            assertEquals(spec.writeScopes, page.writeScopes)
            assertEquals(spec.writeScopes, tab.writeScopes)
            assertEquals(spec.sections.toSet(), tab.sections)
            assertEquals(spec.sections, tab.tree.sectionOrder())
            assertTrue("${spec.tabId} 应是单页页签", tab.singlePage)
            assertTrue("${spec.tabId} 应有声明分区", spec.sections.isNotEmpty())
            assertEquals("${spec.tabId} 应能按页签标识取回规格", spec, ComposedPages.ofTab(spec.tabId))
            assertEquals(spec, ComposedPages.of(spec.pageId))
        }
    }

    @Test
    fun everyComposedTabHasASpec() {
        catalog.tabs().filter { tab -> tab.scopeKind == EditScopeKind.Composed }.forEach { tab ->
            val spec: ComposedPageSpec = ComposedPages.ofTab(tab.id)
            assertEquals(tab.id, spec.tabId)
            assertEquals(1, tab.tree.pages.size)
            assertEquals(
                spec.pageId.value,
                tab.tree.pages
                    .single()
                    .id,
            )
        }
    }

    @Test
    fun blockIdsAreUniqueAndGroupsStayInsideDeclaredSections() {
        ComposedPages.all.forEach { spec ->
            assertEquals(
                "${spec.pageId} 的块标识必须唯一",
                spec.blocks.size,
                spec.blocks
                    .map { block -> block.id }
                    .distinct()
                    .size,
            )
            spec.blocks.forEach { block ->
                assertTrue("${spec.pageId}/${block.id} 至少要有一个字段组", block.groups.isNotEmpty())
                assertTrue("${spec.pageId}/${block.id} 至少要有字段", block.paths.isNotEmpty())
                block.groups.forEach { group ->
                    assertTrue(
                        "${spec.pageId}/${block.id} 的字段组分区不在规格分区内：${group.section}",
                        group.section in spec.sections,
                    )
                    assertTrue("${spec.pageId}/${block.id} 的字段组没有字段", group.paths.isNotEmpty())
                    group.paths.forEach { path ->
                        assertEquals(
                            "${spec.pageId} 的字段 $path 与字段组分区 ${group.section} 不一致",
                            group.section,
                            path.segments.first(),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun declaredPathsHaveNoDuplicates() {
        ComposedPages.all.forEach { spec ->
            assertEquals(
                "${spec.pageId} 有重复声明的字段",
                spec.declaredPaths.size,
                spec.declaredPathSet.size,
            )
            spec.declaredPaths.forEach { path ->
                assertTrue("${spec.pageId} 的声明路径无法反查块：$path", spec.owns(path))
                assertTrue("${spec.pageId} 的声明路径无法反查块：$path", spec.blockOf(path) != null)
            }
        }
    }

    @Test
    fun composedPageSpecHasNoPageLevelTitle() {
        val fields: Set<String> =
            ComposedPageSpec::class.java.declaredFields
                .map { field -> field.name }
                .toSet()
        assertTrue("组合页规格不应再携带页面标题", "titleRes" !in fields)
        assertTrue("组合页规格不应再携带页面说明", "subtitleRes" !in fields)
    }

    @Test
    fun exclusionPrefixesAreUniqueAndNonEmpty() {
        ComposedPages.all.forEach { spec ->
            assertEquals(
                "${spec.pageId} 有重复的排除前缀",
                spec.exclusions.size,
                spec.exclusions
                    .map { exclusion -> exclusion.prefix }
                    .distinct()
                    .size,
            )
            spec.exclusions.forEach { exclusion ->
                assertTrue("${spec.pageId} 的排除前缀为空", exclusion.prefix.isNotEmpty())
                assertTrue("${spec.pageId} 的排除项没有写明原因", exclusion.reason.isNotBlank())
            }
        }
    }

    @Test
    fun memoryLearningBlocksHaveDistinctCardTitles() {
        val expressionBlock = ComposedPages.Memory.blocks.first { block -> block.id == "expression-learning" }
        val jargonBlock = ComposedPages.Memory.blocks.first { block -> block.id == "jargon-learning" }
        assertTrue("表达学习与黑话学习块应有各自不同的卡片标题", expressionBlock.titleRes != jargonBlock.titleRes)
    }

    @Test
    fun memoryEmojiBlockMergesHighFrequencySettings() {
        val emojiBlock = ComposedPages.Memory.block("emoji")
        assertEquals(
            listOf(
                FieldPath.parse("emoji.steal_emoji"),
                FieldPath.parse("emoji.content_filtration"),
                FieldPath.parse("emoji.use_new_send_logic"),
                FieldPath.parse("emoji.max_reg_num"),
                FieldPath.parse("emoji.do_replace"),
                FieldPath.parse("emoji.cache_cleanup.enabled"),
            ),
            emojiBlock.paths,
        )
        val excludedPrefixes: Set<String> =
            ComposedPages.Memory.exclusions
                .map { exclusion -> exclusion.prefix.joinToString(separator = ".") }
                .toSet()
        assertEquals(
            setOf(
                "emoji.emoji_send_num",
                "emoji.check_interval",
                "emoji.max_emoji_size_mb",
                "emoji.cache_cleanup.check_interval_hours",
                "emoji.cache_cleanup.emoji_file_retention_days",
                "emoji.cache_cleanup.no_file_record_retention_days",
            ),
            excludedPrefixes.filterTo(mutableSetOf()) { prefix -> prefix.startsWith("emoji.") },
        )
    }

    @Test
    fun identityPageOwnsPromptBlockMovedFromChat() {
        val promptBlock = ComposedPages.Identity.block("prompt")
        assertEquals(
            listOf(
                FieldPath.parse("chat.reply_style.group_chat_prompt"),
                FieldPath.parse("chat.reply_style.private_chat_prompts"),
                FieldPath.parse("chat.reply_style.chat_prompts"),
            ),
            promptBlock.paths,
        )
        assertTrue(ComposedPages.Chat.blocks.none { block -> block.id == "prompt" })
        val chatExcludedPrefixes: Set<String> =
            ComposedPages.Chat.exclusions
                .map { exclusion -> exclusion.prefix.joinToString(separator = ".") }
                .toSet()
        assertTrue("chat.reply_style.group_chat_prompt" in chatExcludedPrefixes)
        assertTrue("chat.reply_style.private_chat_prompts" in chatExcludedPrefixes)
        assertTrue("chat.reply_style.chat_prompts" in chatExcludedPrefixes)
    }

    @Test
    fun messagesPageReorganizesThreeHighFrequencyBlocks() {
        assertEquals(
            listOf(
                FieldPath.parse("voice.enable_asr"),
                FieldPath.parse("message_receive.ban_words"),
                FieldPath.parse("message_receive.ban_msgs_regex"),
            ),
            ComposedPages.Messages.block("message-filter").paths,
        )
        assertEquals(
            listOf(
                FieldPath.parse("visual.image_quality"),
                FieldPath.parse("visual.handle_oversized_images"),
                FieldPath.parse("visual.max_image_size_mb"),
                FieldPath.parse("visual.oversized_image_handle_method"),
                FieldPath.parse("visual.image_cache_cleanup.enabled"),
            ),
            ComposedPages.Messages.block("visual").paths,
        )
        assertEquals(
            listOf(
                FieldPath.parse("response_post_process.enable_response_post_process"),
                FieldPath.parse("response_splitter.enable"),
                FieldPath.parse("response_splitter.mode"),
                FieldPath.parse("response_splitter.max_length"),
                FieldPath.parse("response_splitter.max_split_num"),
                FieldPath.parse("chinese_typo.enable"),
                FieldPath.parse("chinese_typo.enable_correction_quote"),
            ),
            ComposedPages.Messages.block("reply-processing").paths,
        )
    }
}

private fun ComposedPageSpec.block(id: String): ComposedBlockSpec = blocks.first { block -> block.id == id }
