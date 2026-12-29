package org.sonorahq.sonora.ui.components

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import org.sonorahq.sonora.ui.theme.LocalSonoraPalette

data class WebAuthSpec(
    val title: String,
    val url: String,
    val domain: String,
    val proofCookieNames: List<String>,
    val userAgent: String? = null,
    val injectScript: String? = null,
    val captureCookies: Boolean = true,
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebSignInDialog(
    spec: WebAuthSpec,
    onCaptured: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalSonoraPalette.current
    var progress by remember { mutableFloatStateOf(0f) }
    var currentUrl by remember { mutableStateOf(spec.url) }
    var captured by remember { mutableStateOf(false) }

    fun readProofCookies(): String? {
        val cm = CookieManager.getInstance()
        cm.flush()
        val domainHost = spec.domain.trimStart('.')
        val candidates = listOfNotNull(
            cm.getCookie(currentUrl),
            cm.getCookie(spec.url),
            if (domainHost.isNotBlank()) cm.getCookie("https://$domainHost") else null,
            if (domainHost.isNotBlank()) cm.getCookie("https://www.$domainHost") else null,
        ).filter { it.isNotBlank() }

        val merged = linkedMapOf<String, String>()
        for (raw in candidates) {
            raw.split(";").forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) {
                    val k = part.substring(0, idx).trim()
                    val v = part.substring(idx + 1).trim()
                    if (k.isNotEmpty()) merged[k] = v
                }
            }
        }
        if (merged.isEmpty()) return null
        val hasProof = spec.proofCookieNames.isEmpty() ||
            spec.proofCookieNames.any { proofName -> merged.containsKey(proofName) }
        if (!hasProof) return null
        return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    LaunchedEffect(spec) {
        if (!spec.captureCookies) return@LaunchedEffect
        while (!captured) {
            delay(500)
            val cookies = readProofCookies()
            if (cookies != null && !captured) {
                captured = true
                onCaptured(cookies)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.sidebar)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = palette.foreground,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spec.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.foreground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = currentUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mutedForeground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (spec.captureCookies) {
                        Button(
                            onClick = {
                                val cm = CookieManager.getInstance()
                                cm.flush()
                                val raw = readProofCookies()
                                    ?: cm.getCookie(currentUrl)
                                    ?: cm.getCookie("https://${spec.domain.trimStart('.')}")
                                    ?: ""
                                if (raw.isNotBlank() && !captured) {
                                    captured = true
                                    onCaptured(raw)
                                }
                            },
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Done,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Done", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                if (progress > 0f && progress < 1f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = palette.primary,
                        trackColor = palette.muted,
                    )
                }

                var webViewRef by remember { mutableStateOf<WebView?>(null) }

                DisposableEffect(Unit) {
                    onDispose {
                        webViewRef?.destroy()
                    }
                }

                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { ctx ->
                        val cm = CookieManager.getInstance()
                        if (spec.captureCookies) {
                            cm.removeAllCookies(null)
                            cm.flush()
                        }
                        WebView(ctx).apply {
                            webViewRef = this
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            spec.userAgent?.takeIf { it.isNotBlank() }?.let {
                                settings.userAgentString = it
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress / 100f
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val nextUrl = request?.url?.toString() ?: return false
                                    currentUrl = nextUrl
                                    return false
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (url != null) currentUrl = url
                                    spec.injectScript?.let { js ->
                                        view?.evaluateJavascript(js, null)
                                    }
                                    if (spec.captureCookies && !captured) {
                                        readProofCookies()?.let { cookies ->
                                            captured = true
                                            onCaptured(cookies)
                                        }
                                    }
                                }
                            }
                            loadUrl(spec.url)
                        }
                    },
                )
            }
        }
    }
}
