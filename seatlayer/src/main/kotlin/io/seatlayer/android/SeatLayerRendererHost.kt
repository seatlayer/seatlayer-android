package io.seatlayer.android

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.net.URI
import kotlinx.serialization.json.JsonPrimitive

/**
 * One hardened renderer host shared by the raw map, the picker, the Season and
 * the run. Each host loads one page, which must be one of the pinned hosted
 * pages. Without a [parent] the page is prepared for a place that is not there
 * yet, see [moveInto].
 */
internal class SeatLayerRendererHost(
    context: Context,
    parent: ViewGroup?,
    private val requireHostedAdapter: Boolean,
    private val onMessage: (String) -> Unit,
    private val onTransportFailure: (message: String, cause: Throwable?) -> Unit,
    private val pageUrl: String = SEATLAYER_MOBILE_PAGE_URL,
    private val onPageLost: () -> Unit = {
        onTransportFailure("The Android WebView renderer exited.", null)
    },
) : BridgeChannel {
    init {
        require(isAllowedSeatLayerPage(pageUrl)) { "not a pinned SeatLayer page" }
    }

    private val webView = WebView(context)
    private val main = Handler(Looper.getMainLooper())
    private var destroyed = false

    /** The renderer exited or the host was torn down: load a new host. */
    val isDestroyed: Boolean
        get() = destroyed

    private val supportsMessageListener = WebViewFeature.isFeatureSupported(
        WebViewFeature.WEB_MESSAGE_LISTENER,
    )
    private val supportsDocumentStart = WebViewFeature.isFeatureSupported(
        WebViewFeature.DOCUMENT_START_SCRIPT,
    )

    val isSupported: Boolean
        get() = supportsMessageListener && (!requireHostedAdapter || supportsDocumentStart)

    init {
        parent?.let(::show)
        hardenWebView()
        if (supportsMessageListener) installMessageListener()
        if (supportsDocumentStart) installHostedAdapter()
    }

    private fun show(parent: ViewGroup) {
        parent.addView(
            webView,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    /**
     * Puts a page that was prepared without a place into [parent].
     *
     * It gets its size at once and not with the next layout: a page that is
     * ready to draw would frame the map in no room, and once more in the right one.
     */
    fun moveInto(parent: ViewGroup) {
        show(parent)
        if (parent.width <= 0 || parent.height <= 0) return
        webView.measure(
            View.MeasureSpec.makeMeasureSpec(parent.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(parent.height, View.MeasureSpec.EXACTLY),
        )
        webView.layout(0, 0, parent.width, parent.height)
    }

    private fun WebView.leaveParent() {
        (parent as? ViewGroup)?.removeView(this)
    }

    @Suppress("SetJavaScriptEnabled")
    private fun hardenWebView() {
        webView.setBackgroundColor(Color.TRANSPARENT)
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
        webView.overScrollMode = WebView.OVER_SCROLL_NEVER
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            builtInZoomControls = false
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = true
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean = request.url.toString() != pageUrl

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                if (!destroyed && url != pageUrl) {
                    view.stopLoading()
                    onTransportFailure("Blocked unexpected SeatLayer navigation.", null)
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (request.isForMainFrame) {
                    onTransportFailure(
                        "SeatLayer page load failed: ${error.description}",
                        pageLoadCause(error.errorCode, error.description?.toString()),
                    )
                }
            }

            override fun onRenderProcessGone(
                view: WebView,
                detail: RenderProcessGoneDetail,
            ): Boolean {
                val answers = !destroyed
                destroyed = true
                view.leaveParent()
                view.destroy()
                if (answers) onPageLost()
                return true
            }
        }
    }

    @SuppressLint("RequiresFeature")
    private fun installMessageListener() {
        WebViewCompat.addWebMessageListener(
            webView,
            BRIDGE_OBJECT,
            setOf(SEATLAYER_MOBILE_ORIGIN),
        ) { _, message, sourceOrigin, isMainFrame, _ ->
            if (
                isMainFrame &&
                isAllowedSeatLayerOrigin(sourceOrigin.toString())
            ) {
                message.data?.let(onMessage)
            }
        }
    }

    @SuppressLint("RequiresFeature")
    private fun installHostedAdapter() {
        WebViewCompat.addDocumentStartJavaScript(
            webView,
            HOSTED_BRIDGE_ADAPTER,
            setOf(SEATLAYER_MOBILE_ORIGIN),
        )
    }

    fun load() {
        check(!destroyed) { "SeatLayer renderer host was destroyed" }
        webView.loadUrl(pageUrl)
    }

    override fun send(envelope: Envelope) {
        if (destroyed) throw SeatLayerException.Destroyed()
        val wireLiteral = JsonPrimitive(envelope.encode()).toString()
        // Not `webView.post`: a view without a place keeps its work until it has one.
        main.post {
            if (!destroyed) {
                webView.evaluateJavascript(
                    "window.__slBridge&&window.__slBridge.recv($wireLiteral);",
                    null,
                )
            }
        }
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        webView.stopLoading()
        webView.loadUrl("about:blank")
        webView.clearHistory()
        webView.leaveParent()
        webView.destroy()
    }

    private companion object {
        const val BRIDGE_OBJECT = "seatlayerAndroid"
        val HOSTED_BRIDGE_ADAPTER: String = """
            (() => {
              if (window.SeatLayerNative &&
                  typeof window.SeatLayerNative.post === "function") return;
              Object.defineProperty(window, "SeatLayerNative", {
                configurable: true,
                value: {
                  post(value) {
                    const transport = window.seatlayerAndroid;
                    if (!transport || typeof transport.postMessage !== "function") {
                      throw new Error("SeatLayer Android bridge unavailable");
                    }
                    transport.postMessage(String(value));
                  }
                }
              });
            })();
        """.trimIndent()
    }
}

/**
 * The hosted pages a renderer may load, each an exact immutable versioned
 * document: the picker's, the Season's and the run's. A host's main frame
 * stays on the one page it loaded.
 */
internal val SEATLAYER_HOSTED_PAGE_URLS: Set<String> = setOf(
    SEATLAYER_MOBILE_PAGE_URL,
    SEATLAYER_SEASON_PAGE_URL,
    SEATLAYER_RUN_PAGE_URL,
)

/** Exact match against [SEATLAYER_HOSTED_PAGE_URLS]: no prefix, query or fragment. */
internal fun isAllowedSeatLayerPage(rawUrl: String?): Boolean =
    rawUrl != null && rawUrl in SEATLAYER_HOSTED_PAGE_URLS

/** Accepts equivalent omitted and explicit HTTPS default ports, nothing else. */
internal fun isAllowedSeatLayerOrigin(rawOrigin: String): Boolean = runCatching {
    val expected = URI(SEATLAYER_MOBILE_ORIGIN)
    val actual = URI(rawOrigin)
    val actualPort = if (actual.port == -1) 443 else actual.port
    val expectedPort = if (expected.port == -1) 443 else expected.port
    actual.scheme.equals(expected.scheme, ignoreCase = true) &&
        actual.host.equals(expected.host, ignoreCase = true) &&
        actualPort == expectedPort &&
        actual.rawUserInfo == null &&
        actual.rawPath.orEmpty().isEmpty() &&
        actual.rawQuery == null &&
        actual.rawFragment == null
}.getOrDefault(false)
