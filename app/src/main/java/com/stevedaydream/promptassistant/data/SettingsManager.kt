// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/data/SettingsManager.kt
package com.stevedaydream.promptassistant.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore


// 建立 DataStore 實體
private val Context.dataStore by preferencesDataStore(name = "app_settings")

class SettingsManager(private val context: Context) {

    // 定義金鑰的 Key
    companion object {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val YOUTUBE_API_KEY = stringPreferencesKey("youtube_api_key")
        // 搜尋紀錄 Key ---
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
        // AI 畫質提升伺服器網址的 Key ---
        val UPSCALER_SERVER_URL = stringPreferencesKey("upscaler_server_url")
        val CROP_TOP = intPreferencesKey("crop_top")
        val CROP_BOTTOM = intPreferencesKey("crop_bottom")
        val MOSAIC_WIDTH = intPreferencesKey("mosaic_width")
        val MOSAIC_HEIGHT = intPreferencesKey("mosaic_height")
    }

    // 取得 Gemini API Key 的資料流 (Flow)
    val geminiApiKeyFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[GEMINI_API_KEY] ?: ""
    }

    // 取得 YouTube API Key 的資料流 (Flow)
    val youtubeApiKeyFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[YOUTUBE_API_KEY] ?: ""
    }

    // --- 修改開始：新增搜尋紀錄 Flow 與儲存方法 ---
    // 取得搜尋歷史紀錄，將儲存的字串拆解為 List
    val searchHistoryFlow: Flow<List<String>> = context.dataStore.data.map { preferences ->
        val historyString = preferences[SEARCH_HISTORY] ?: ""
        if (historyString.isEmpty()) emptyList() else historyString.split("|||")
    }

    val upscalerServerUrlFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[UPSCALER_SERVER_URL] ?: "https://"
    }


    // 儲存 Gemini API Key
    suspend fun saveGeminiApiKey(apiKey: String) {
        context.dataStore.edit { preferences ->
            preferences[GEMINI_API_KEY] = apiKey
        }
    }

    // 儲存 YouTube API Key
    suspend fun saveYouTubeApiKey(apiKey: String) {
        context.dataStore.edit { preferences ->
            preferences[YOUTUBE_API_KEY] = apiKey
        }
    }
    // 儲存搜尋關鍵字 (最多保留近 20 筆，且不重複)
    suspend fun saveSearchKeyword(keyword: String) {
        if (keyword.isBlank()) return
        context.dataStore.edit { preferences ->
            val currentHistory = preferences[SEARCH_HISTORY] ?: ""
            val historyList = if (currentHistory.isEmpty()) mutableListOf() else currentHistory.split("|||").toMutableList()

            // 移除舊有相同的關鍵字，並將最新的加入到最前面
            historyList.remove(keyword)
            historyList.add(0, keyword)

            // 只保留近 20 筆
            val trimmedList = historyList.take(20)
            preferences[SEARCH_HISTORY] = trimmedList.joinToString("|||")
        }
    }
    // 儲存畫質提升伺服器網址
    suspend fun saveUpscalerServerUrl(url: String) {
        context.dataStore.edit { preferences ->
            preferences[UPSCALER_SERVER_URL] = url
        }
    }
    // 預設值：裁切 150, 馬賽克 120x120
    val cropTop: Flow<Int> = context.dataStore.data.map { it[CROP_TOP] ?: 150 }
    val cropBottom: Flow<Int> = context.dataStore.data.map { it[CROP_BOTTOM] ?: 150 }
    val mosaicWidth: Flow<Int> = context.dataStore.data.map { it[MOSAIC_WIDTH] ?: 120 }
    val mosaicHeight: Flow<Int> = context.dataStore.data.map { it[MOSAIC_HEIGHT] ?: 120 }

    suspend fun updateVideoSettings(top: Int, bottom: Int, width: Int, height: Int) {
        context.dataStore.edit {
            it[CROP_TOP] = top
            it[CROP_BOTTOM] = bottom
            it[MOSAIC_WIDTH] = width
            it[MOSAIC_HEIGHT] = height
        }
    }
}