package com.orismusic.client.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Message
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.music.innertube.YouTube
import com.orismusic.client.settings.AccountSettings
import com.orismusic.client.ui.components.ScreenHeader
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Google sign-in pages and the Google hosts they hop through; anything else opens in the browser.
private val LoginHosts = Regex(
    """(^|\.)(google|youtube|gstatic|googleusercontent|googleapis|googlevideo)\.[a-z.]+$|^g\.co$""",
    RegexOption.IGNORE_CASE,
)

/**
 * Signs the app into a YouTube Music account through Google's own pages in a WebView.
 * When the music.youtube.com cookies carry a login token the cookie, visitor id and sync id
 * are saved and the account name and photo are pulled from the account menu.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginScreen(onBack: () -> Unit, onDone: () -> Unit) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    var finishing by remember { mutableStateOf(false) }
    val captured = remember { mutableStateOf(Pair("", "")) }

    fun finish(cookie: String) {
        if (finishing) return
        finishing = true
        scope.launch {
            delay(400)
            AccountSettings.signIn(cookie, captured.value.first, captured.value.second)
            YouTube.accountInfo()
                .onSuccess { AccountSettings.setProfile(it.name, it.email.orEmpty(), it.thumbnailUrl.orEmpty()) }
            onDone()
        }
    }

    // A pasted cookie is the same sign-in by another road: it ends in finish() with the same
    // stored fields, so there is no second flow and no second place a session can live. The two
    // ids the WebView reads out of the page are inside the cookie itself.
    var pasting by remember { mutableStateOf(false) }
    var pasted by remember { mutableStateOf("") }
    var pasteError by remember { mutableStateOf("") }

    fun cookieValue(raw: String, key: String): String =
        Regex("(?:^|;\\s*)" + Regex.escape(key) + "=([^;]+)").find(raw)?.groupValues?.get(1)?.trim().orEmpty()

    fun usePaste() {
        val raw = pasted.trim()
        val signedIn = raw.contains("SAPISID") || raw.contains("__Secure-3PSID") || raw.contains("LOGIN_INFO")
        if (!signedIn) {
            pasteError = "That does not look like a signed-in cookie: it has no SAPISID, __Secure-3PSID or LOGIN_INFO."
            return
        }
        pasteError = ""
        captured.value = Pair(cookieValue(raw, "VISITOR_INFO1_LIVE"), cookieValue(raw, "DATASYNC_ID").substringBefore("||"))
        finish(raw)
    }

    Column(Modifier.fillMaxSize().stableStatusBarsPadding()) {
        ScreenHeader(
            "Sign in",
            leading = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
        )
        androidx.compose.material3.TextButton(
            onClick = { pasting = !pasting; pasteError = "" },
            modifier = Modifier.padding(start = 8.dp),
        ) { Text(if (pasting) "Use Google sign-in instead" else "Paste a cookie instead") }
        Box(Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val url = request.url ?: return false
                                val host = url.host?.lowercase().orEmpty()
                                val scheme = url.scheme?.lowercase().orEmpty()
                                if (scheme == "http" || scheme == "https") {
                                    if (LoginHosts.containsMatchIn(host)) return false
                                }
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url)) }
                                return true
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                if (url?.contains("youtube.com") == true) {
                                    view.loadUrl("javascript:OrisLogin.visitorData(window.yt && window.yt.config_ ? window.yt.config_.VISITOR_DATA : '')")
                                    view.loadUrl("javascript:OrisLogin.dataSyncId(window.yt && window.yt.config_ ? window.yt.config_.DATASYNC_ID : '')")
                                }
                                val manager = CookieManager.getInstance()
                                val cookie = manager.getCookie("https://music.youtube.com")
                                    ?: url?.let { manager.getCookie(it) }
                                val signedIn = cookie?.contains("SAPISID") == true ||
                                    cookie?.contains("__Secure-3PSID") == true ||
                                    cookie?.contains("LOGIN_INFO") == true
                                if (signedIn && url?.contains("youtube.com") == true && cookie != null) {
                                    finish(cookie)
                                }
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onCreateWindow(
                                view: WebView,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?,
                            ): Boolean {
                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                transport.webView = view
                                resultMsg.sendToTarget()
                                return true
                            }
                        }
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            javaScriptCanOpenWindowsAutomatically = true
                            setSupportMultipleWindows(true)
                            allowFileAccess = false
                            allowContentAccess = false
                            // Google refuses the stock WebView agent on some sign-in steps.
                            val ua = userAgentString ?: WebSettings.getDefaultUserAgent(context)
                            userAgentString = ua.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
                        }
                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun visitorData(value: String?) {
                                    if (!value.isNullOrEmpty()) captured.value = captured.value.copy(first = value)
                                }

                                @JavascriptInterface
                                fun dataSyncId(value: String?) {
                                    if (!value.isNullOrEmpty()) captured.value = captured.value.copy(second = value.substringBefore("||"))
                                }
                            },
                            "OrisLogin",
                        )
                        val cookies = CookieManager.getInstance()
                        cookies.setAcceptCookie(true)
                        cookies.setAcceptThirdPartyCookies(this, true)
                        loadUrl("https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com")
                    }
                },
            )
            if (pasting) {
                Column(
                    Modifier.fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(20.dp),
                ) {
                    Text(
                        "Paste a cookie",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    )
                    Text(
                        "Sign in to music.youtube.com in a browser, copy that site's cookie header and paste it here. " +
                            "It stays on this phone and is used exactly as the sign-in above is.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = pasted,
                        onValueChange = { pasted = it; pasteError = "" },
                        label = { Text("Cookie") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                    )
                    if (pasteError.isNotEmpty()) Text(
                        pasteError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    androidx.compose.material3.Button(
                        onClick = { usePaste() },
                        enabled = pasted.isNotBlank() && !finishing,
                        modifier = Modifier.padding(top = 14.dp),
                    ) { Text("Sign in with this cookie") }
                }
            }
            if (finishing) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    CircularProgressIndicator()
                    Text(
                        "Signing you in...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        }
    }
}
