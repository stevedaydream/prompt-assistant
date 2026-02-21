// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/HistoryScreen.kt
package com.stevedaydream.promptassistant.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stevedaydream.promptassistant.data.SettingsManager
import com.stevedaydream.promptassistant.api.GeminiApiManager
import com.stevedaydream.promptassistant.data.AppDatabase
import com.stevedaydream.promptassistant.data.PromptEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(onRemakeClick: (String, String) -> Unit, onCardClick: (Int) -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val db = remember { AppDatabase.getDatabase(context) }
    val promptDao = db.promptDao()
    val geminiApiManager = remember { GeminiApiManager() }

    val settingsManager = remember { SettingsManager(context) }
    val savedApiKey by settingsManager.geminiApiKeyFlow.collectAsState(initial = "")

    var historyList by remember { mutableStateOf<List<PromptEntity>>(emptyList()) }
    var isGeneratingSequel by remember { mutableStateOf(false) }

    fun loadHistory() {
        coroutineScope.launch(Dispatchers.IO) {
            val data = promptDao.getAllPrompts()
            withContext(Dispatchers.Main) {
                historyList = data
            }
        }
    }

    LaunchedEffect(Unit) { loadHistory() }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("歷史生成的提示詞", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))

        if (isGeneratingSequel) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text("AI 正在為您撰寫神級續集中...", modifier = Modifier.padding(vertical = 8.dp))
        }

        if (historyList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("目前還沒有歷史紀錄喔！")
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(historyList) { prompt ->
                    HistoryCard(
                        prompt = prompt,
                        onDelete = {
                            coroutineScope.launch(Dispatchers.IO) {
                                promptDao.deletePrompt(prompt)
                                loadHistory()
                                withContext(Dispatchers.Main) { Toast.makeText(context, "已刪除該紀錄", Toast.LENGTH_SHORT).show() }
                            }
                        },
                        onRemake = { onRemakeClick(prompt.originalVideoId, prompt.title) },
                        onSequel = {
                            if (savedApiKey.isBlank()) {
                                Toast.makeText(context, "請先至設定頁面輸入 Gemini API Key", Toast.LENGTH_SHORT).show()
                                return@HistoryCard
                            }
                            isGeneratingSequel = true
                            coroutineScope.launch(Dispatchers.IO) {
                                val sequelResponse = geminiApiManager.generateSequelStrategyAndPrompts(
                                    apiKey = savedApiKey, previousTitle = prompt.title, previousStoryboard = prompt.storyboardPrompt, targetModel = "Google Veo 3"
                                )

                                // --- 修改開始：使用 Regex 拆解 AI 的字串 ---
                                val extractedTitle = Regex("""【影片標題】([\s\S]*?)(?=【|$)""").find(sequelResponse)?.groupValues?.get(1)?.trim() ?: ("【續集】" + prompt.title)
                                val extractedStoryboard = Regex("""【分鏡提示詞】([\s\S]*?)(?=【|$)""").find(sequelResponse)?.groupValues?.get(1)?.trim() ?: sequelResponse
                                val extractedScript = Regex("""【劇本提示詞】([\s\S]*?)(?=【|$)""").find(sequelResponse)?.groupValues?.get(1)?.trim() ?: ""
                                val extractedDesc = Regex("""【影片說明】([\s\S]*?)(?=【|$)""").find(sequelResponse)?.groupValues?.get(1)?.trim() ?: ""
                                val extractedHash = Regex("""【Hashtags】([\s\S]*?)(?=【|$)""").find(sequelResponse)?.groupValues?.get(1)?.trim() ?: ""
                                val extractedThemes = Regex("""【核心主題標籤】([\s\S]*?)(?=【|$)""").find(sequelResponse)?.groupValues?.get(1)?.trim() ?: "續集"

                                val newSequelPrompt = PromptEntity(
                                    originalVideoId = prompt.originalVideoId,
                                    storyboardPrompt = extractedStoryboard,
                                    scriptPrompt = extractedScript,
                                    title = extractedTitle,
                                    description = extractedDesc,
                                    hashtags = extractedHash,
                                    themes = extractedThemes
                                )
                                // --- 修改結束 ---

                                promptDao.insertPrompt(newSequelPrompt)
                                loadHistory()
                                withContext(Dispatchers.Main) {
                                    isGeneratingSequel = false
                                    Toast.makeText(context, "續集製作完成並已自動儲存！", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        onCardClick = { onCardClick(prompt.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryCard(
    prompt: PromptEntity,
    onDelete: () -> Unit,
    onRemake: () -> Unit,
    onSequel: () -> Unit,
    onCardClick: () -> Unit
) {
    val dateFormat = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
    val dateString = dateFormat.format(Date(prompt.generatedAt))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCardClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(prompt.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "刪除", tint = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("產生時間: $dateString", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            Text("主題標籤: ${prompt.themes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRemake, modifier = Modifier.weight(1f)) { Text("重新製作") }
                Button(onClick = onSequel, modifier = Modifier.weight(1f)) { Text("製作續集") }
            }
        }
    }
}