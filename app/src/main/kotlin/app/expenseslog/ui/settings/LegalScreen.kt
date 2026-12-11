package app.expenseslog.ui.settings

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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.expenseslog.R
import app.expenseslog.ui.canvas.CanvasSized
import app.expenseslog.ui.l2.L2Header

private val titles = mapOf("privacy.html" to "Privacy policy", "terms.html" to "Terms of use", "delete-data.html" to "Delete your data")

/** The app's look for the bundled pages (F13): no web header, tabs or footer, white ground, Geist, grey short version. */
private fun appStyle(font: String) = """<style>
@font-face{font-family:Geist;src:url(data:font/ttf;base64,$font);font-weight:100 900}
*{box-sizing:border-box;-webkit-tap-highlight-color:rgba(20,23,28,.06)}
body{margin:0;background:#fff;color:#14171C;font:400 16px/1.55 Geist,sans-serif;overflow-wrap:break-word}
header,footer,h1{display:none}
main{padding:4px 22px 40px}
.meta{font-size:14px;color:#6B7280;margin:0 0 18px}
h2{font-size:18px;font-weight:600;letter-spacing:-.02em;line-height:1.3;margin:30px 0 8px}
h3{font-size:16px;font-weight:600;margin:20px 0 4px}
p{margin:0 0 10px}p,li,td{color:#5A6271}
b,strong{font-weight:600;color:#14171C}
ul,ol{padding-left:20px;margin:0 0 10px}li{margin:6px 0}li::marker{color:#8E95A2}
.summary{background:#F1F2F4;border-radius:24px;padding:20px;margin:0 0 8px}
.summary h2{margin-top:0}.summary ul{margin:0}
a{color:#14171C;font-weight:500;text-decoration-color:#C5CAD3;text-underline-offset:3px}
.toc{list-style:decimal;margin-top:22px}.toc a{text-decoration:none}
code,pre{font-family:inherit;font-size:inherit}
table{width:100%;border-collapse:collapse;font-size:15px;margin:8px 0 14px}
th,td{text-align:left;vertical-align:top;padding:11px 10px 11px 0;border-bottom:1px solid #ECEEF2}
th{font-weight:600;font-size:13px;color:#6B7280}
.pill,mark.todo{background:none;color:inherit;font-weight:600}
</style>"""

private fun legalHtml(ctx: android.content.Context, page: String): String {
    val html = ctx.assets.open("legal/$page").bufferedReader().use { it.readText() }
    val font = ctx.resources.openRawResource(R.font.geist_variable).use { android.util.Base64.encodeToString(it.readBytes(), android.util.Base64.NO_WRAP) }
    val style = appStyle(font)
    return Regex("<style>.*?</style>", RegexOption.DOT_MATCHES_ALL).replace(html) { style }
}

/**
 * Privacy policy, terms and "delete your data", bundled in the app (assets/legal, the same words as the
 * hosted site) so they open offline, dressed as app pages. A link to another of the three opens it here;
 * links to other sites open in the browser.
 */
@Composable
fun LegalScreen(page: String, onBack: () -> Unit) {
    // Each entry is a page, with "#section" when a link named one.
    val stack = remember { mutableStateListOf(page) }
    val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) else onBack() }
    androidx.activity.compose.BackHandler(stack.size > 1) { back() }
    val at = stack.last()
    val file = at.substringBefore('#')
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 14.dp)) { CanvasSized { L2Header(titles[file] ?: "", null, close = false, onBack = back) } }
        key(stack.size, at) { AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = false
                    settings.allowFileAccess = false
                    overScrollMode = android.view.View.OVER_SCROLL_NEVER
                    setBackgroundColor(android.graphics.Color.WHITE)
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val url = request.url
                            val to = url.lastPathSegment
                            if (url.scheme == "file") {
                                if (to == file) return false
                                if (to in titles) stack.add(to + (url.fragment?.let { "#$it" } ?: ""))
                                return true
                            }
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url.toString())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            return true
                        }
                    }
                    loadDataWithBaseURL("file:///android_asset/legal/$at", legalHtml(ctx, file), "text/html", "utf-8", null)
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) }
    }
}
