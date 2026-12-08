package io.github.chinokou.maipanel.feature.apps.learning.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.corpus.CorpusApi
import io.github.chinokou.maipanel.core.contract.corpus.ExtractTextRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.PrepareTextRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.TextLearningKind
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** 长文自动学习共享仓库（覆盖分段与逐段抽取 2 个端点及跨段去重规则）。 */
@Singleton
public class TextLearningRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        private fun activeSession(): BackendSession =
            sessionController.activeSession.value
                ?: error("长文学习仓库要求当前存在活跃的 BackendSession")

        private fun api(): CorpusApi = activeSession().api(CorpusApi::class)

        public suspend fun prepareChunks(text: String): ApiResult<List<String>> =
            api().prepareTextLearning(PrepareTextRequestDto(text = text)).map { dto -> dto.chunks }

        public suspend fun extractChunk(
            kind: TextLearningTargetKind,
            chunkText: String,
        ): ApiResult<List<TextLearningCandidateItem>> {
            val wireKind =
                when (kind) {
                    TextLearningTargetKind.Expression -> TextLearningKind.Expression
                    TextLearningTargetKind.Jargon -> TextLearningKind.Jargon
                }
            return api().extractTextLearning(ExtractTextRequestDto(kind = wireKind, text = chunkText)).map { dto ->
                dto.candidates.mapIndexed { index, candidate ->
                    TextLearningCandidateItem(
                        id = "${kind.name}-$index-${candidate.title.hashCode()}-${candidate.description.hashCode()}",
                        title = candidate.title.trim(),
                        description = candidate.description.trim(),
                        evidence = candidate.evidence.trim(),
                        selected = true,
                    )
                }
            }
        }

        public companion object {
            /**
             * 将新抽取的候选列表按业务去重键合并进既有列表：
             * - 黑话按小写词条去重；
             * - 表达按 `situation + style` 组合去重。
             */
            public fun mergeCandidates(
                kind: TextLearningTargetKind,
                existing: List<TextLearningCandidateItem>,
                incoming: List<TextLearningCandidateItem>,
                idPrefix: String,
            ): List<TextLearningCandidateItem> {
                val seenKeys: MutableSet<String> = existing.mapTo(HashSet()) { item -> deduplicationKey(kind, item) }
                val result: MutableList<TextLearningCandidateItem> = existing.toMutableList()
                incoming.forEachIndexed { index, candidate ->
                    val normalized =
                        candidate.copy(
                            title = candidate.title.trim(),
                            description = candidate.description.trim(),
                            evidence = candidate.evidence.trim(),
                        )
                    if (normalized.title.isEmpty() && normalized.description.isEmpty()) return@forEachIndexed
                    val key = deduplicationKey(kind, normalized)
                    if (seenKeys.add(key)) {
                        result += normalized.copy(id = "$idPrefix-$index-${result.size}")
                    }
                }
                return result
            }

            public fun deduplicationKey(
                kind: TextLearningTargetKind,
                item: TextLearningCandidateItem,
            ): String =
                when (kind) {
                    TextLearningTargetKind.Jargon -> {
                        item.title.trim().lowercase(Locale.ROOT)
                    }

                    TextLearningTargetKind.Expression -> {
                        "${item.title.trim().lowercase(Locale.ROOT)}\u0000${item.description.trim().lowercase(Locale.ROOT)}"
                    }
                }

            /** 计算某次导入目标作用域的稳定键，用于标记已导入项避免重复提交。 */
            public fun scopeKey(
                isGlobal: Boolean,
                targetIds: List<String>,
            ): String =
                if (isGlobal) {
                    "global"
                } else {
                    "targets:${targetIds.filter(String::isNotBlank).sorted().joinToString(",")}"
                }
        }
    }
