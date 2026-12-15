package dev.dayatlas.connectors

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.WebMessage
import android.webkit.WebMessagePort
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.dayatlas.BuildConfig

internal class AmapConnection(context: Context, private val event: (JsonObject) -> Unit) {
    enum class State { Missing, Loading, Ready, Failed }
    private val handler = Handler(Looper.getMainLooper())
    private var port: WebMessagePort? = null
    private var epoch = 0
    private var closed = false
    private val key = BuildConfig.AMAP_JS_KEY
    private val proxy = BuildConfig.AMAP_SERVICE_HOST.takeIf {
        val uri = Uri.parse(it)
        uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.encodedUserInfo == null &&
            uri.path?.endsWith("/_AMapService") == true && uri.query == null && uri.fragment == null
    }
    private val code = BuildConfig.AMAP_SECURITY_JS_CODE.takeIf { BuildConfig.AMAP_SERVICE_HOST.isBlank() }
    var state = if (key.isBlank() || (proxy == null && code.isNullOrBlank())) State.Missing else State.Loading
        private set
    private val browser = lazy { WebView(context) }
    val view: WebView get() = browser.value
    var onState: () -> Unit = {}

    @SuppressLint("SetJavaScriptEnabled")
    fun start() {
        if (closed || state == State.Missing || state == State.Ready || (epoch > 0 && state == State.Loading)) return
        port?.close()
        port = null
        val page = ++epoch
        update(State.Loading)
        view.settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (epoch == page && request.isForMainFrame) update(State.Failed)
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (epoch != page || closed || Uri.parse(url) != Uri.parse(ORIGIN) || port != null) return
                val channel = view.createWebMessageChannel()
                port = channel[0]
                channel[0].setWebMessageCallback(object : WebMessagePort.WebMessageCallback() {
                    override fun onMessage(port: WebMessagePort, message: WebMessage) {
                        val json = message.data ?: return
                        if (json.length > 4096 || epoch != page || closed) return
                        val data = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return
                        receive(data)
                    }
                })
                view.postWebMessage(WebMessage("day-atlas-map", arrayOf(channel[1])), Uri.parse(ORIGIN))
            }
        }
        val config = JsonObject().apply {
            addProperty("key", key)
            addProperty("center", "121.484,31.233")
            if (proxy != null) addProperty("proxy", proxy) else addProperty("code", code)
        }
        val safeConfig = TripJson.gson.toJson(config).replace("<", "\\u003c")
        val script = view.context.assets.open("amap.js").bufferedReader().use { it.readText() }
        view.loadDataWithBaseURL(ORIGIN, """
            <!doctype html><html><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <style>html,body,#map{width:100%;height:100%;margin:0;overflow:hidden}body{background:#f5f5f7}
            .pin{width:44px;height:44px;display:grid;place-items:center;border-radius:50%}
            .pin i{width:16px;height:16px;border:2px solid white;border-radius:50%;background:var(--pin);display:grid;place-items:center}
            .pin i::after{content:"";width:4px;height:4px;border-radius:50%;background:white}
            .pin.active i{outline:4px solid #0066cc66}.pin:focus-visible{outline:2px solid #0071e3}</style>
            </head><body><div id="map"></div><script>const atlasConfig = $safeConfig;</script><script>$script</script></body></html>
        """.trimIndent(), "text/html", "UTF-8", null)
        handler.postDelayed({ if (epoch == page && state == State.Loading) update(State.Failed) }, 20_000)
    }

    fun send(method: String, body: com.google.gson.JsonElement) {
        if (state == State.Ready) view.evaluateJavascript("window.atlas.$method(${TripJson.gson.toJson(body)})", null)
    }

    fun close() {
        closed = true
        port?.close()
        port = null
        handler.removeCallbacksAndMessages(null)
        if (browser.isInitialized()) {
            (view.parent as? android.view.ViewGroup)?.removeView(view)
            view.destroy()
        }
    }

    private fun receive(data: JsonObject) {
        when (data.get("event")?.takeIf { it.isJsonPrimitive }?.asString) {
            "ready" -> if (state == State.Loading) update(State.Ready)
            "failed" -> update(State.Failed)
            "tap" -> if (state == State.Ready) event(data)

        }
    }

    private fun update(next: State) {
        state = next
        onState()
    }

    companion object { private const val ORIGIN = "https://appassets.androidplatform.net/" }
}
