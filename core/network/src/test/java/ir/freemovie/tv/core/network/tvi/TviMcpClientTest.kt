package ir.freemovie.tv.core.network.tvi

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TviMcpClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: TviMcpClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = TviMcpClient(
            httpClient = OkHttpClient(),
            endpointUrl = server.url("/api/v1/mcp").toString(),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun initializeParsesServerInfo() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "jsonrpc": "2.0",
                      "id": 1,
                      "result": {
                        "protocolVersion": "2025-03-26",
                        "capabilities": {"tools": {"listChanged": false}},
                        "serverInfo": {"name": "tvi-platform-mcp", "version": "1.1.0"},
                        "instructions": "TVI Platform MCP Server"
                      }
                    }
                    """.trimIndent()
                )
        )

        val result = client.initialize()
        assertTrue(result is TviMcpResult.Success)
        val info = (result as TviMcpResult.Success).data
        assertEquals("tvi-platform-mcp", info.name)
        assertEquals("1.1.0", info.version)
    }

    @Test
    fun callToolSendsBearerTokenAndParsesResponse() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "jsonrpc": "2.0",
                      "id": 1,
                      "result": {
                        "content": [{"type": "text", "text": "{\"watchlist\":[]}"}],
                        "isError": false
                      }
                    }
                    """.trimIndent()
                )
        )

        val result = client.getMyWatchlist("test_token_123")
        assertTrue(result is TviMcpResult.Success)
        val recorded = server.takeRequest()
        assertEquals("Bearer test_token_123", recorded.getHeader("Authorization"))
        assertTrue(recorded.body.readUtf8().contains("get_my_watchlist"))
    }

    @Test
    fun unauthorizedReturnsFlaggedError() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"jsonrpc":"2.0","id":1,"error":{"code":-32001,"message":"Unauthorized: invalid MCP token."}}""")
        )

        val result = client.getFavorites("bad_token")
        assertTrue(result is TviMcpResult.Error)
        val err = result as TviMcpResult.Error
        assertTrue(err.isUnauthorized)
        assertEquals(401, err.code)
    }

    @Test
    fun emptyTokenRejectedLocallyWithoutNetworkCall() = runBlocking {
        val result = client.getMyWatchlist("   ")
        assertTrue(result is TviMcpResult.Error)
        assertTrue((result as TviMcpResult.Error).isUnauthorized)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun markMovieStatusIncludesOptionalRatingAndYear() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"jsonrpc":"2.0","id":1,"result":{"content":[{"type":"text","text":"ok"}],"isError":false}}""")
        )

        val result = client.markMovieStatus(
            token = "tok",
            status = "watched",
            query = "Inception",
            year = 2010,
            rating = 5,
        )
        assertTrue(result is TviMcpResult.Success)
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("\"mark_movie_status\""))
        assertTrue(body.contains("\"status\":\"watched\""))
        assertTrue(body.contains("\"query\":\"Inception\""))
        assertTrue(body.contains("\"year\":2010"))
        assertTrue(body.contains("\"rating\":5"))
    }
}
