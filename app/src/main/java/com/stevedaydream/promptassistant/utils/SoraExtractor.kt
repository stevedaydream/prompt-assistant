package com.stevedaydream.promptassistant.utils

import android.annotation.SuppressLint
import android.util.Log
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

object SoraExtractor {
    private const val TAG = "SoraExtractor"

    @SuppressLint("SetJavaScriptEnabled")
    fun startExtraction(
        webView: WebView,
        targetUrl: String,
        proCookieString: String? = null,
        onUrlFound: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        Log.d(TAG, "📍 [啟動] 建立 WebView 準備攔截: $targetUrl")

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)

        if (!proCookieString.isNullOrBlank()) {
            cookieManager.setCookie("https://sora.chatgpt.com", proCookieString)
            cookieManager.flush()
        }

        webView.settings.javaScriptEnabled = true
        // 新增：開啟 DOM Storage 權限，避免 Sora 網頁的 JS 腳本因無法存取 localStorage 而崩潰
        webView.settings.domStorageEnabled = true

        webView.addJavascriptInterface(HtmlInterface { foundUrl ->
            Log.d(TAG, "🔥🔥🔥 從 HTML 成功挖出完整乾淨影片網址: $foundUrl")
            onUrlFound(foundUrl)
        }, "HtmlViewer")

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                Log.d(TAG, "📍 網頁已載入，準備抽離 HTML 原始碼...")
                // 執行 JS 抓取 video 標籤的 src
                view?.evaluateJavascript(
                    "(function() { " +
                            "var video = document.querySelector('video source'); " +
                            "if(video && video.src) { " +
                            "   HtmlViewer.showHTML(video.src); " +
                            "} " +
                            "})();", null
                )
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: android.webkit.WebResourceError?
            ) {
                onError("網頁載入錯誤")
            }
        }

        webView.loadUrl(targetUrl)
    }

    class HtmlInterface(private val onResult: (String) -> Unit) {
        @JavascriptInterface
        fun showHTML(html: String) {
            onResult(html)
        }
    }
}