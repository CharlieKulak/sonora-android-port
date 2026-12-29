package org.sonorahq.sonora.model

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.sonorahq.sonora.core.MintAnswer
import org.sonorahq.sonora.core.MintAsk
import org.sonorahq.sonora.core.Sonora

/**
 * Hidden Android WebView driver for YouTube Music proof-of-origin (PO) token minting,
 * answering `sonora.mintAsked()` / `mintWanted()` / `mintScript()` / `mintAnswer()` so
 * protected YouTube Music streams play reliably.
 */
class PoTokenMinter(
    private val context: Context,
    private val core: Sonora,
    private val scope: CoroutineScope,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    private var pageReady = false

    fun start() {
        scope.launch(Dispatchers.IO) {
            while (true) {
                try {
                    core.mintAsked()
                    val ask = core.mintWanted() ?: continue
                    mint(ask)
                } catch (t: Throwable) {
                    Log.w("PoTokenMinter", "Mint loop stopped: ${t.message}")
                    break
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun mint(ask: MintAsk) {
        val script = runCatching { core.mintScript() }.getOrDefault("")
        var loaded = false

        mainHandler.post {
            val wv = webView ?: WebView(context.applicationContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        pageReady = true
                        if (script.isNotBlank()) {
                            view?.evaluateJavascript(script, null)
                        }
                        view?.evaluateJavascript(ask.call, null)
                    }
                }
                webView = this
            }

            if (pageReady) {
                wv.evaluateJavascript(ask.call, null)
            } else {
                wv.loadUrl(ask.url)
            }
            loaded = true
        }

        // Poll cookies for up to 35 seconds until minted or failed
        var notReadyRetries = 0
        val deadline = System.currentTimeMillis() + 35_000L
        while (System.currentTimeMillis() < deadline) {
            delay(400)
            if (!loaded) continue
            val cm = CookieManager.getInstance()
            val cookies = cm.getCookie(ask.url) ?: cm.getCookie("https://www.youtube.com") ?: ""
            if (cookies.isBlank()) continue
            when (core.mintAnswer(ask.binding, cookies)) {
                MintAnswer.MINTED -> {
                    Log.i("PoTokenMinter", "Minted PO token for ${ask.binding}")
                    return
                }
                MintAnswer.NOT_READY -> {
                    if (notReadyRetries < 8) {
                        notReadyRetries++
                        delay(1000)
                        mainHandler.post {
                            webView?.evaluateJavascript(ask.again, null)
                        }
                    } else {
                        closeWebView(failed = true, why = "not ready timeout")
                        return
                    }
                }
                MintAnswer.FAILED -> {
                    closeWebView(failed = true, why = "mint script failed")
                    return
                }
                MintAnswer.WAITING -> {}
            }
        }
        closeWebView(failed = true, why = "mint timed out")
    }

    private fun closeWebView(failed: Boolean, why: String?) {
        pageReady = false
        mainHandler.post {
            webView?.destroy()
            webView = null
        }
        runCatching { core.mintClosed(failed, why) }
    }
}
