package io.seatlayer.android

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewOutcomeReceiver
import androidx.webkit.WebViewStartUpConfig
import androidx.webkit.WebViewStartUpResult
import androidx.webkit.WebViewStartupException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject

/**
 * Auditable result of process-wide Android WebView engine startup.
 *
 * The immutable pinned runtime page may be loaded to warm process/cache state,
 * but no picker session is created, and nothing is selected or held.
 */
public data class SeatLayerPickerPrewarmResult(
    public val totalUiThreadMillis: Long?,
    public val maxUiThreadTaskMillis: Long?,
    public val uiThreadBlockingLocationCount: Int,
    public val backgroundBlockingLocationCount: Int,
    public val rendererPageLoaded: Boolean = false,
) {
    public val engineStarted: Boolean get() = true
    public val pickerSessionCreated: Boolean get() = false
}

/**
 * Starts the process-wide Android WebView engine before a picker is likely.
 *
 * Call this from an application-scoped coroutine before constructing a
 * [SeatLayerView] or [SeatLayerPickerMapView]. Concurrent calls share one
 * startup operation. Cancelling a caller stops only that caller's wait because
 * Android WebView startup itself is process-wide and cannot be rolled back.
 *
 * Without a configuration no Activity, WebView, event identity, credentials, or
 * picker session is retained. The temporary credential-free page is destroyed
 * after load while Android's ordinary process and HTTP cache remain warm. With
 * a configuration the page is kept for the next picker, see its `prewarm`.
 */
public object SeatLayerPickerPrewarmer {
    private val lock = Any()
    private var startup: CompletableDeferred<SeatLayerPickerPrewarmResult>? = null
    private val main = Handler(Looper.getMainLooper())

    /** Only the main thread touches it. */
    private var kept: SeatLayerPreparedPage? = null
    private var listens = false

    public suspend fun prewarm(context: Context): SeatLayerPickerPrewarmResult =
        startEngine(context, warmPage = true)

    /**
     * Prepares the picker for the event of [configuration], for example while the
     * buyer reads the event's screen.
     *
     * The page is loaded and kept for the next [SeatLayerPickerMapView] that opens.
     * The event's map comes in advance too, for an event with a public key and with
     * a page that names `page-prepare-v1`. A buyer's own access is never asked for
     * beforehand. The page is let go after five minutes, when Android asks for
     * memory, or with [cancelPrewarm]. Call it again for another event.
     */
    public suspend fun prewarm(
        context: Context,
        configuration: SeatLayerConfiguration,
    ): SeatLayerPickerPrewarmResult {
        val engine = startEngine(context, warmPage = false)
        val cameUp = withContext(Dispatchers.Main) {
            val page = keepPage(context.applicationContext, configuration.pagePreparePayload())
            val greeted = withTimeoutOrNull(PAGE_WARM_TIMEOUT_MILLIS) { page.awaitGreeting() }
            (greeted == true).also { if (!it) letGo(page) }
        }
        return engine.copy(rendererPageLoaded = cameUp)
    }

    /** Lets the page go that [prewarm] keeps for a configuration. */
    public fun cancelPrewarm() {
        main.post { kept?.let(::letGo) }
    }

    /** The page for a picker that opens now, once. */
    internal fun takePage(): SeatLayerPreparedPage? {
        val page = kept ?: return null
        if (!page.canAnswer) {
            letGo(page)
            return null
        }
        kept = null
        main.removeCallbacksAndMessages(page)
        return page
    }

    private fun keepPage(context: Context, event: JsonObject?): SeatLayerPreparedPage {
        val page = kept?.takeIf { it.canAnswer }?.also { it.name(event) } ?: run {
            kept?.let(::letGo)
            listenForMemory(context)
            SeatLayerPreparedPage(context, event).also { fresh ->
                kept = fresh
                fresh.load()
            }
        }
        main.removeCallbacksAndMessages(page)
        main.postAtTime({ letGo(page) }, page, SystemClock.uptimeMillis() + PAGE_KEPT_MILLIS)
        return page
    }

    private fun letGo(page: SeatLayerPreparedPage) {
        if (kept !== page) return
        kept = null
        main.removeCallbacksAndMessages(page)
        page.destroy()
    }

    private fun listenForMemory(context: Context) {
        if (listens) return
        listens = true
        context.registerComponentCallbacks(
            object : ComponentCallbacks2 {
                override fun onTrimMemory(level: Int) {
                    if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) cancelPrewarm()
                }

                override fun onConfigurationChanged(newConfig: Configuration) = Unit

                @Deprecated("Deprecated in Java")
                override fun onLowMemory() = cancelPrewarm()
            },
        )
    }

    private suspend fun startEngine(
        context: Context,
        warmPage: Boolean,
    ): SeatLayerPickerPrewarmResult {
        val applicationContext = context.applicationContext
        val (flight, leader) = synchronized(lock) {
            startup?.let { it to false }
                ?: CompletableDeferred<SeatLayerPickerPrewarmResult>().also {
                    startup = it
                }.let { it to true }
        }
        if (leader) start(applicationContext, flight, warmPage)
        return flight.await()
    }

    internal suspend fun awaitPendingStartup() {
        synchronized(lock) { startup }?.await()
    }

    private fun start(
        context: Context,
        flight: CompletableDeferred<SeatLayerPickerPrewarmResult>,
        warmPage: Boolean,
    ) {
        val executor = Executors.newSingleThreadExecutor { task ->
            Thread(task, "SeatLayer-WebView-Startup").apply { isDaemon = true }
        }
        val config = WebViewStartUpConfig.Builder(executor).build()
        try {
            WebViewCompat.startUpWebView(
                context,
                config,
                object : WebViewOutcomeReceiver<
                    WebViewStartUpResult,
                    WebViewStartupException,
                    > {
                    override fun onResult(result: WebViewStartUpResult) {
                        val engine = SeatLayerPickerPrewarmResult(
                            totalUiThreadMillis = result.totalTimeInUiThreadMillis,
                            maxUiThreadTaskMillis = result.maxTimePerTaskInUiThreadMillis,
                            uiThreadBlockingLocationCount =
                                result.uiThreadBlockingStartUpLocations.orEmpty().size,
                            backgroundBlockingLocationCount =
                                result.nonUiThreadBlockingStartUpLocations.orEmpty().size,
                        )
                        if (warmPage) {
                            warmPinnedRuntimePage(context, engine, flight, executor)
                        } else {
                            flight.complete(engine)
                            executor.shutdown()
                        }
                    }

                    override fun onError(error: WebViewStartupException) {
                        completeFailure(flight, executor, error)
                    }
                },
            )
        } catch (error: Throwable) {
            completeFailure(flight, executor, error)
        }
    }

    private fun warmPinnedRuntimePage(
        context: Context,
        engine: SeatLayerPickerPrewarmResult,
        flight: CompletableDeferred<SeatLayerPickerPrewarmResult>,
        executor: ExecutorService,
    ) {
        Handler(Looper.getMainLooper()).post {
            if (flight.isCompleted) {
                executor.shutdown()
                return@post
            }
            val webView = runCatching { WebView(context) }.getOrElse {
                flight.complete(engine)
                executor.shutdown()
                return@post
            }
            var finished = false
            val handler = Handler(Looper.getMainLooper())
            fun complete(pageLoaded: Boolean) {
                if (finished) return
                finished = true
                handler.removeCallbacksAndMessages(webView)
                webView.stopLoading()
                webView.destroy()
                flight.complete(
                    engine.copy(
                        totalUiThreadMillis = engine.totalUiThreadMillis,
                    ).let { result ->
                        SeatLayerPickerPrewarmResult(
                            totalUiThreadMillis = result.totalUiThreadMillis,
                            maxUiThreadTaskMillis = result.maxUiThreadTaskMillis,
                            uiThreadBlockingLocationCount =
                                result.uiThreadBlockingLocationCount,
                            backgroundBlockingLocationCount =
                                result.backgroundBlockingLocationCount,
                            rendererPageLoaded = pageLoaded,
                        )
                    },
                )
                executor.shutdown()
            }
            hardenPrewarmWebView(webView, ::complete)
            handler.postAtTime(
                { complete(false) },
                webView,
                android.os.SystemClock.uptimeMillis() + PAGE_WARM_TIMEOUT_MILLIS,
            )
            webView.loadUrl(SEATLAYER_MOBILE_PAGE_URL)
        }
    }

    @Suppress("SetJavaScriptEnabled")
    private fun hardenPrewarmWebView(
        webView: WebView,
        complete: (Boolean) -> Unit,
    ) {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean = !isAllowedSeatLayerPage(request.url.toString())

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                if (!isAllowedSeatLayerPage(url)) complete(false)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (isAllowedSeatLayerPage(url)) complete(true)
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (request.isForMainFrame) complete(false)
            }

            override fun onRenderProcessGone(
                view: WebView,
                detail: RenderProcessGoneDetail,
            ): Boolean {
                complete(false)
                return true
            }
        }
    }

    private fun completeFailure(
        flight: CompletableDeferred<SeatLayerPickerPrewarmResult>,
        executor: ExecutorService,
        error: Throwable,
    ) {
        flight.completeExceptionally(
            SeatLayerException.Transport("Android WebView startup failed.", error),
        )
        executor.shutdownNow()
    }

    private const val PAGE_WARM_TIMEOUT_MILLIS: Long = 12_000
    private const val PAGE_KEPT_MILLIS: Long = 300_000
}
