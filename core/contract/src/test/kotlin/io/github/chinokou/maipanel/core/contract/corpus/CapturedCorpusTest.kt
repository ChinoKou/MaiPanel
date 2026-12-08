package io.github.chinokou.maipanel.core.contract.corpus

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertTrue

class CapturedCorpusTest {
    @Test
    fun decodesRealExpressionAndReviewFixtures() {
        val list =
            ContractJson.decodeFromString<ExpressionListResponseDto>(
                Fixtures.read("corpus", "expression-list-real"),
            )
        assertTrue(list.success)
        assertTrue(list.page >= 1)

        val stats =
            ContractJson.decodeFromString<ExpressionStatsSummaryResponseDto>(
                Fixtures.read("corpus", "expression-stats-real"),
            )
        assertTrue(stats.success)
        assertTrue(stats.data.total >= 0)

        val reviewStats =
            ContractJson.decodeFromString<ExpressionReviewStatsDto>(
                Fixtures.read("corpus", "expression-review-stats-real"),
            )
        assertTrue(reviewStats.total >= 0)

        val clusters =
            ContractJson.decodeFromString<ExpressionClusterListResponseDto>(
                Fixtures.read("corpus", "expression-clusters-real"),
            )
        assertTrue(clusters.success)

        val spaces =
            ContractJson.decodeFromString<ExpressionVectorSpacesResponseDto>(
                Fixtures.read("corpus", "expression-vector-spaces-real"),
            )
        assertTrue(spaces.success)
    }

    @Test
    fun decodesRealJargonTextLearningAndPersonFixtures() {
        val jargons =
            ContractJson.decodeFromString<JargonListResponseDto>(
                Fixtures.read("corpus", "jargon-list-real"),
            )
        assertTrue(jargons.success)

        val jargonStats =
            ContractJson.decodeFromString<JargonStatsResponseDto>(
                Fixtures.read("corpus", "jargon-stats-real"),
            )
        assertTrue(jargonStats.success)

        val prepared =
            ContractJson.decodeFromString<PrepareTextResponseDto>(
                Fixtures.read("corpus", "learning-prepare-real"),
            )
        assertTrue(prepared.chunks.isNotEmpty())

        val persons =
            ContractJson.decodeFromString<PersonListResponseDto>(
                Fixtures.read("corpus", "person-list-real"),
            )
        assertTrue(persons.success)
    }
}
