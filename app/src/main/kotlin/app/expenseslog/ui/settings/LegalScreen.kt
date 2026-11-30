package app.expenseslog.ui.settings

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import app.expenseslog.ui.kit.TopBar
import app.expenseslog.ui.theme.K

/**
 * Privacy policy, terms and "delete your data", bundled in the app (assets/legal, the same pages
 * as the hosted site) so they open offline. Links to other sites open in the browser.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LegalScreen(title: String, page: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(K.ground).navigationBarsPadding()) {
        TopBar(title, onBack)
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = false
                    settings.allowFileAccess = false
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val url = request.url
                            if (url.scheme == "file" && url.path?.startsWith("/android_asset/") == true) return false
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url.toString())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            return true
                        }
                    }
                    loadUrl("file:///android_asset/legal/$page")
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
