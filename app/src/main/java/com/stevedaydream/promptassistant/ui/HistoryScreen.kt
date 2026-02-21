// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/HistoryScreen.kt
package com.stevedaydream.promptassistant.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInNew // 新增：外部連結圖標
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler // 新增：處理網址跳轉
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stevedaydream.promptassistant.data.SettingsManager
import com.stevedaydream.promptassistant.api.GeminiApiManager
import com.stevedaydream.promptassistant.data.AppDatabase
import com.stevedaydream.promptassistant.data.PromptEntity
import com.stevedaydream.promptassistant.ui.theme.*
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

    Box(modifier = Modifier.fillMaxSize().background(TechDarkBackground)) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            // --- Header Section ---
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Factory", style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
                    Text("GENERATION HISTORY", color = TechCyan.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
            }

            if (isGeneratingSequel) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                    LinearProgressIndicator(color = TechCyan, trackColor = TechBorderDark, modifier = Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("AI 正在為您撰寫神級續集中...", color = TechCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (historyList.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("目前還沒有歷史紀錄喔！\n去 Discover 找些爆款靈感吧", color = Color.Gray, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 100.dp)
                ) {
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

    // 取得網址處理器
    val uriHandler = LocalUriHandler.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCardClick() },
        colors = CardDefaults.cardColors(containerColor = TechCardDark),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorderDark)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(prompt.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Generated: $dateString", color = Color.Gray, fontSize = 11.sp)
                }
                Spacer(modifier = Modifier.width(12.dp))
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(28.dp).background(TechDanger.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "刪除", tint = TechDanger, modifier = Modifier.size(16.dp))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // --- 修改開始：將主題標籤與原始影片連結按鈕並排 ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Theme Badge
                Box(modifier = Modifier.background(TechCyan.copy(alpha = 0.1f), RoundedCornerShape(4.dp)).border(1.dp, TechCyan.copy(alpha = 0.3f), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Text(prompt.themes, color = TechCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                // YouTube 來源影片連結按鈕
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            // 利用已有的 originalVideoId 組合出網址並開啟
                            val url = "https://www.youtube.com/shorts/${prompt.originalVideoId}"
                            uriHandler.openUri(url)
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = "Source Video", tint = Color.LightGray, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("WATCH SOURCE", color = Color.LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            // --- 修改結束 ---

            Spacer(modifier = Modifier.height(16.dp))

            // Action Buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onRemake,
                    modifier = Modifier.weight(1f).height(40.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorderLight),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("REMAKE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onSequel,
                    modifier = Modifier.weight(1f).height(40.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TechCyan.copy(alpha = 0.15f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechCyan.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = TechCyan, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("CREATE SEQUEL", color = TechCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}