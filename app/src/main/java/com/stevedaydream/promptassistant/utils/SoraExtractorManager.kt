package com.stevedaydream.promptassistant.utils

import android.annotation.SuppressLint
import android.content.Context
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.stevedaydream.promptassistant.data.SettingsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

// 1. 新增 Processing 狀態
sealed class ExtractionState {
    object Idle : ExtractionState()
    object Extracting : ExtractionState()
    data class Downloading(val url: String) : ExtractionState()
    object Processing : ExtractionState() // 新增：後製處理中
    data class Success(val filePath: String) : ExtractionState()
    data class Error(val message: String) : ExtractionState()
}

class SoraExtractorManager(private val context: Context) {
    private val _extractionState = MutableStateFlow<ExtractionState>(ExtractionState.Idle)
    val extractionState: StateFlow<ExtractionState> = _extractionState.asStateFlow()

    private var hiddenWebView: WebView? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Main + Job())
    private var timeoutJob: Job? = null
    private var jsPollingHandler: Handler? = null
    private val settingsManager = SettingsManager(context)

    @SuppressLint("SetJavaScriptEnabled")
    fun startExtraction(url: String) {
        if (!url.contains("http")) {
            _extractionState.value = ExtractionState.Error("請輸入有效的網址")
            return
        }

        _extractionState.value = ExtractionState.Extracting
        Log.d("SoraExtractor", "📍 [啟動] 建立 WebView 以突破 403 防火牆: $url")

        timeoutJob?.cancel()
        timeoutJob = coroutineScope.launch {
            delay(15000)
            if (_extractionState.value is ExtractionState.Extracting) {
                _extractionState.value = ExtractionState.Error("解析超時 (15s)！防火牆可能要求驗證碼，或找不到影片資源")
                cleanupWebView()
            }
        }

        Handler(Looper.getMainLooper()).post {
            hiddenWebView = WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                        val requestUrl = request?.url.toString()
                        if (requestUrl.contains("videos.openai.com") || (requestUrl.contains(".mp4") && !requestUrl.contains(".webp"))) {
                            if (_extractionState.value is ExtractionState.Extracting) {
                                Log.d("SoraExtractor", "🔥🔥🔥 從封包直接攔截到網址: $requestUrl")
                                triggerDownload(requestUrl)
                            }
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        Log.d("SoraExtractor", "📍 網頁已載入，準備抽離 HTML 原始碼...")
                        extractHtmlAndParse(view)
                    }
                }
                loadUrl(url)
            }
        }
    }

    private fun extractHtmlAndParse(view: WebView?) {
        view?.evaluateJavascript("(function() { return document.documentElement.outerHTML; })();") { htmlResult ->
            if (_extractionState.value !is ExtractionState.Extracting) return@evaluateJavascript

            val rawHtml = htmlResult ?: ""
            val decodedHtml = rawHtml
                .replace("\\u002F", "/", ignoreCase = true)
                .replace("\\u0026", "&", ignoreCase = true)
                .replace("\\u003D", "=", ignoreCase = true)
                .replace("\\u003F", "?", ignoreCase = true)
                .replace("\\/", "/")
                .replace("\\\"", "\"")
                .replace("&amp;", "&")

            val regexA = Regex("""https://videos\.openai\.com/[^"'\s<>]+""")
            val regexB = Regex("""https://files\.oaiusercontent\.com/[^"'\s<>]+""")

            val allMatches = regexA.findAll(decodedHtml).map { it.value }.toList() +
                    regexB.findAll(decodedHtml).map { it.value }.toList()

            val match = allMatches.firstOrNull { url ->
                !url.contains("thumbnail", ignoreCase = true) &&
                        !url.contains("poster", ignoreCase = true) &&
                        !url.contains("image", ignoreCase = true) &&
                        !url.endsWith(".webp", ignoreCase = true) &&
                        !url.endsWith(".jpg", ignoreCase = true)
            }

            if (match != null) {
                val cleanUrl = match.replace("\\", "").replace("&amp;", "&")
                Log.d("SoraExtractor", "🔥🔥🔥 從 HTML 成功挖出完整乾淨影片網址: $cleanUrl")
                triggerDownload(cleanUrl)
            } else {
                Log.d("SoraExtractor", "⚠️ HTML 內找不到影片目標，可能是動態渲染較慢，1秒後重試...")
                jsPollingHandler = Handler(Looper.getMainLooper())
                jsPollingHandler?.postDelayed({
                    if (_extractionState.value is ExtractionState.Extracting) {
                        extractHtmlAndParse(view)
                    }
                }, 1000)
            }
        }
    }

    private fun triggerDownload(videoUrl: String) {
        timeoutJob?.cancel()
        jsPollingHandler?.removeCallbacksAndMessages(null)
        if (_extractionState.value is ExtractionState.Extracting) {
            _extractionState.value = ExtractionState.Downloading(videoUrl)
            // 改呼叫自訂的下載邏輯
            downloadAndProcessVideo(videoUrl)
            cleanupWebView()
        }
    }

    private fun cleanupWebView() {
        Handler(Looper.getMainLooper()).post {
            jsPollingHandler?.removeCallbacksAndMessages(null)
            hiddenWebView?.stopLoading()
            hiddenWebView?.destroy()
            hiddenWebView = null
        }
    }

    // 2. 修改下載方式，並銜接 VideoProcessor
    // 2. 修改下載方式，先存入內部暫存區以利 FFmpeg 處理
    private fun downloadAndProcessVideo(urlStr: String) {
        thread {
            try {
                val url = URL(urlStr)
                val connection = url.openConnection() as HttpURLConnection
                connection.connect()

                // 【關鍵修正】：先下載到 App 專屬的內部暫存區
                val rawTempFile = File(context.cacheDir, "Sora_Raw_Temp.mp4")

                val inputStream = connection.inputStream
                val outputStream = FileOutputStream(rawTempFile)
                val buffer = ByteArray(4096)
                var bytesRead: Int

                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    outputStream.write(buffer, 0, bytesRead)
                }

                outputStream.close()
                inputStream.close()

                // 3. 下載完成，進入後製階段
                processVideo(rawTempFile.absolutePath)

            } catch (e: Exception) {
                Log.e("SoraExtractor", "下載失敗", e)
                _extractionState.value = ExtractionState.Error("下載失敗: ${e.message}")
            }
        }
    }

    // 4. 在內部暫存區執行 FFmpeg，成功後再搬移到 Movies 資料夾
    private fun processVideo(downloadedFilePath: String) {
        _extractionState.value = ExtractionState.Processing

        coroutineScope.launch {
            // 從 DataStore 讀取最新設定
            val top = settingsManager.cropTop.first()
            val bottom = settingsManager.cropBottom.first()
            val mWidth = settingsManager.mosaicWidth.first()
            val mHeight = settingsManager.mosaicHeight.first()

            // 暫存的輸出路徑（還在 cache 中）
            val processedTempPath = downloadedFilePath.replace(".mp4", "_processed.mp4")

            VideoProcessor.cropAndBlurEdges(
                inputPath = downloadedFilePath,
                outputPath = processedTempPath,
                cropTop = top,
                cropBottom = bottom,
                blurWidth = mWidth,
                blurHeight = mHeight,
                onSuccess = { _ ->
                    try {
                        // 【關鍵修正】：處理成功後，將檔案搬移到公開的 Movies/MyVideoFactory 資料夾
                        val moviesDir = File(
                            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                            "MyVideoFactory"
                        )
                        if (!moviesDir.exists()) moviesDir.mkdirs()

                        // 建立最終檔名（加上時間戳記避免重複）
                        val finalFileName = "Sora_Processed_${System.currentTimeMillis()}.mp4"
                        val finalFile = File(moviesDir, finalFileName)

                        // 執行複製動作
                        File(processedTempPath).copyTo(finalFile, overwrite = true)

                        // 清理 App 內部暫存檔，釋放空間
                        File(downloadedFilePath).delete()
                        File(processedTempPath).delete()

                        Log.d("SoraExtractor", "✅ 影片搬移成功，最終位置: ${finalFile.absolutePath}")
                        _extractionState.value = ExtractionState.Success(finalFile.absolutePath)
                    } catch (e: Exception) {
                        Log.e("SoraExtractor", "搬移檔案失敗", e)
                        _extractionState.value = ExtractionState.Error("檔案儲存失敗: ${e.message}")
                    }
                },
                onError = { errorMsg ->
                    _extractionState.value = ExtractionState.Error("後製失敗: $errorMsg")
                }
            )
        }
    }

    fun reset() {
        _extractionState.value = ExtractionState.Idle
    }
}