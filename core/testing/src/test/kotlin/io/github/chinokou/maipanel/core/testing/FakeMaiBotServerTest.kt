package io.github.chinokou.maipanel.core.testing

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** [FakeMaiBotServer] 的用例（docs/ARCHITECTURE.md §13）。 */
class FakeMaiBotServerTest {
    private val client: OkHttpClient = OkHttpClient()
    private val server: FakeMaiBotServer = FakeMaiBotServer()

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun routesByMethodAndPath() {
        server.on("GET", "/a") { FakeResponse(body = "get-response") }

        val getResponse =
            client
                .newCall(Request.Builder().url(server.url("/a?x=1")).build())
                .execute()
        try {
            assertEquals(200, getResponse.code)
            assertEquals("get-response", getResponse.body.string())
        } finally {
            getResponse.close()
        }

        val postResponse =
            client
                .newCall(
                    Request
                        .Builder()
                        .url(server.url("/a"))
                        .post("".toRequestBody())
                        .build(),
                ).execute()
        try {
            assertEquals(404, postResponse.code)
        } finally {
            postResponse.close()
        }
    }

    @Test
    fun recordsRequests() {
        server.on("GET", "/recorded") { FakeResponse() }

        client
            .newCall(Request.Builder().url(server.url("/recorded?query=1")).build())
            .execute()
            .close()

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/recorded", request.url.encodedPath)
        assertEquals(1, server.requests().size)
    }

    @Test
    fun droppedConnection() {
        server.on("GET", "/drop") { FakeResponse(dropConnection = true) }

        assertFailsWith<IOException> {
            client.newCall(Request.Builder().url(server.url("/drop")).build()).execute()
        }
        assertTrue(server.requests().isNotEmpty())
    }
}
