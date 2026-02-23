// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/SearchScreen.kt
package com.stevedaydream.promptassistant.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.stevedaydream.promptassistant.api.VideoResult
import com.stevedaydream.promptassistant.api.YouTubeApiManager
import com.stevedaydream.promptassistant.data.SettingsManager
import com.stevedaydream.promptassistant.ui.theme.TechCardDark
import com.stevedaydream.promptassistant.ui.theme.TechCardLight
import com.stevedaydream.promptassistant.ui.theme.TechCyan
import com.stevedaydream.promptassistant.ui.theme.TechDarkSurface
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

    var selectedTabIndex by remember { mutableStateOf(0) }
    var keyword by remember { mutableStateOf("") }
    var months by remember { mutableStateOf("2") }
    var minViews by remember { mutableStateOf("1000000") }

    var searchResults by remember { mutableStateOf<List<VideoResult>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var showHistoryDropdown by remember { mutableStateOf(false) }

    // 動態標籤狀態管理
    val defaultTags = listOf("Shorts", "搞笑", "貓咪", "音樂", "遊戲", "美食", "穿搭", "旅行", "電影", "科技", "運動", "日常", "迷因", "開箱", "可愛", "舞蹈", "手作", "汽車", "動漫", "新聞")
    var trendingTags by remember { mutableStateOf(defaultTags) }
    var currentTagPage by remember { mutableStateOf(0) }

    LaunchedEffect(savedYouTubeApiKey) {
        if (savedYouTubeApiKey.isNotBlank()) {
            coroutineScope.launch(Dispatchers.IO) {
                val tags = youtubeApiManager.getTrendingTags(savedYouTubeApiKey)
                withContext(Dispatchers.Main) {
                    if (tags.isNotEmpty()) {
                        trendingTags = tags
                        currentTagPage = 0
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Discover", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
        }

        Row(modifier = Modifier.fillMaxWidth().border(width = 1.dp, color = Color.DarkGray, shape = RoundedCornerShape(0.dp))) {
            Box(
                modifier = Modifier.weight(1f).clickable { selectedTabIndex = 0 }.padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Guided Search", color = if (selectedTabIndex == 0) TechCyan else Color.Gray, fontWeight = FontWeight.Bold)
                if (selectedTabIndex == 0) {
                    Box(modifier = Modifier.align(Alignment.BottomCenter).offset(y = 12.dp).fillMaxWidth().height(2.dp).background(TechCyan))
                }
            }
            Box(
                modifier = Modifier.weight(1f).clickable { selectedTabIndex = 1 }.padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Trending Explore", color = if (selectedTabIndex == 1) TechCyan else Color.Gray, fontWeight = FontWeight.Bold)
                if (selectedTabIndex == 1) {
                    Box(modifier = Modifier.align(Alignment.BottomCenter).offset(y = 12.dp).fillMaxWidth().height(2.dp).background(TechCyan))
                }
            }
        }
        Divider(color = Color.DarkGray)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (selectedTabIndex == 0) {
                item {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().background(TechCardDark, RoundedCornerShape(8.dp)).border(1.dp, Color.DarkGray, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Search, contentDescription = "Search", tint = TechCyan, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                BasicTextField(
                                    value = keyword,
                                    onValueChange = { keyword = it },
                                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                                    modifier = Modifier.weight(1f),
                                    cursorBrush = SolidColor(TechCyan),
                                    decorationBox = { innerTextField ->
                                        if (keyword.isEmpty()) {
                                            Text("Enter keywords or pick tags...", color = Color.Gray, fontSize = 16.sp)
                                        }
                                        innerTextField()
                                    }
                                )
                                Icon(
                                    Icons.Default.History,
                                    contentDescription = "History",
                                    tint = if (showHistoryDropdown) TechCyan else Color.Gray,
                                    modifier = Modifier.size(20.dp).clickable {
                                        if (searchHistory.isNotEmpty()) {
                                            showHistoryDropdown = !showHistoryDropdown
                                        } else {
                                            Toast.makeText(context, "尚無搜尋紀錄", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showHistoryDropdown,
                            onDismissRequest = { showHistoryDropdown = false },
                            modifier = Modifier.fillMaxWidth(0.92f).background(TechDarkSurface).border(1.dp, Color.DarkGray, RoundedCornerShape(4.dp))
                        ) {
                            searchHistory.forEach { historyKeyword ->
                                DropdownMenuItem(
                                    text = { Text(historyKeyword, color = Color.White, fontSize = 14.sp) },
                                    onClick = {
                                        keyword = historyKeyword
                                        showHistoryDropdown = false
                                    },
                                    leadingIcon = { Icon(Icons.Default.History, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val currentChips = trendingTags.drop(currentTagPage * 5).take(5)

                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(currentChips) { chip ->
                                // --- 修改開始：多選疊加邏輯 ---
                                // 將目前的搜尋字串以空白分割，檢查是否已經包含此標籤
                                val currentKeywordsList = keyword.split("\\s+".toRegex()).filter { it.isNotBlank() }
                                val isSelected = currentKeywordsList.contains(chip)

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (isSelected) TechCyan.copy(alpha = 0.2f) else TechCardDark)
                                        .border(1.dp, if (isSelected) TechCyan.copy(alpha = 0.4f) else Color.DarkGray, RoundedCornerShape(20.dp))
                                        .clickable {
                                            val newKeywordsSet = currentKeywordsList.toMutableSet()
                                            if (isSelected) {
                                                newKeywordsSet.remove(chip) // 已選中則移除
                                            } else {
                                                newKeywordsSet.add(chip)    // 未選中則加入
                                            }
                                            // 用空白將標籤重新組裝回字串
                                            keyword = newKeywordsSet.joinToString(" ")
                                        }
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                ) {
                                    Text(chip, color = if (isSelected) TechCyan else Color.LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                // --- 修改結束 ---
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // --- 修改開始：無限洗牌機制 ---
                        IconButton(
                            onClick = {
                                if ((currentTagPage + 1) * 5 < trendingTags.size) {
                                    currentTagPage++
                                } else {
                                    // 看完一輪後，將整個標籤陣列洗牌，並回到第0頁
                                    trendingTags = trendingTags.shuffled()
                                    currentTagPage = 0
                                }
                            },
                            modifier = Modifier.size(28.dp).background(TechDarkSurface, CircleShape).border(1.dp, Color.DarkGray, CircleShape)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "更換標籤", tint = TechCyan, modifier = Modifier.size(16.dp))
                        }
                        // --- 修改結束 ---
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.weight(1f).background(Color.Transparent).border(1.dp, Color.DarkGray, RoundedCornerShape(8.dp)).padding(12.dp)) {
                        Text("TIMEFRAME", color = TechCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.absoluteOffset(y = (-18).dp).background(MaterialTheme.colorScheme.background).padding(horizontal = 4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            BasicTextField(value = months, onValueChange = { months = it }, textStyle = TextStyle(color = Color.White, fontSize = 14.sp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), cursorBrush = SolidColor(TechCyan))
                            Text("Months ago", color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                    Box(modifier = Modifier.weight(1f).background(Color.Transparent).border(1.dp, Color.DarkGray, RoundedCornerShape(8.dp)).padding(12.dp)) {
                        Text("THRESHOLD", color = TechCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.absoluteOffset(y = (-18).dp).background(MaterialTheme.colorScheme.background).padding(horizontal = 4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Visibility, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            BasicTextField(value = minViews, onValueChange = { minViews = it }, textStyle = TextStyle(color = Color.White, fontSize = 14.sp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), cursorBrush = SolidColor(TechCyan))
                            Text("Min Views", color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        if (savedYouTubeApiKey.isBlank()) { Toast.makeText(context, "請設定 YouTube API Key", Toast.LENGTH_SHORT).show(); return@Button }

                        // 防呆機制：如果是 Guided Search 但關鍵字空白
                        if (selectedTabIndex == 0 && keyword.isBlank()) {
                            Toast.makeText(context, "請輸入搜尋關鍵字或點選標籤", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        isLoading = true
                        coroutineScope.launch(Dispatchers.IO) {
                            val results = if (selectedTabIndex == 0) {
                                settingsManager.saveSearchKeyword(keyword)
                                youtubeApiManager.searchViralVideos(
                                    apiKey = savedYouTubeApiKey, keyword = keyword,
                                    monthsAgo = months.toIntOrNull() ?: 3, minViews = minViews.toLongOrNull() ?: 1000000L,
                                    isVideoTypeShorts = true
                                )
                            } else {
                                youtubeApiManager.getTrendingShorts(
                                    apiKey = savedYouTubeApiKey,
                                    minViews = minViews.toLongOrNull() ?: 1000000L
                                )
                            }

                            withContext(Dispatchers.Main) {
                                searchResults = results
                                isLoading = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp).shadow(12.dp, spotColor = TechCyan, ambientColor = TechCyan),
                    colors = ButtonDefaults.buttonColors(containerColor = TechCyan),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(8.dp))
                        val btnText = if (selectedTabIndex == 0) "SEARCH VIRAL POTENTIAL" else "EXPLORE TRENDING SHORTS"
                        Text(btnText, color = Color.Black, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Results", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        if(searchResults.isNotEmpty()) {
                            Text("(${searchResults.size} Found)", color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { }) {
                        Text("Filter", color = TechCyan, fontSize = 12.sp)
                        Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = TechCyan, modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (isLoading) {
                item { Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = TechCyan) } }
            } else {
                items(searchResults) { video ->
                    CyberpunkVideoCard(video = video, onClick = { onVideoClick(video.videoId, video.title, video.durationSeconds) })
                }
            }
        }
    }
}

@Composable
fun CyberpunkVideoCard(video: VideoResult, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).border(1.dp, TechCardLight, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = TechCardDark),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(modifier = Modifier.padding(12.dp)) {
            Box(modifier = Modifier.width(96.dp).aspectRatio(9f / 16f).clip(RoundedCornerShape(8.dp)).background(Color.DarkGray)) {
                AsyncImage(model = video.thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 2.dp)) {
                    Text(video.durationText, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(video.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.MoreVert, contentDescription = "More", tint = Color.Gray, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Channel Name", color = Color.LightGray, fontSize = 11.sp)
                    Text(" • ", color = Color.Gray, fontSize = 11.sp)
                    Text(video.views, color = Color.Gray, fontSize = 11.sp)
                }

                Spacer(modifier = Modifier.weight(1f))

                val isTrending = video.viewsPerDay > 50000
                Box(modifier = Modifier.border(1.dp, if (isTrending) TechCyan.copy(alpha = 0.3f) else Color(0xFF10B981).copy(alpha = 0.3f), RoundedCornerShape(6.dp)).background(if (isTrending) TechCyan.copy(alpha = 0.1f) else Color(0xFF10B981).copy(alpha = 0.1f)).padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (isTrending) Icons.Default.RocketLaunch else Icons.Default.TrendingUp, contentDescription = null, tint = if (isTrending) TechCyan else Color(0xFF10B981), modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        val vpdFormatted = if (video.viewsPerDay >= 10000) "${video.viewsPerDay / 1000}k" else video.viewsPerDay.toString()
                        Text(if (isTrending) "Potential: ${vpdFormatted} Views/Day" else "Steady Growth", color = if (isTrending) TechCyan else Color(0xFF10B981), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}