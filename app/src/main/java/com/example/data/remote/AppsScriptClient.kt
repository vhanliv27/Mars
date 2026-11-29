package com.example.data.remote

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed class BridgeStatus {
    data object Idle : BridgeStatus()
    data object Connecting : BridgeStatus()
    data object Ready : BridgeStatus()
    data class Error(val message: String) : BridgeStatus()
}

data class LoginResult(
    val ok: Boolean,
    val token: String = "",
    val message: String = ""
)

/**
 * Connects natively to Google Apps Script Web Apps (both HtmlService `google.script.run`
 * via an instrumented headless WebView bridge AND ContentService REST JSON endpoints).
 */
class AppsScriptClient(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val initMutex = Mutex()
    private var webView: WebView? = null
    private var loadedUrl: String = ""
    private var bridgeReadyDeferred = CompletableDeferred<Boolean>()
    private val pendingCalls = ConcurrentHashMap<String, CompletableDeferred<Result<String>>>()

    private val _bridgeStatus = MutableStateFlow<BridgeStatus>(BridgeStatus.Idle)
    val bridgeStatus: StateFlow<BridgeStatus> = _bridgeStatus.asStateFlow()

    private val bridgeJsEscaped = buildString {
        append("\\x3cscript\\x3e")
        append("(function(){")
        append("if(window.__marsAndroidBridge)return;")
        append("window.__marsAndroidBridge=true;")
        append("var notify=function(){")
        append("if(window.google&&google.script&&google.script.run&&window.AndroidBridge){")
        append("window.AndroidBridge.onBridgeReady();return true;")
        append("}return false;};")
        append("if(!notify()){var t=setInterval(function(){if(notify())clearInterval(t);},200);}")
        append("window.addEventListener('message',function(ev){")
        append("try{var d=typeof ev.data==='string'?JSON.parse(ev.data):ev.data;")
        append("if(!d||!d.__marsRpc)return;")
        append("var cid=d.callId;")
        append("var runner=google.script.run")
        append(".withSuccessHandler(function(r){AndroidBridge.onRpcSuccess(cid,JSON.stringify(r===undefined?null:r));})")
        append(".withFailureHandler(function(e){AndroidBridge.onRpcError(cid,String((e&&e.message)||e||'Unknown error'));});")
        append("if(d.mode==='raw'){runner[d.fn].apply(runner,d.args||[]);}")
        append("else{runner.api(d.token,d.fn,d.args||[]);}")
        append("}catch(err){if(window.AndroidBridge&&d&&d.callId){AndroidBridge.onRpcError(d.callId,String(err));}}")
        append("});")
        append("})();")
        append("\\x3c\\\\\\/script\\x3e")
    }

    private inner class JsBridge {
        @JavascriptInterface
        fun onBridgeReady() {
            if (!bridgeReadyDeferred.isCompleted) {
                bridgeReadyDeferred.complete(true)
            }
            _bridgeStatus.value = BridgeStatus.Ready
        }

        @JavascriptInterface
        fun onRpcSuccess(callId: String, jsonResult: String) {
            pendingCalls.remove(callId)?.complete(Result.success(jsonResult))
        }

        @JavascriptInterface
        fun onRpcError(callId: String, errorMessage: String) {
            pendingCalls.remove(callId)?.complete(Result.failure(IllegalStateException(errorMessage)))
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun ensureBridgeReady(execUrl: String): Boolean = initMutex.withLock {
        if (webView != null && loadedUrl == execUrl && bridgeReadyDeferred.isCompleted) {
            val ok = runCatching { bridgeReadyDeferred.await() }.getOrDefault(false)
            if (ok) return@withLock true
        }

        _bridgeStatus.value = BridgeStatus.Connecting
        bridgeReadyDeferred = CompletableDeferred()
        loadedUrl = execUrl

        withContext(Dispatchers.Main) {
            webView?.destroy()
            val wv = WebView(context.applicationContext)
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)

            wv.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = false
                allowContentAccess = false
            }

            wv.addJavascriptInterface(JsBridge(), "AndroidBridge")
            wv.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val reqUrl = request?.url?.toString() ?: return null
                    if (reqUrl.startsWith(execUrl.substringBefore("?"))) {
                        return fetchAndInstrumentExecHtml(reqUrl)
                    }
                    return null
                }

                override fun onReceivedError(
                    view: WebView?,
                    errorCode: Int,
                    description: String?,
                    failingUrl: String?
                ) {
                    if (failingUrl == execUrl && !bridgeReadyDeferred.isCompleted) {
                        _bridgeStatus.value = BridgeStatus.Error(description ?: "Gagal memuat Apps Script")
                        bridgeReadyDeferred.complete(false)
                    }
                }
            }
            webView = wv
            wv.loadUrl(execUrl)
        }

        val ready = withTimeoutOrNull(25_000L) { bridgeReadyDeferred.await() } ?: false
        if (!ready) {
            _bridgeStatus.value = BridgeStatus.Error("Timeout menghubungkan Apps Script Bridge")
        }
        return@withLock ready
    }

    private fun fetchAndInstrumentExecHtml(url: String): WebResourceResponse? {
        return runCatching {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val contentType = resp.header("Content-Type") ?: "text/html"
                if (!contentType.contains("html", ignoreCase = true)) {
                    return null
                }

                // Inject our bridge listener inside goog.script.init userHtml before </body>
                val instrumented = when {
                    body.contains("\\x3c\\\\\\/body\\x3e") ->
                        body.replace("\\x3c\\\\\\/body\\x3e", "$bridgeJsEscaped\\x3c\\\\\\/body\\x3e")
                    body.contains("</body>") ->
                        body.replace(
                            "</body>",
                            """<script>(function(){if(window.__marsAndroidBridge)return;window.__marsAndroidBridge=true;var n=function(){if(window.google&&google.script&&google.script.run&&window.AndroidBridge){AndroidBridge.onBridgeReady();return true;}return false;};if(!n()){var t=setInterval(function(){if(n())clearInterval(t);},200);}window.addEventListener('message',function(ev){try{var d=typeof ev.data==='string'?JSON.parse(ev.data):ev.data;if(!d||!d.__marsRpc)return;var cid=d.callId;var r=google.script.run.withSuccessHandler(function(x){AndroidBridge.onRpcSuccess(cid,JSON.stringify(x===undefined?null:x));}).withFailureHandler(function(e){AndroidBridge.onRpcError(cid,String((e&&e.message)||e||'Unknown'));});if(d.mode==='raw'){r[d.fn].apply(r,d.args||[]);}else{r.api(d.token,d.fn,d.args||[]);}}catch(err){if(window.AndroidBridge&&d&&d.callId)AndroidBridge.onRpcError(d.callId,String(err));}});})();</script></body>"""
                        )
                    else -> body
                }

                WebResourceResponse(
                    "text/html",
                    "utf-8",
                    ByteArrayInputStream(instrumented.toByteArray(Charsets.UTF_8))
                )
            }
        }.getOrNull()
    }

    private suspend fun invokeBridge(
        execUrl: String,
        mode: String,
        token: String,
        fn: String,
        args: List<Any?> = emptyList(),
        timeoutMs: Long = 35_000L
    ): Result<String> {
        val ready = ensureBridgeReady(execUrl)
        if (!ready) {
            return Result.failure(IllegalStateException("Koneksi Apps Script belum siap"))
        }

        val callId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<Result<String>>()
        pendingCalls[callId] = deferred

        val payload = JSONObject().apply {
            put("__marsRpc", true)
            put("callId", callId)
            put("mode", mode)
            put("token", token)
            put("fn", fn)
            put("args", JSONArray(args))
        }.toString()

        val escapedPayload = JSONObject.quote(payload)
        val dispatchJs = """
            (function(){
                var iframes = document.querySelectorAll('iframe');
                for (var i = 0; i < iframes.length; i++) {
                    try { iframes[i].contentWindow.postMessage($escapedPayload, '*'); } catch(e){}
                }
                try { window.postMessage($escapedPayload, '*'); } catch(e){}
            })();
        """.trimIndent()

        mainHandler.post {
            webView?.evaluateJavascript(dispatchJs, null)
        }

        val result = withTimeoutOrNull(timeoutMs) { deferred.await() }
        pendingCalls.remove(callId)
        return result ?: Result.failure(IllegalStateException("Permintaan ke server timeout ($fn)"))
    }

    suspend fun login(execUrl: String, username: String, password: String): LoginResult {
        val res = invokeBridge(execUrl, "raw", "", "login", listOf(username, password))
        return res.fold(
            onSuccess = { jsonStr ->
                runCatching {
                    val obj = JSONObject(jsonStr)
                    LoginResult(
                        ok = obj.optBoolean("ok", false),
                        token = obj.optString("token", ""),
                        message = obj.optString("msg", if (obj.optBoolean("ok")) "Berhasil masuk" else "Login ditolak")
                    )
                }.getOrElse {
                    LoginResult(false, message = "Respon login tidak valid")
                }
            },
            onFailure = { err ->
                LoginResult(false, message = err.message ?: "Gagal menghubungi server")
            }
        )
    }

    suspend fun checkSession(execUrl: String, token: String): Boolean {
        if (token.isBlank()) return false
        val res = invokeBridge(execUrl, "raw", "", "cekSesi", listOf(token), timeoutMs = 15_000L)
        return res.getOrNull()?.trim() == "true"
    }

    suspend fun logout(execUrl: String, token: String) {
        if (token.isBlank()) return
        invokeBridge(execUrl, "raw", "", "keluar", listOf(token), timeoutMs = 10_000L)
    }

    suspend fun callApi(
        execUrl: String,
        token: String,
        fn: String,
        args: List<Any?> = emptyList(),
        timeoutMs: Long = 45_000L
    ): Result<JSONObject> {
        val res = invokeBridge(execUrl, "api", token, fn, args, timeoutMs)
        return res.mapCatching { str ->
            if (str == "null" || str.isBlank()) {
                JSONObject()
            } else {
                JSONObject(str)
            }
        }
    }

    /**
     * Direct HTTP GET/POST helper for custom ContentService JSON Apps Script endpoints
     * or background hash probing without needing a WebView UI loop.
     */
    suspend fun fetchDirectJson(url: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string() ?: ""
                val contentType = resp.header("Content-Type") ?: ""
                if (contentType.contains("json", ignoreCase = true) || body.trimStart().startsWith("{") || body.trimStart().startsWith("[")) {
                    body
                } else {
                    error("HTML_WEBAPP")
                }
            }
        }
    }

    suspend fun postDirectJson(url: String, jsonBody: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val reqBody = jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder().url(url).post(reqBody).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string() ?: "{}"
            }
        }
    }

    /**
     * Quick lightweight HTTP probe to check if the Apps Script deployment itself
     * is reachable and check the embedded version/timestamp metadata.
     */
    suspend fun pingExecDeployment(url: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string() ?: ""
                val versionMatch = Regex("MARS_VER='([^']+)'").find(body)?.groupValues?.getOrNull(1)
                versionMatch ?: "ONLINE"
            }
        }
    }
}
