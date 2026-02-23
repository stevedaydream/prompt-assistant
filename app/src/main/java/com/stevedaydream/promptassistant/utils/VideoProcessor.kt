package com.stevedaydream.promptassistant.utils

import android.util.Log
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode

object VideoProcessor {
    private const val TAG = "VideoProcessor"

    /**
     * 處理影片：自動裁切上下邊緣，並在畫面高度一半處的左右兩側加上馬賽克效果
     * 解決 FFmpegKit 缺少 libx264 與 boxblur 濾鏡的問題
     */
    fun cropAndBlurEdges(
        inputPath: String,
        outputPath: String,
        cropTop: Int = 100,
        cropBottom: Int = 100,
        blurWidth: Int = 120,
        blurHeight: Int = 120,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        // 1. 使用 scale 濾鏡製作馬賽克 (這在所有 FFmpeg 版本中都存在)
        // 2. 使用 mpeg4 編碼器並設定高品質參數 (這在所有版本中都支援)
        val filterComplex = "[0:v]crop=iw:ih-${cropTop}-${cropBottom}:0:${cropTop}[c];" +
                "[c]split=3[main][L][R];" +
                "[L]crop=${blurWidth}:${blurHeight}:0:(in_h-${blurHeight})/2,scale=15:15,scale=${blurWidth}:${blurHeight}[L_blur];" +
                "[R]crop=${blurWidth}:${blurHeight}:in_w-${blurWidth}:(in_h-${blurHeight})/2,scale=15:15,scale=${blurWidth}:${blurHeight}[R_blur];" +
                "[main][L_blur]overlay=0:(main_h-${blurHeight})/2[tmp];" +
                "[tmp][R_blur]overlay=main_w-${blurWidth}:(main_h-${blurHeight})/2[final]"

        // 參數說明：
        // -c:v mpeg4: 使用最基礎的編碼器
        // -qscale:v 2: 強制高品質輸出 (1-31，越小畫質越好)
        // -pix_fmt yuv420p: 確保 Android 藝廊與 YouTube 相容
        val command = "-y -i \"$inputPath\" -filter_complex \"$filterComplex\" " +
                "-map \"[final]\" -map 0:a? -c:v mpeg4 -qscale:v 2 -pix_fmt yuv420p -c:a copy \"$outputPath\""

        Log.d(TAG, "⚡ 開始執行 FFmpeg 終極相容模式: $command")

        FFmpegKit.executeAsync(command) { session ->
            val returnCode = session.returnCode
            if (ReturnCode.isSuccess(returnCode)) {
                Log.d(TAG, "✅ 影片後製處理成功: $outputPath")
                onSuccess(outputPath)
            } else {
                val errorLog = session.failStackTrace ?: session.allLogsAsString
                Log.e(TAG, "❌ 影片處理失敗: $errorLog")
                onError(errorLog ?: "發生未知 FFmpeg 錯誤")
            }
        }
    }
}