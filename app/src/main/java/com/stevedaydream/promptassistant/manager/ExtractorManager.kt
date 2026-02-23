package com.stevedaydream.promptassistant.manager

import android.content.Context
import android.os.Environment
import android.util.Log
import android.webkit.WebView
import com.stevedaydream.promptassistant.model.ExtractionState
import com.stevedaydream.promptassistant.utils.SoraExtractor
import com.stevedaydream.promptassistant.utils.VideoProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class ExtractorManager(private val context: Context, private val webView: WebView) {

    private val _extractionState = MutableStateFlow<ExtractionState>(ExtractionState.Idle)
    val extractionState: StateFlow<ExtractionState> = _extractionState

    fun startExtraction(soraUrl: String) {
        _extractionState.value = ExtractionState.Extracting
        SoraExtractor.startExtraction(
            webView = webView,
            targetUrl = soraUrl,
            onUrlFound = { rawMp4Url ->
                downloadVideo(rawMp4Url)
            },
            onError = { error ->
                _extractionState.value = ExtractionState.Error(error)
            }
        )
    }

    private fun downloadVideo(urlStr: String) {
        _extractionState.value = ExtractionState.Downloading
        thread {
            try {
                val url = URL(urlStr)
                val connection = url.openConnection() as HttpURLConnection
                connection.connect()

                // 修正路徑問題：確保資料夾存在
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "MyVideoFactory")
                if (!dir.exists()) dir.mkdirs()

                val fileName = "Sora_Raw_${System.currentTimeMillis()}.mp4"
                val outputFile = File(dir, fileName)

                val inputStream = connection.inputStream
                val outputStream = FileOutputStream(outputFile)
                val buffer = ByteArray(4096)
                var bytesRead: Int

                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    outputStream.write(buffer, 0, bytesRead)
                }

                outputStream.close()
                inputStream.close()

                // 下載完成，進入後製階段
                processVideo(outputFile.absolutePath)

            } catch (e: Exception) {
                Log.e("ExtractorManager", "下載失敗", e)
                _extractionState.value = ExtractionState.Error("下載失敗: ${e.message}")
            }
        }
    }

    private fun processVideo(downloadedFilePath: String) {
        _extractionState.value = ExtractionState.Processing
        val processedFilePath = downloadedFilePath.replace(".mp4", "_processed.mp4")

        VideoProcessor.cropAndBlurEdges(
            inputPath = downloadedFilePath,
            outputPath = processedFilePath,
            cropTop = 150,
            cropBottom = 150,
            blurWidth = 120,
            blurHeight = 120,
            onSuccess = { finalPath ->
                // 處理完成，刪除原檔節省空間 (可選)
                File(downloadedFilePath).delete()
                _extractionState.value = ExtractionState.Success(finalPath)
            },
            onError = { errorMsg ->
                _extractionState.value = ExtractionState.Error("後製失敗: $errorMsg")
            }
        )
    }

    fun reset() {
        _extractionState.value = ExtractionState.Idle
    }
}