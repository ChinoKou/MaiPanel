package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.schema.formFieldsOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.testSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 组合页的字段覆盖：声明 ∪ 排除 ∪ 全局隐藏等于该页分区经 `formFieldsOf` 得到的全部字段。
 *
 * 覆盖测试与页面渲染使用同一个字段展开函数，路径失效或漏项会直接报出差异。
 */
class ComposedPagesCoverageTest {
    private val schema: ConfigSchemaDto = testSchema()
    private val globalHidden: Set<FieldPath> = SettingsCatalogRules.Default.hiddenFields

    @Test
    fun declaredAndExcludedFieldsCoverEachPageExactly() {
        ComposedPages.all.forEach { spec ->
            val expected: Set<FieldPath> = expectedPathsOf(spec)
            val declared: Set<FieldPath> = spec.declaredPathSet
            val excluded: Set<FieldPath> = spec.excludedPathsWithin(expected)
            assertEquals(
                "${spec.pageId} 声明了期望集合之外的字段：${declared - expected}",
                emptySet<FieldPath>(),
                declared - expected,
            )
            assertEquals(
                "${spec.pageId} 声明与排除重叠：${declared intersect excluded}",
                emptySet<FieldPath>(),
                declared intersect excluded,
            )
            assertEquals(
                "${spec.pageId} 有字段既未声明也未排除：${expected - declared - excluded}",
                emptySet<FieldPath>(),
                expected - declared - excluded,
            )
            assertEquals("${spec.pageId} 覆盖不完整", expected, declared + excluded)
        }
    }

    @Test
    fun declaredAndExcludedFieldCountsMatchThePageDesign() {
        assertEquals(8, ComposedPages.Identity.declaredPathSet.size)
        assertEquals(10, ComposedPages.Chat.declaredPathSet.size)
        assertEquals(4, ComposedPages.Memory.declaredPathSet.count { path -> path.segments.first() == "a_memorix" })
        assertEquals(12, ComposedPages.Memory.declaredPathSet.size)
        assertEquals(15, ComposedPages.Messages.declaredPathSet.size)
        assertEquals(24, ComposedPages.Identity.exclusions.size)
        assertEquals(13, ComposedPages.Chat.exclusions.size)
        assertEquals(63, ComposedPages.Memory.exclusions.size)
        assertEquals(14, ComposedPages.Messages.exclusions.size)
    }

    @Test
    fun identityPageKeepsOnlyTheVisibleIdentityBlocks() {
        assertEquals(
            listOf("name", "persona", "prompt"),
            ComposedPages.Identity.blocks.map { block -> block.id },
        )
        val expected: Set<FieldPath> = expectedPathsOf(ComposedPages.Identity)
        val excluded: Set<FieldPath> = ComposedPages.Identity.excludedPathsWithin(expected)
        assertEquals(expected - ComposedPages.Identity.declaredPathSet, excluded)
        val expectedInChatPage: Set<FieldPath> = ComposedPages.Chat.declaredPathSet
        val actualInChatExclusions: Set<FieldPath> =
            ComposedPages.Identity.exclusions
                .filter { exclusion -> exclusion.reason == "在聊天与回复页编辑" }
                .flatMapTo(mutableSetOf()) { exclusion ->
                    expected.filter { path -> path.segments.startsWith(exclusion.prefix) }
                }
        assertEquals(expectedInChatPage, actualInChatExclusions)
        ComposedPages.Identity.exclusions.forEach { exclusion ->
            assertTrue(
                "身份页排除原因未预期：${exclusion.reason}",
                exclusion.reason == "只在全部组编辑" || exclusion.reason == "在聊天与回复页编辑",
            )
        }
    }

    @Test
    fun memoryPageKeepsOnlyTheFourMemorySwitches() {
        val declared: Set<FieldPath> =
            ComposedPages.Memory.declaredPathSet.filterTo(mutableSetOf()) { path -> path.segments.first() == "a_memorix" }
        assertEquals(
            setOf(
                FieldPath.parse("a_memorix.plugin.enabled"),
                FieldPath.parse("a_memorix.person_profile.enabled"),
                FieldPath.parse("a_memorix.integration.heuristic_memory_recall_enabled"),
                FieldPath.parse("a_memorix.image_memory.enabled"),
            ),
            declared,
        )
        val expected: Set<FieldPath> =
            expectedPathsOf(ComposedPages.Memory).filterTo(mutableSetOf()) { path -> path.segments.first() == "a_memorix" }
        assertEquals(
            "a_memorix 的其余字段都应命中排除表",
            expected - declared,
            ComposedPages.Memory.excludedPathsWithin(expected),
        )
        ComposedPages.Memory.exclusions
            .filter { exclusion -> exclusion.prefix.first() == "a_memorix" }
            .filter { exclusion -> exclusion.prefix != listOf("a_memorix", "shared_memory_groups") }
            .forEach { exclusion ->
                assertEquals(
                    "排除项 ${exclusion.prefix.joinToString(separator = ".")} 的原因",
                    "只在全部组编辑",
                    exclusion.reason,
                )
            }
        assertEquals(
            listOf("memory-switches", "expression-learning", "jargon-learning", "emoji"),
            ComposedPages.Memory.blocks.map { block -> block.id },
        )
    }

    @Test
    fun chatPageKeepsOnlyTheVisibleReplySettings() {
        assertEquals(
            setOf(
                FieldPath.parse("chat.enable_reply_at"),
                FieldPath.parse("chat.reply_timing.mentioned_bot_reply"),
                FieldPath.parse("chat.reply_timing.inevitable_at_reply"),
                FieldPath.parse("chat.max_context_size"),
                FieldPath.parse("chat.max_private_context_size"),
                FieldPath.parse("chat.reply_timing.talk_value"),
                FieldPath.parse("chat.reply_timing.message_debounce_mode"),
                FieldPath.parse("chat.reply_timing.private_message_debounce_mode"),
                FieldPath.parse("chat.reply_style.group_quote_frequency"),
                FieldPath.parse("chat.reply_style.private_quote_frequency"),
            ),
            ComposedPages.Chat.declaredPathSet,
        )
        assertEquals(
            listOf("behavior", "context", "frequency", "debounce", "quote"),
            ComposedPages.Chat.blocks.map { block -> block.id },
        )
        val expectedPromptPaths: Set<FieldPath> =
            setOf(
                FieldPath.parse("chat.reply_style.group_chat_prompt"),
                FieldPath.parse("chat.reply_style.private_chat_prompts"),
                FieldPath.parse("chat.reply_style.chat_prompts"),
            )
        assertEquals(
            expectedPromptPaths,
            ComposedPages.Chat.exclusions
                .filter { exclusion -> exclusion.reason == "在身份与人格页编辑" }
                .mapTo(mutableSetOf()) { exclusion -> FieldPath(exclusion.prefix) },
        )
        ComposedPages.Chat.exclusions.forEach { exclusion ->
            assertTrue(
                "聊天页排除原因未预期：${exclusion.reason}",
                exclusion.reason == "只在全部组编辑" || exclusion.reason == "在身份与人格页编辑",
            )
        }
        val expected: Set<FieldPath> = expectedPathsOf(ComposedPages.Chat)
        assertEquals(
            "聊天页的其余字段都应命中排除表",
            expected - ComposedPages.Chat.declaredPathSet,
            ComposedPages.Chat.excludedPathsWithin(expected),
        )
    }

    @Test
    fun messagesPageKeepsOnlyTheVisibleMessageBlocks() {
        assertEquals(
            listOf("message-filter", "visual", "reply-processing"),
            ComposedPages.Messages.blocks.map { block -> block.id },
        )
        assertEquals(
            setOf(
                FieldPath.parse("visual.max_image_num"),
                FieldPath.parse("visual.wait_image_recognize_max_time"),
                FieldPath.parse("visual.image_cache_cleanup.check_interval_hours"),
                FieldPath.parse("visual.image_cache_cleanup.image_file_retention_days"),
                FieldPath.parse("visual.image_cache_cleanup.no_file_result_retention_days"),
                FieldPath.parse("response_post_process.typing_speed"),
                FieldPath.parse("response_splitter.max_sentence_num"),
                FieldPath.parse("response_splitter.enable_kaomoji_protection"),
                FieldPath.parse("response_splitter.enable_overflow_return_all"),
                FieldPath.parse("chinese_typo.correction_quote_probability"),
                FieldPath.parse("chinese_typo.error_rate"),
                FieldPath.parse("chinese_typo.min_freq"),
                FieldPath.parse("chinese_typo.tone_error_rate"),
                FieldPath.parse("chinese_typo.word_replace_rate"),
            ),
            ComposedPages.Messages.excludedPathsWithin(expectedPathsOf(ComposedPages.Messages)),
        )
        ComposedPages.Messages.exclusions.forEach { exclusion ->
            assertEquals("只在全部组编辑", exclusion.reason)
        }
        assertEquals(
            setOf(
                "voice",
                "message_receive",
                "visual",
                "response_post_process",
                "response_splitter",
                "chinese_typo",
            ),
            ComposedPages.Messages.sections.toSet(),
        )
    }

    @Test
    fun everyExclusionPrefixMatchesAtLeastOneField() {
        ComposedPages.all.forEach { spec ->
            val expected: Set<FieldPath> = expectedPathsOf(spec)
            spec.exclusions.forEach { exclusion ->
                assertTrue(
                    "${spec.pageId} 的排除前缀 ${exclusion.prefix.joinToString(separator = ".")} 没有命中任何字段",
                    expected.any { path -> path.segments.startsWith(exclusion.prefix) },
                )
            }
        }
    }

    @Test
    fun declaredPathsExistAndGroupsUseOneFormSection() {
        ComposedPages.all.forEach { spec ->
            spec.sections.forEach { section ->
                val nested: ConfigSchemaDto = requireNotNull(schema.nested[section]) { "schema 中没有分区 $section" }
                val fields = formFieldsOf(schema = nested, root = FieldPath(listOf(section)))
                val byPath = fields.associateBy { field -> field.path }
                spec.blocks.forEach { block ->
                    block.groups.filter { group -> group.section == section }.forEach { group ->
                        val sections: Set<String?> =
                            group.paths
                                .map { path ->
                                    val field = byPath[path] ?: error("${spec.pageId} 的字段 $path 不在 schema 的表单字段中")
                                    field.section
                                }.toSet()
                        assertTrue(
                            "${spec.pageId}/${block.id} 的字段组跨越了多个表单分组：$sections",
                            sections.size <= 1,
                        )
                    }
                }
            }
        }
    }

    private fun expectedPathsOf(spec: ComposedPageSpec): Set<FieldPath> =
        spec.sections
            .flatMap { section ->
                val nested: ConfigSchemaDto = requireNotNull(schema.nested[section]) { "schema 中没有分区 $section" }
                formFieldsOf(schema = nested, root = FieldPath(listOf(section))).map { field -> field.path }
            }.filterNot { path -> path in globalHidden }
            .toSet()
}

private fun List<String>.startsWith(prefix: List<String>): Boolean = size >= prefix.size && subList(0, prefix.size) == prefix
