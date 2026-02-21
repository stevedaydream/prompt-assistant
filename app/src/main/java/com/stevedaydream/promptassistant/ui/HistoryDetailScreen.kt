// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/HistoryDetailScreen.kt
package com.stevedaydream.promptassistant.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome // [修改] 使用內建的 Edit 圖標，避免找不到 AutoAwesome 的問題
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.stevedaydream.promptassistant.api.GeminiApiManager
import com.stevedaydream.promptassistant.data.AppDatabase
import com.stevedaydream.promptassistant.data.PromptEntity
import com.stevedaydream.promptassistant.data.SettingsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HistoryDetailScreen(promptId: Int, onBackClick: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val db = remember { AppDatabase.getDatabase(context) }
    val promptDao = db.promptDao()

    val geminiApiManager = remember { GeminiApiManager() }
    val settingsManager = remember { SettingsManager(context) }
    val savedApiKey by settingsManager.geminiApiKeyFlow.collectAsState(initial = "")

    // 實體資料狀態
    var currentEntity by remember { mutableStateOf<PromptEntity?>(null) }
    var titleText by remember { mutableStateOf("") }
    var hashtagsText by remember { mutableStateOf("") }
    var descriptionText by remember { mutableStateOf("") }
    var storyboardText by remember { mutableStateOf("") }
    var scriptText by remember { mutableStateOf("") }

    var isOptimizing by remember { mutableStateOf(false) }

    // 初始化時載入資料
    LaunchedEffect(promptId) {
        coroutineScope.launch(Dispatchers.IO) {
            val entity = promptDao.getPromptById(promptId)
            withContext(Dispatchers.Main) {
                currentEntity = entity
                if (entity != null) {
                    titleText = entity.title
                    hashtagsText = entity.hashtags
                    descriptionText = entity.description
                    storyboardText = entity.storyboardPrompt
                    scriptText = entity.scriptPrompt
                }
            }
        }
    }

    // 呼叫 API 進行局部重寫的共用函式
    fun optimizeSpecificField(fieldName: String, contentToOptimize: String, onResult: (String) -> Unit) {
        if (savedApiKey.isBlank()) {
            Toast.makeText(context, "請先至設定頁輸入 Gemini API Key", Toast.LENGTH_SHORT).show()
            return
        }
        if (contentToOptimize.isBlank()) {
            Toast.makeText(context, "欄位目前是空的，無法優化", Toast.LENGTH_SHORT).show()
            return
        }

        isOptimizing = true
        coroutineScope.launch(Dispatchers.IO) {
            val existingThemes = currentEntity?.themes ?: "無"
            val optimizedResult = geminiApiManager.optimizeField(
                apiKey = savedApiKey,
                fieldName = fieldName,
                originalContent = contentToOptimize,
                existingThemes = existingThemes
            )
            withContext(Dispatchers.Main) {
                isOptimizing = false
                onResult(optimizedResult)
                Toast.makeText(context, "$fieldName 優化完成！請記得儲存", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (currentEntity == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onBackClick) { Text("返回") }
            Spacer(modifier = Modifier.width(16.dp))
            Text("編輯詳細資料", style = MaterialTheme.typography.headlineMedium)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("核心主題 (Index): ${currentEntity!!.themes}", color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))

        if (isOptimizing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text("AI 正在發揮創意重寫中...", modifier = Modifier.padding(vertical = 8.dp))
        }

        // --- 標題欄位 ---
        FieldSection(
            label = "YouTube 標題",
            value = titleText,
            onValueChange = { titleText = it },
            onOptimizeClick = { optimizeSpecificField("YouTube 影片標題", titleText) { titleText = it } }
        )

        // --- Hashtags 欄位 ---
        FieldSection(
            label = "Hashtags (#標籤)",
            value = hashtagsText,
            onValueChange = { hashtagsText = it },
            onOptimizeClick = { optimizeSpecificField("爆款 Hashtags", hashtagsText) { hashtagsText = it } }
        )

        // --- 影片說明欄位 ---
        FieldSection(
            label = "影片說明內容",
            value = descriptionText,
            onValueChange = { descriptionText = it },
            minLines = 3,
            onOptimizeClick = { optimizeSpecificField("YouTube 影片說明文案", descriptionText) { descriptionText = it } }
        )

        // --- 分鏡圖提示詞欄位 ---
        FieldSection(
            label = "分鏡圖 Prompts (Midjourney/Veo 適用)",
            value = storyboardText,
            onValueChange = { storyboardText = it },
            minLines = 5,
            onOptimizeClick = { optimizeSpecificField("影片分鏡與畫面描述 Prompts", storyboardText) { storyboardText = it } }
        )

        // --- 劇本提示詞欄位 ---
        FieldSection(
            label = "劇本與旁白",
            value = scriptText,
            onValueChange = { scriptText = it },
            minLines = 4,
            onOptimizeClick = { optimizeSpecificField("影片劇本與旁白內容", scriptText) { scriptText = it } }
        )

        Spacer(modifier = Modifier.height(24.dp))

        // 儲存變更按鈕
        Button(
            onClick = {
                val updatedEntity = currentEntity!!.copy(
                    title = titleText,
                    hashtags = hashtagsText,
                    description = descriptionText,
                    storyboardPrompt = storyboardText,
                    scriptPrompt = scriptText
                )
                coroutineScope.launch(Dispatchers.IO) {
                    promptDao.updatePrompt(updatedEntity)
                    withContext(Dispatchers.Main) {
                        currentEntity = updatedEntity
                        Toast.makeText(context, "修改已成功儲存至本地庫！", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
        ) {
            Text("儲存所有變更")
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

// 可重複使用的輸入區塊元件 (注意：這裡移除了重複的 copyToClipboard 和 ResultSection)
@Composable
fun FieldSection(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    minLines: Int = 1,
    onOptimizeClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                // AI 優化小按鈕 (使用 Edit 圖標)
                IconButton(onClick = onOptimizeClick) {
                    Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = "AI 優化", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                minLines = minLines,
                textStyle = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(4.dp))

            val context = LocalContext.current
            TextButton(
                // 這裡會直接呼叫存在 DetailScreen.kt 裡的 copyToClipboard 函式
                onClick = { copyToClipboard(context, label, value) },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("複製此欄位")
            }
        }
    }
}