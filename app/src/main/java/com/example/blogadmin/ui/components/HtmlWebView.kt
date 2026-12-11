package com.example.blogadmin.ui.components

import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

/**
 * 渲染后端返回的正文 HTML（预览接口或文章详情）。
 *
 * 样式来自 assets/typeset.css（移植自站点），与线上排版一致；
 * 深色模式通过 <html class="dark"> 切换，与站点使用同一套变量。
 */
@Composable
fun HtmlWebView(
    html: String,
    css: String,
    baseUrl: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val page = remember(html, css, baseUrl, dark) { buildPage(html, css, baseUrl, dark) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            WebView(viewContext).apply {
                // 正文 HTML 虽然由自己的后端生成，仍按不可信内容处理：不开脚本、不开本地文件访问
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest,
                    ): Boolean {
                        openExternally(context, request.url.toString())
                        return true
                    }
                }
            }.also { webView = it }
        },
        update = { view ->
            if (view.tag != page) {
                view.tag = page
                view.loadDataWithBaseURL(baseUrl, page, "text/html", "utf-8", null)
            }
        },
    )

    DisposableEffect(Unit) {
        onDispose { webView?.destroy() }
    }
}

private fun buildPage(html: String, css: String, baseUrl: String, dark: Boolean): String = """
    <!doctype html>
    <html class="${if (dark) "dark" else ""}">
    <head>
      <meta charset="utf-8">
      <meta name="viewport" content="width=device-width, initial-scale=1">
      <base href="$baseUrl">
      <style>$css</style>
    </head>
    <body><article class="typeset">$html</article></body>
    </html>
""".trimIndent()
