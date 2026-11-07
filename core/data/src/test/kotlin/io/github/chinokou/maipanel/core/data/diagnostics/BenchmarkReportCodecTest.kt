package io.github.chinokou.maipanel.core.data.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCapture
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPhase
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkRoundResult
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStepPhase
import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.testing.diagnostics.BenchmarkTestData
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BenchmarkReportCodecTest {
    private val codec = BenchmarkReportCodec()

    @Test
    fun jsonRoundTripPreservesRawFramesAndMissingReasons() {
        val report =
            BenchmarkTestData.report().copy(
                rounds =
                    listOf(
                        BenchmarkRoundResult(
                            scenarioId = "settings",
                            scenarioVersion = 1,
                            workloadId = "settings-v1",
                            phase = BenchmarkPhase.Measuring,
                            round = 1,
                            status = BenchmarkStatus.Completed,
                            steps =
                                listOf(
                                    BenchmarkTestData.stepResult("prepare", 0L, 100L, BenchmarkStepPhase.Preparation),
                                    BenchmarkTestData.stepResult("measure", 100L, 2000L),
                                ),
                            capture =
                                BenchmarkCapture(
                                    frames =
                                        listOf(
                                            BenchmarkTestData.frame(900_000_000L, 50L),
                                            BenchmarkTestData.frame().copy(unavailable = mapOf("gpu" to "system unavailable")),
                                        ),
                                    droppedReports = 2,
                                    limitations = listOf("main window only"),
                                ),
                        ),
                    ),
            )

        assertEquals(report, codec.decode(codec.encode(report)))
        assertTrue(codec.encode(report).contains("ui-workload"))
        val readable = codec.readable(report)
        assertTrue(readable.contains("droppedReports=2"))
        assertTrue(readable.contains("coverage=main window only"))
        assertTrue(readable.contains("P99ns=Unavailable"))
        val clipboard = LocalJson.parseToJsonElement(codec.clipboardJson(report)).jsonObject
        assertEquals("true", clipboard.getValue("rawFramesOmitted").jsonPrimitive.content)
        val statistics =
            clipboard
                .getValue("rounds")
                .jsonArray
                .single()
                .jsonObject
                .getValue("statistics")
                .jsonObject
        assertEquals(
            "1",
            statistics
                .getValue("total")
                .jsonObject
                .getValue("sampleCount")
                .jsonPrimitive.content,
        )
        assertEquals(
            "10000000",
            statistics
                .getValue("total")
                .jsonObject
                .getValue("medianNanos")
                .jsonPrimitive.content,
        )
    }

    @Test
    fun malformedReportCannotBecomeSuccessfulEmptyResult() {
        assertFailsWith<SerializationException> { codec.decode("{}") }
        assertFailsWith<SerializationException> { codec.decode("invalid") }
    }
}
