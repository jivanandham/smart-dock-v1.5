package com.example.net

import com.example.core.DockError
import com.example.core.DockLog
import com.example.core.HttpStatusException
import com.example.core.OfflineException
import com.example.core.requireSuccess
import com.example.data.net.ForceCacheInterceptor
import com.example.data.net.OfflineCacheInterceptor
import com.example.data.net.RetryInterceptor
import com.example.data.net.RetryPolicy
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class DockHttpTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = MockWebServer()
    private val sleeps = mutableListOf<Long>()
    private var online = true

    @Before fun setUp() {
        DockLog.logcatEnabled = false
        server.start()
    }

    @After fun tearDown() = server.shutdown()

    private fun client(cacheHosts: Set<String> = setOf(server.hostName)) = OkHttpClient.Builder()
        .cache(Cache(tmp.newFolder("cache"), 1024 * 1024))
        .readTimeout(2, TimeUnit.SECONDS)
        .addInterceptor(OfflineCacheInterceptor { online })
        .addInterceptor(RetryInterceptor(RetryPolicy(maxRetries = 2, baseDelayMs = 100) { sleeps += it }))
        .addNetworkInterceptor(ForceCacheInterceptor(cacheHosts, 600))
        .build()

    private fun get(c: OkHttpClient, path: String = "/w") =
        c.newCall(Request.Builder().url(server.url(path)).build()).execute()

    @Test fun retriesServerErrorsWithBackoff() {
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(502))
        server.enqueue(MockResponse().setBody("ok"))
        get(client()).use { assertEquals("ok", it.body!!.string()) }
        assertEquals(3, server.requestCount)
        assertEquals(listOf(100L, 200L), sleeps)
    }

    @Test fun givesUpAfterMaxRetries() {
        repeat(3) { server.enqueue(MockResponse().setResponseCode(500)) }
        get(client()).use { assertEquals(500, it.code) }
        assertEquals(3, server.requestCount)
    }

    @Test fun retriesDroppedConnections() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        server.enqueue(MockResponse().setBody("ok"))
        get(client()).use { assertEquals("ok", it.body!!.string()) }
    }

    @Test fun neverRetriesPosts() {
        server.enqueue(MockResponse().setResponseCode(503))
        val req = Request.Builder().url(server.url("/chat")).post("{}".toRequestBody("application/json".toMediaType())).build()
        client().newCall(req).execute().use { assertEquals(503, it.code) }
        assertEquals(1, server.requestCount)
    }

    @Test fun doesNotRetryClientErrors() {
        server.enqueue(MockResponse().setResponseCode(404))
        get(client()).use { assertEquals(404, it.code) }
        assertEquals(1, server.requestCount)
    }

    @Test fun headerlessResponsesAreCachedAndServedOffline() {
        server.enqueue(MockResponse().setBody("sunny"))
        val c = client()
        get(c).use { assertEquals("sunny", it.body!!.string()) }
        online = false
        get(c).use {
            assertEquals("sunny", it.body!!.string())
            assertTrue("expected a cache hit", it.networkResponse == null)
        }
        assertEquals(1, server.requestCount)
    }

    @Test fun offlineCacheMissIsReportedAsOffline() {
        online = false
        val e = runCatching { get(client(), "/never").use { it.requireSuccess() } }.exceptionOrNull()
        assertTrue(e is OfflineException)
        assertEquals(DockError.Offline, DockError.from(e!!))
    }

    @Test fun otherHostsAreNotForceCached() {
        server.enqueue(MockResponse().setBody("one"))
        server.enqueue(MockResponse().setBody("two"))
        val c = client(cacheHosts = setOf("example.org"))
        get(c).use { assertEquals("one", it.body!!.string()) }
        get(c).use { assertEquals("two", it.body!!.string()) }
    }

    @Test fun errorsMapToReadableMessages() {
        assertEquals(DockError.Server(503), DockError.from(HttpStatusException(503)))
        assertEquals(DockError.Rejected(401), DockError.from(HttpStatusException(401)))
        assertEquals(DockError.Offline, DockError.from(UnknownHostException("x")))
        assertEquals(DockError.Timeout, DockError.from(SocketTimeoutException()))
        assertTrue(DockError.Rejected(403).message.contains("refused"))
        assertTrue(DockError.from(IllegalStateException("boom")) is DockError.Unexpected)
    }
}

class DockLogTest {
    @Test fun formatsFieldsAndKeepsRing() {
        DockLog.logcatEnabled = false
        DockLog.clear()
        assertEquals("weather: fetch failed city=Paris code=503 error=IllegalStateException: x",
            DockLog.format("weather", "fetch failed", IllegalStateException("x"), arrayOf("city" to "Paris", "code" to 503)))
        repeat(DockLog.RING_SIZE + 25) { DockLog.i("t", "line $it") }
        val recent = DockLog.recent()
        assertEquals(DockLog.RING_SIZE, recent.size)
        assertTrue(recent.last().endsWith("t: line ${DockLog.RING_SIZE + 24}"))
    }
}
