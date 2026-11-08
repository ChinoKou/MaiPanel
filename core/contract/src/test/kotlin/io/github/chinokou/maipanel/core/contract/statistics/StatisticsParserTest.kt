package io.github.chinokou.maipanel.core.contract.statistics

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** `statistics` 域的解析规则（docs/ARCHITECTURE.md §2 第 6 条、§11.9 第 2 条）。 */
class StatisticsParserTest {
    @Test
    fun detailedSnapshotTimesParseAsServerLocalTime() {
        val detailed: DetailedStatisticsDto = detailedOf()

        assertEquals(
            LocalDateTime.parse("2026-11-08T12:00:00.123456"),
            detailed.generatedLocalDateTime(),
        )
        val period: DetailedPeriodDto = detailed.periods.first()
        assertEquals(LocalDateTime.parse("2026-10-01T00:00:00"), period.startLocalDateTime())
        assertEquals(LocalDateTime.parse("2026-11-08T12:00:00"), period.endLocalDateTime())
    }

    @Test
    fun unparseableTimesReturnNull() {
        val detailed: DetailedStatisticsDto =
            DetailedStatisticsDto(
                generatedAt = "生成时间未知",
                periods = listOf(DetailedPeriodDto(startTime = "", endTime = "启动时刻未知")),
            )

        assertNull(detailed.generatedLocalDateTime())
        assertNull(detailed.periods.single().startLocalDateTime())
        assertNull(detailed.periods.single().endLocalDateTime())
    }

    @Test
    fun offsetTimeKeepsItsOwnWallTime() {
        val detailed: DetailedStatisticsDto = DetailedStatisticsDto(generatedAt = "2026-11-08T12:00:00+08:00")

        assertEquals(LocalDateTime.parse("2026-11-08T12:00:00"), detailed.generatedLocalDateTime())
    }

    @Test
    fun fixtureDetailedTimesUseTheParsers() {
        val detailed: DetailedStatisticsDto = detailedOf()

        assertEquals(LocalDateTime.parse("2026-11-08T12:00:00.123456"), detailed.generatedLocalDateTime())
        assertEquals(LocalDateTime.parse("2026-11-08T12:00:00"), detailed.periods.last().endLocalDateTime())
    }

    private fun detailedOf(): DetailedStatisticsDto = ContractJson.decodeFromString(Fixtures.read("statistics", "detailed"))
}
