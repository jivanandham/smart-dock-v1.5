package com.example.data.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.core.DockLog
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * The app's one HTTP client. Sharing it shares the connection pool, the thread pool and a
 * 10 MB disk cache. On top of OkHttp it adds:
 *  - retries with exponential backoff for GET requests that fail on the network or with 5xx;
 *  - offline reads: when there's no network, GETs are served from the cache (up to a day old);
 *  - caching for APIs that send no cache headers (Open-Meteo), see [CACHEABLE_HOSTS].
 * Callers that need other timeouts use `DockHttp.client.newBuilder()`, which keeps the pools.
 */
object DockHttp {
    private const val CACHE_BYTES = 10L * 1024 * 1024
    private const val MAX_STALE_OFFLINE_SECONDS = 24 * 60 * 60

    /** Hosts whose GET responses may be cached for [CACHE_SECONDS] even without headers. */
    val CACHEABLE_HOSTS = setOf("api.open-meteo.com", "geocoding-api.open-meteo.com")
    const val CACHE_SECONDS = 10 * 60

    @Volatile private var instance: OkHttpClient? = null
    @Volatile private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    val client: OkHttpClient
        get() = instance ?: synchronized(this) {
            instance ?: build(appContext).also { instance = it }
        }

    fun build(context: Context?, retry: RetryPolicy = RetryPolicy()): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(OfflineCacheInterceptor { context?.let(::isOnline) ?: true })
            .addInterceptor(RetryInterceptor(retry))
            .addNetworkInterceptor(ForceCacheInterceptor(CACHEABLE_HOSTS, CACHE_SECONDS))
        if (context != null) builder.cache(Cache(File(context.cacheDir, "http"), CACHE_BYTES))
        return builder.build()
    }

    fun isOnline(context: Context): Boolean = try {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    } catch (e: SecurityException) {
        DockLog.w("net", "connectivity check not allowed", e)
        true
    }

    internal const val MAX_STALE = MAX_STALE_OFFLINE_SECONDS
}

data class RetryPolicy(
    val maxRetries: Int = 2,
    val baseDelayMs: Long = 400,
    val sleeper: (Long) -> Unit = { Thread.sleep(it) }
)

/** Retries idempotent GETs on IOExceptions and 5xx/429 with 400 ms, 800 ms… backoff. */
class RetryInterceptor(private val policy: RetryPolicy) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.method != "GET") return chain.proceed(request)
        var attempt = 0
        while (true) {
            try {
                val response = chain.proceed(request)
                val retryable = response.code >= 500 || response.code == 429
                if (!retryable || attempt >= policy.maxRetries) return response
                response.close()
                DockLog.d("net", "retrying after HTTP ${response.code}", "host" to request.url.host, "attempt" to attempt + 1)
            } catch (e: IOException) {
                if (attempt >= policy.maxRetries || chain.call().isCanceled()) throw e
                DockLog.d("net", "retrying after ${e.javaClass.simpleName}", "host" to request.url.host, "attempt" to attempt + 1)
            }
            policy.sleeper(policy.baseDelayMs shl attempt)
            attempt++
        }
    }
}

/** When offline, asks the cache for a stale copy instead of failing straight away. */
class OfflineCacheInterceptor(private val online: () -> Boolean) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.method == "GET" && !online()) {
            val offline = request.newBuilder()
                .cacheControl(
                    CacheControl.Builder()
                        .onlyIfCached()
                        .maxStale(DockHttp.MAX_STALE, TimeUnit.SECONDS)
                        .build()
                )
                .build()
            return chain.proceed(offline)
        }
        return chain.proceed(request)
    }
}

/** Makes responses from [hosts] cacheable for [seconds] when the server sent no cache headers. */
class ForceCacheInterceptor(private val hosts: Set<String>, private val seconds: Int) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        val host = chain.request().url.host
        if (chain.request().method != "GET" || host !in hosts || !response.isSuccessful) return response
        if (response.header("Cache-Control") != null && !response.header("Cache-Control")!!.contains("no-cache")) return response
        return response.newBuilder()
            .removeHeader("Pragma")
            .header("Cache-Control", "public, max-age=$seconds")
            .build()
    }
}
