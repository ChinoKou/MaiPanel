package io.github.chinokou.maipanel.feature.apps.learning.domain

import org.junit.Test
import kotlin.test.assertEquals

class TextLearningWorkflowTest {
    @Test
    fun mergesCandidatesWithKindSpecificDeduplicationKeys() {
        val existingJargon =
            listOf(
                TextLearningCandidateItem(id = "j1", title = "YYDS", description = "永远的神", evidence = "真 yyds"),
            )
        val incomingJargon =
            listOf(
                TextLearningCandidateItem(id = "j2", title = "yyds", description = "重复大小写", evidence = "again"),
                TextLearningCandidateItem(id = "j3", title = "绝绝子", description = "极好", evidence = "绝绝子"),
            )
        val mergedJargon =
            TextLearningRepository.mergeCandidates(
                kind = TextLearningTargetKind.Jargon,
                existing = existingJargon,
                incoming = incomingJargon,
                idPrefix = "chunk1",
            )
        assertEquals(2, mergedJargon.size)
        assertEquals(listOf("YYDS", "绝绝子"), mergedJargon.map { it.title })

        val existingExp =
            listOf(
                TextLearningCandidateItem(id = "e1", title = "打招呼", description = "元气问候", evidence = "早上好呀"),
            )
        val incomingExp =
            listOf(
                TextLearningCandidateItem(id = "e2", title = "打招呼", description = "元气问候", evidence = "重复组合"),
                TextLearningCandidateItem(id = "e3", title = "打招呼", description = "慵懒回应", evidence = "早啊"),
            )
        val mergedExp =
            TextLearningRepository.mergeCandidates(
                kind = TextLearningTargetKind.Expression,
                existing = existingExp,
                incoming = incomingExp,
                idPrefix = "chunk1",
            )
        assertEquals(2, mergedExp.size)
        assertEquals(listOf("元气问候", "慵懒回应"), mergedExp.map { it.description })
    }

    @Test
    fun buildsStableScopeKeysForGlobalAndSortedTargets() {
        assertEquals("global", TextLearningRepository.scopeKey(isGlobal = true, targetIds = listOf("b", "a")))
        assertEquals("targets:a,b", TextLearningRepository.scopeKey(isGlobal = false, targetIds = listOf("b", "a")))
    }
}
