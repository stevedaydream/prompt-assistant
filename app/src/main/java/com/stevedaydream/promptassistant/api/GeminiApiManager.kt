// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/api/GeminiApiManager.kt
package com.stevedaydream.promptassistant.api

// --- 修改開始：引入 Bitmap 與 content 區塊 ---
import android.graphics.Bitmap
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
// --- 修改結束 ---
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GeminiApiManager {

    suspend fun generateVideoStrategyAndPrompts(
        apiKey: String, videoContext: String, promptCount: Int, targetModel: String, existingThemes: String, similarityRule: String,
        // --- 修改開始：新增接收圖片陣列的參數 ---
        images: List<Bitmap> = emptyList()
        // --- 修改結束 ---
    ): String {
        return withContext(Dispatchers.IO) {
            try {
                val generativeModel = GenerativeModel(modelName = "gemini-2.0-flash", apiKey = apiKey)
                val historyContext = if (existingThemes.isNotBlank()) "【我的資料庫已存在以下主題系列 (Index)】：\n$existingThemes\n\n【內容差異化規則】：\n$similarityRule" else ""

                val promptText = """
                    請分析以下這支爆款影片的詳細資訊（包含標題、標籤與說明欄內容）：
                    
                    $videoContext
                    
                    $historyContext
                    
                    請觀察我附上的「影片關鍵截圖」，推敲該影片的實際視覺風格與節奏。模仿其爆款邏輯，針對 $targetModel 生成內容。
                    為了方便系統自動儲存，請【嚴格遵守】以下標籤格式輸出，不要省略任何標籤（請直接輸出文字，不要加上額外的開場白）：
                    
                    【影片標題】
                    (在此填寫適合的 YouTube 標題)
                    
                    【分鏡提示詞】
                    (在此填寫 $promptCount 個影片分鏡圖片提示詞)
                    
                    【劇本提示詞】
                    (在此填寫分鏡圖轉影片的劇本提示詞)
                    
                    【影片說明】
                    (在此填寫影片說明內文)
                    
                    【Hashtags】
                    (在此填寫爆火相關 Hashtags)
                    
                    【核心主題標籤】
                    (提取3~5個關鍵字，以逗號分隔)
                """.trimIndent()

                // --- 修改開始：將圖片與文字一起打包進 content 區塊 ---
                val inputContent = content {
                    images.forEach { image(it) } // 讓 AI 看圖
                    text(promptText)             // 讓 AI 讀字
                }

                val response = generativeModel.generateContent(inputContent)
                // --- 修改結束 ---

                response.text ?: "生成失敗，請檢查網路或 API Key。"
            } catch (e: Exception) { "API 呼叫發生錯誤: ${e.localizedMessage}" }
        }
    }

    suspend fun generateSequelStrategyAndPrompts(apiKey: String, previousTitle: String, previousStoryboard: String, targetModel: String): String {
        return withContext(Dispatchers.IO) {
            try {
                val generativeModel = GenerativeModel(modelName = "gemini-2.0-flash", apiKey = apiKey)
                val prompt = """
                    我有一支非常受歡迎的短影音，標題是：「$previousTitle」。
                    以下是它之前的內容與分鏡：
                    $previousStoryboard
                    請幫我為這支影片製作一個「續集 (Part 2)」。
                    請針對 $targetModel 生成內容。
                    
                    為了方便系統自動儲存，請【嚴格遵守】以下標籤格式輸出，不要省略任何標籤：
                    
                    【影片標題】
                    (在此填寫適合的 YouTube 續集標題)
                    
                    【分鏡提示詞】
                    (在此填寫 3 個影片分鏡圖片提示詞，接續上一集的故事)
                    
                    【劇本提示詞】
                    (在此填寫分鏡圖轉影片的劇本提示詞)
                    
                    【影片說明】
                    (在此填寫影片說明內文)
                    
                    【Hashtags】
                    (在此填寫爆火相關 Hashtags)
                    
                    【核心主題標籤】
                    (提取3~5個關鍵字，以逗號分隔)
                """.trimIndent()
                val response = generativeModel.generateContent(prompt)
                response.text ?: "生成失敗，請檢查網路或 API Key。"
            } catch (e: Exception) { "API 呼叫發生錯誤: ${e.localizedMessage}" }
        }
    }

    suspend fun optimizeField(apiKey: String, fieldName: String, originalContent: String, existingThemes: String): String {
        return withContext(Dispatchers.IO) {
            try {
                val generativeModel = GenerativeModel(modelName = "gemini-2.0-flash", apiKey = apiKey)
                val prompt = """
                    我正在優化一支短影音的內容，目前這支影片的核心主題與關鍵字(Index)為：
                    $existingThemes
                    
                    請幫我針對「$fieldName」這個區塊進行 AI 重寫與優化，使其更具吸引力及爆款潛力，同時符合上述的主題脈絡。
                    原來的內容是：
                    $originalContent
                    
                    請直接輸出優化後的「純文字結果」，不要包含任何開場白、引言、或如「這是我優化後的結果」等說明文字。
                """.trimIndent()
                val response = generativeModel.generateContent(prompt)
                response.text?.trim() ?: originalContent
            } catch (e: Exception) { "優化失敗: ${e.localizedMessage}" }
        }
    }
}