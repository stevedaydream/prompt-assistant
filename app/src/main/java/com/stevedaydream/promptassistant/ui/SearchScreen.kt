// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/SearchScreen.kt
package com.stevedaydream.promptassistant.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
// --- 修改開始：新增 Material3 實驗性 API 與 Dropdown 相關匯入 ---
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.DropdownMenuItem
// --- 修改結束 ---
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stevedaydream.promptassistant.api.VideoResult
import com.stevedaydream.promptassistant.api.YouTubeApiManager
import com.stevedaydream.promptassistant.data.SettingsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// --- 修改開始：加入 OptIn 標籤以使用 ExposedDropdownMenuBox ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(onVideoClick: (String, String, Int) -> Unit) {
// --- 修改結束 ---
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val youtubeApiManager = remember { YouTubeApiManager() }
    val settingsManager = remember { SettingsManager(context) }
    val savedYouTubeApiKey by settingsManager.youtubeApiKeyFlow.collectAsState(initial = "")

    // --- 修改開始：取得搜尋歷史紀錄狀態與下拉選單展開狀態 ---
    val searchHistory by settingsManager.searchHistoryFlow.collectAsState(initial = emptyList())
    var expanded by remember { mutableStateOf(false) }
    // --- 修改結束 ---

    var keyword by remember { mutableStateOf("") }
    var months by remember { mutableStateOf("1") }
    var minViews by remember { mutableStateOf("1000000") }

    val videoTypes = listOf("不限", "影片", "Shorts")
    var selectedType by remember { mutableStateOf(videoTypes[2]) }

    var searchResults by remember { mutableStateOf<List<VideoResult>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("尋找爆款素材", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))

        // --- 修改開始：將 OutlinedTextField 包裝在 ExposedDropdownMenuBox 中以顯示歷史紀錄 ---
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = keyword,
                onValueChange = {
                    keyword = it
                    expanded = true // 輸入文字時也保持展開選單
                },
                label = { Text("請輸入搜尋關鍵字") },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(), // 必須加上這個 Modifier 讓選單定位在輸入框下方
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
            )

            // 如果有歷史紀錄，才渲染下拉選單內容
            if (searchHistory.isNotEmpty()) {
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    searchHistory.forEach { historyKeyword ->
                        DropdownMenuItem(
                            text = { Text(historyKeyword) },
                            onClick = {
                                keyword = historyKeyword
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
        // --- 修改結束 ---

        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = months,
                onValueChange = { months = it },
                label = { Text("幾個月內 (預設1)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = minViews,
                onValueChange = { minViews = it },
                label = { Text("流量門檻 (預設100萬)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("類型：", style = MaterialTheme.typography.bodyMedium)
            videoTypes.forEach { type ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                    RadioButton(
                        selected = selectedType == type,
                        onClick = { selectedType = type }
                    )
                    Text(text = type, modifier = Modifier.clickable { selectedType = type })
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                if (savedYouTubeApiKey.isBlank()) {
                    Toast.makeText(context, "請先至設定頁面輸入 YouTube API Key", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                if (keyword.isBlank()) {
                    Toast.makeText(context, "請輸入搜尋關鍵字", Toast.LENGTH_SHORT).show()
                    return@Button
                }

                // --- 修改開始：點擊搜尋時儲存關鍵字，並收合選單 ---
                coroutineScope.launch { settingsManager.saveSearchKeyword(keyword) }
                expanded = false
                // --- 修改結束 ---

                isLoading = true
                hasSearched = true

                coroutineScope.launch(Dispatchers.IO) {
                    val results = youtubeApiManager.searchViralVideos(
                        apiKey = savedYouTubeApiKey,
                        keyword = keyword,
                        monthsAgo = months.toIntOrNull() ?: 1,
                        minViews = minViews.toLongOrNull() ?: 1000000L,
                        isVideoTypeShorts = selectedType == "Shorts"
                    )

                    withContext(Dispatchers.Main) {
                        searchResults = results
                        isLoading = false
                        if (results.isEmpty()) {
                            Toast.makeText(context, "找不到符合門檻的爆款影片", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("搜尋真實爆款影片")
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isLoading) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            if (hasSearched && searchResults.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("沒有符合條件的結果，請嘗試降低門檻或更換關鍵字。")
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(searchResults) { video ->
                        VideoCard(video = video, onClick = { onVideoClick(video.videoId, video.title, video.durationSeconds) })
                    }
                }
            }
        }
    }
}

// VideoCard 元件維持原樣，不需要更動
@Composable
fun VideoCard(video: VideoResult, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = video.thumbnail,
                contentDescription = "Video Thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(120.dp, 90.dp)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "觀看次數: ${video.views} • 片長: ${video.durationText}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}