// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/SearchScreen.kt
package com.stevedaydream.promptassistant.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(onVideoClick: (String, String, Int) -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val youtubeApiManager = remember { YouTubeApiManager() }
    val settingsManager = remember { SettingsManager(context) }
    val savedYouTubeApiKey by settingsManager.youtubeApiKeyFlow.collectAsState(initial = "")
    val searchHistory by settingsManager.searchHistoryFlow.collectAsState(initial = emptyList())

    // 雙模式切換：0 = 引導搜尋, 1 = 發燒探索
    var selectedTabIndex by remember { mutableStateOf(0) }
    val tabs = listOf("引導搜尋", "發燒探索")

    var searchResults by remember { mutableStateOf<List<VideoResult>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTabIndex) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTabIndex == index,
                    onClick = {
                        selectedTabIndex = index
                        hasSearched = false
                        searchResults = emptyList()
                    },
                    text = { Text(title, fontWeight = FontWeight.Bold) }
                )
            }
        }

        Column(modifier = Modifier.padding(16.dp)) {
            if (selectedTabIndex == 0) {
                // --- 模式一：引導搜尋 ---
                var keyword by remember { mutableStateOf("") }
                var expanded by remember { mutableStateOf(false) }
                var months by remember { mutableStateOf("1") }
                var minViews by remember { mutableStateOf("1000000") }

                // 快捷標籤
                val quickChips = listOf("療癒寵物", "個人理財", "科技開箱", "搞笑奇聞", "旅遊 Vlog")

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    items(quickChips) { chip ->
                        AssistChip(
                            onClick = { keyword = chip },
                            label = { Text(chip) }
                        )
                    }
                }

                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(
                        value = keyword,
                        onValueChange = { keyword = it; expanded = true },
                        label = { Text("請輸入搜尋關鍵字") },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                    )
                    if (searchHistory.isNotEmpty()) {
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            searchHistory.forEach { historyKeyword ->
                                DropdownMenuItem(
                                    text = { Text(historyKeyword) },
                                    onClick = { keyword = historyKeyword; expanded = false }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = months, onValueChange = { months = it },
                        label = { Text("幾個月內") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minViews, onValueChange = { minViews = it },
                        label = { Text("流量門檻") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (savedYouTubeApiKey.isBlank() || keyword.isBlank()) {
                            Toast.makeText(context, "請確認 API Key 與關鍵字", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        expanded = false
                        coroutineScope.launch { settingsManager.saveSearchKeyword(keyword) }

                        isLoading = true
                        hasSearched = true

                        coroutineScope.launch(Dispatchers.IO) {
                            val results = youtubeApiManager.searchViralVideos(
                                apiKey = savedYouTubeApiKey, keyword = keyword,
                                monthsAgo = months.toIntOrNull() ?: 1, minViews = minViews.toLongOrNull() ?: 1000000L,
                                isVideoTypeShorts = true // 強制只找 Shorts
                            )
                            withContext(Dispatchers.Main) {
                                searchResults = results
                                isLoading = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("精準搜尋 (優先顯示潛力影片)")
                }

            } else {
                // --- 模式二：發燒探索 ---
                var exploreMinViews by remember { mutableStateOf("500000") }

                Text("不知道做什麼主題？直接看看現在大家都在看什麼短影音吧！", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = exploreMinViews, onValueChange = { exploreMinViews = it },
                    label = { Text("最低流量門檻 (預設50萬)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (savedYouTubeApiKey.isBlank()) {
                            Toast.makeText(context, "請先輸入 YouTube API Key", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        isLoading = true
                        hasSearched = true

                        coroutineScope.launch(Dispatchers.IO) {
                            val results = youtubeApiManager.getTrendingShorts(
                                apiKey = savedYouTubeApiKey, minViews = exploreMinViews.toLongOrNull() ?: 500000L
                            )
                            withContext(Dispatchers.Main) {
                                searchResults = results
                                isLoading = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                ) {
                    Text("🚀 一鍵探索近期熱門 Shorts")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // --- 搜尋結果列表區塊 ---
            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                if (hasSearched && searchResults.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("沒有符合條件的結果，請嘗試降低門檻。")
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
}

@Composable
fun VideoCard(video: VideoResult, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = video.thumbnail,
                contentDescription = "Video Thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(120.dp, 90.dp).clip(RoundedCornerShape(8.dp))
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(video.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(4.dp))

                // 總觀看與片長
                Text("總觀看: ${video.views} • ${video.durationText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)

                // 潛力指數 (Views Per Day)
                if (video.viewsPerDay > 0) {
                    val vpdFormatted = if (video.viewsPerDay >= 10000) "${video.viewsPerDay / 10000}萬" else video.viewsPerDay.toString()
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Text("🚀 潛力: 每日 $vpdFormatted 觀看", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }
    }
}