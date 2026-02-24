// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/HubScreen.kt
package com.stevedaydream.promptassistant.ui

import androidx.compose.material.icons.filled.Download
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stevedaydream.promptassistant.ui.theme.TechBorderDark
import com.stevedaydream.promptassistant.ui.theme.TechBorderLight
import com.stevedaydream.promptassistant.ui.theme.TechCardDark
import com.stevedaydream.promptassistant.ui.theme.TechCyan
import com.stevedaydream.promptassistant.ui.theme.TechDanger
import com.stevedaydream.promptassistant.ui.theme.TechDarkBackground
import com.stevedaydream.promptassistant.ui.theme.TechDarkSurface
import com.stevedaydream.promptassistant.utils.ExtractionState
import com.stevedaydream.promptassistant.utils.SoraExtractorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

// --- 修改開始：新增 Github Commit 資料模型與獲取邏輯 ---
data class GithubCommitInfo(
    val message: String,
    val dateStr: String,
    val htmlUrl: String,
    val sha: String
)

suspend fun fetchLatestCommits(owner: String, repo: String): List<GithubCommitInfo> = withContext(Dispatchers.IO) {
    try {
        val url = URL("https://api.github.com/repos/$owner/$repo/commits?per_page=3")
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/vnd.github.v3+json")
        connection.connectTimeout = 5000
        connection.readTimeout = 5000

        if (connection.responseCode == 200) {
            val response = connection.inputStream.bufferedReader().readText()
            val jsonArray = JSONArray(response)
            val result = mutableListOf<GithubCommitInfo>()

            val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault()).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val outputFormat = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())

            for (i in 0 until jsonArray.length()) {
                val commitObj = jsonArray.getJSONObject(i)
                val sha = commitObj.getString("sha").take(7)
                val htmlUrl = commitObj.getString("html_url")
                val commitDetails = commitObj.getJSONObject("commit")
                val message = commitDetails.getString("message").lines().firstOrNull() ?: "Update"
                val author = commitDetails.getJSONObject("author")

                // 轉換時間格式
                val rawDateStr = author.getString("date")
                val date = inputFormat.parse(rawDateStr)
                val displayDate = if (date != null) outputFormat.format(date) else rawDateStr

                result.add(GithubCommitInfo(message, displayDate, htmlUrl, sha))
            }
            result
        } else {
            emptyList()
        }
    } catch (e: Exception) {
        e.printStackTrace()
        emptyList()
    }
}
// --- 修改結束 ---

@Composable
fun HubScreen() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current // 用於開啟外部網頁
    val extractorManager = remember { SoraExtractorManager(context) }
    val extractionState by extractorManager.extractionState.collectAsState()
    var soraUrl by remember { mutableStateOf("") }

    // --- 修改開始：新增儲存 GitHub 狀態的變數 ---
    var githubCommits by remember { mutableStateOf<List<GithubCommitInfo>?>(null) }

    LaunchedEffect(Unit) {
        // 💡 請在此替換為你真實的 GitHub 帳號與 Repo 名稱
        githubCommits = fetchLatestCommits("你的GitHub帳號", "你的儲存庫名稱")
    }
    // --- 修改結束 ---

    Box(modifier = Modifier.fillMaxSize().background(TechDarkBackground)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 24.dp, bottom = 100.dp)
        ) {
            // --- Header Section ---
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Hub", style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("INSPIRATION & ROADMAP", color = TechCyan.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.clickable { /* 通知列表 */ }.padding(8.dp)) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = Color.White)
                            Box(modifier = Modifier.align(Alignment.TopEnd).size(8.dp).background(TechCyan, CircleShape).border(1.dp, TechDarkBackground, CircleShape))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.size(36.dp).background(TechCyan.copy(alpha = 0.2f), CircleShape).border(1.dp, TechCyan, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Person, contentDescription = "Profile", tint = TechCyan, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // --- Resources Section ---
            item {
                Text("Resources", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ResourceCard(
                        modifier = Modifier.weight(1f),
                        title = "Shorts Mastery Guide",
                        subtitle = "Learn the viral formula",
                        actionText = "READ NOW",
                        icon = Icons.Default.School,
                        themeColor = TechCyan,
                        onClick = { /* TODO: 教學網頁連結 */ }
                    )
                    ResourceCard(
                        modifier = Modifier.weight(1f),
                        title = "Recommended Editors",
                        subtitle = "Top tools for creators",
                        actionText = "VIEW TOOLS",
                        icon = Icons.Default.Movie,
                        themeColor = Color(0xFFA855F7), // 科技紫
                        onClick = { /* TODO: 聯盟行銷軟體連結 */ }
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
            }

            // --- Creator Toolbox Section ---
            item {
                Text("Creator Toolbox", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))

                // [卡片一] Sora 提取器
                Card(
                    modifier = Modifier.fillMaxWidth().border(1.dp, TechCyan.copy(alpha = 0.3f), RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = TechCardDark),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = TechCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sora 原檔提取(有水印)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("背景自動攔截底層乾淨的 .mp4 檔案，並自動裁切邊緣與模糊處理。", color = Color.Gray, fontSize = 12.sp, lineHeight = 18.sp)

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = soraUrl,
                            onValueChange = { soraUrl = it },
                            placeholder = { Text("貼上 Sora 分享連結 (https://...)", color = Color.DarkGray, fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TechCyan,
                                unfocusedBorderColor = TechBorderDark,
                                focusedContainerColor = TechDarkSurface,
                                unfocusedContainerColor = TechDarkSurface,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            singleLine = true,
                            trailingIcon = {
                                if (soraUrl.isNotEmpty()) {
                                    IconButton(onClick = { soraUrl = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "清除連結",
                                            tint = Color.Gray
                                        )
                                    }
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        when (val state = extractionState) {
                            is ExtractionState.Idle, is ExtractionState.Error -> {
                                if (state is ExtractionState.Error) {
                                    Text("錯誤: ${state.message}", color = TechDanger, fontSize = 12.sp)
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                Button(
                                    onClick = { if (soraUrl.isNotBlank()) extractorManager.startExtraction(soraUrl) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = TechCyan),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("背景攔截提取", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                            is ExtractionState.Extracting -> {
                                LinearProgressIndicator(color = TechCyan, modifier = Modifier.fillMaxWidth())
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("📡 WebView 背景解析封包中...", color = TechCyan, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                            }
                            is ExtractionState.Downloading -> {
                                LinearProgressIndicator(color = Color(0xFF10B981), modifier = Modifier.fillMaxWidth())
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("⬇️ 攔截成功！下載寫入中...", color = Color(0xFF10B981), fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                            }
                            is ExtractionState.Processing -> {
                                LinearProgressIndicator(color = Color(0xFFF59E0B), modifier = Modifier.fillMaxWidth())
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("🎬 影片自動裁切與邊緣模糊處理中...", color = Color(0xFFF59E0B), fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                            }
                            is ExtractionState.Success -> {
                                Row(modifier = Modifier.fillMaxWidth().background(Color(0xFF10B981).copy(alpha = 0.1f), RoundedCornerShape(8.dp)).border(1.dp, Color(0xFF10B981).copy(alpha = 0.3f), RoundedCornerShape(8.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF10B981))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("提取與後製完成！已存入設備", color = Color(0xFF10B981), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        Text(state.filePath, color = Color.Gray, fontSize = 10.sp)
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        extractorManager.reset()
                                        soraUrl = ""
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorderLight),
                                ) {
                                    Text("提取下一支影片", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // [卡片二] AI 畫質提升模組卡片
                Spacer(modifier = Modifier.height(24.dp))
                VideoEnhancerCard(context = context)

                Spacer(modifier = Modifier.height(32.dp))
            }

            // --- 修改開始：更新 Product Roadmap 區塊使用 GitHub API 狀態 ---
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Product Roadmap (GitHub)", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Box(modifier = Modifier.background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 4.dp)) {
                        Text("LIVE SYNC", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                if (githubCommits == null) {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TechCyan)
                    }
                } else if (githubCommits!!.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("目前無更新紀錄或無法連線", color = Color.Gray, fontSize = 14.sp)
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        githubCommits!!.forEachIndexed { index, commit ->
                            RoadmapTimelineItem(
                                icon = Icons.Default.Code, // 替換為 Code 圖標更符合 Commit 情境
                                iconColor = TechCyan,
                                title = commit.message,
                                badgeText = "Commit: ${commit.sha}",
                                badgeColor = TechCyan,
                                description = "更新時間: ${commit.dateStr}",
                                isLast = index == githubCommits!!.lastIndex,
                                onClick = { uriHandler.openUri(commit.htmlUrl) } // 點擊跳轉 GitHub
                            )
                        }
                    }
                }
            }
            // --- 修改結束 ---
        }

        // --- Floating Action Button ---
        FloatingActionButton(
            onClick = {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:your_email@example.com")
                    putExtra(Intent.EXTRA_SUBJECT, "[MyVideoFactory] Feature Request / Bug Report")
                }
                context.startActivity(Intent.createChooser(intent, "Send Email"))
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 24.dp),
            containerColor = TechCyan,
            contentColor = TechDarkBackground
        ) {
            Icon(Icons.Default.Add, contentDescription = "Suggest Feature", modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
fun ResourceCard(modifier: Modifier = Modifier, title: String, subtitle: String, actionText: String, icon: ImageVector, themeColor: Color, onClick: () -> Unit) {
    Card(modifier = modifier.clickable(onClick = onClick).border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp)), colors = CardDefaults.cardColors(containerColor = TechCardDark), shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(modifier = Modifier.size(40.dp).background(themeColor.copy(alpha = 0.1f), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = themeColor, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(subtitle, color = Color.Gray, fontSize = 11.sp)
            Spacer(modifier = Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(actionText, color = themeColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Default.ArrowForward, contentDescription = null, tint = themeColor, modifier = Modifier.size(12.dp))
            }
        }
    }
}

// --- 修改開始：更新 RoadmapTimelineItem 增加 onClick 點擊跳轉事件 ---
@Composable
fun RoadmapTimelineItem(icon: ImageVector, iconColor: Color, title: String, badgeText: String, badgeColor: Color, description: String, showProgress: Boolean = false, isLast: Boolean = false, onClick: () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable { onClick() } // 綁定點擊事件
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(40.dp)) {
            Box(modifier = Modifier.size(32.dp).background(TechDarkBackground, CircleShape).border(2.dp, iconColor, CircleShape).shadow(if (showProgress) 8.dp else 0.dp, spotColor = iconColor), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(16.dp))
            }
            if (!isLast) { Box(modifier = Modifier.width(2.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.1f))) }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(bottom = 32.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.background(badgeColor.copy(alpha = 0.2f), RoundedCornerShape(4.dp)).border(1.dp, badgeColor.copy(alpha = 0.4f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                    Text(badgeText, color = badgeColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(description, color = Color.Gray, fontSize = 13.sp, lineHeight = 20.sp)
            if (showProgress) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(modifier = Modifier.fillMaxWidth().height(6.dp).background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(3.dp))) {
                    Box(modifier = Modifier.fillMaxWidth(0.66f).height(6.dp).background(TechCyan, RoundedCornerShape(3.dp)).shadow(4.dp, spotColor = TechCyan))
                }
            }
        }
    }
}
// --- 修改結束 ---

// =========================================================================
// 全域單例：包含手動下載按鈕機制
// =========================================================================
sealed class UpscalerState {
    object Idle : UpscalerState()
    object Uploading : UpscalerState()
    data class Processing(val progress: Float, val currentFrame: Int, val totalFrame: Int, val logText: String) : UpscalerState()
    data class ReadyToDownload(val filename: String, val downloadUrl: String) : UpscalerState()
    object Downloading : UpscalerState()
    data class Success(val path: String) : UpscalerState()
    data class Error(val msg: String) : UpscalerState()
}

object UpscalerManager {
    private val _upscalerState = MutableStateFlow<UpscalerState>(UpscalerState.Idle)
    val upscalerState = _upscalerState.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun startEnhance(context: Context, baseUrl: String, uri: Uri) {
        _upscalerState.value = UpscalerState.Uploading
        scope.launch {
            try {
                val tempFile = File(context.cacheDir, "upload_temp.mp4")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tempFile.outputStream().use { output -> input.copyTo(output) }
                }

                val urlStr = if (baseUrl.endsWith("/")) "${baseUrl}upload_and_enhance/" else "$baseUrl/upload_and_enhance/"
                val url = URL(urlStr)
                val boundary = "----WebKitFormBoundary" + System.currentTimeMillis()
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")

                DataOutputStream(connection.outputStream).use { outputStream ->
                    outputStream.writeBytes("--$boundary\r\n")
                    outputStream.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"${tempFile.name}\"\r\n")
                    outputStream.writeBytes("Content-Type: video/mp4\r\n\r\n")
                    FileInputStream(tempFile).use { fileInput -> fileInput.copyTo(outputStream) }
                    outputStream.writeBytes("\r\n--$boundary--\r\n")
                    outputStream.flush()
                }

                if (connection.responseCode != 200) {
                    _upscalerState.value = UpscalerState.Error("伺服器錯誤: ${connection.responseCode}")
                    return@launch
                }

                val responseString = connection.inputStream.bufferedReader().readText()
                val jsonObject = JSONObject(responseString)
                val filename = jsonObject.getString("filename")

                _upscalerState.value = UpscalerState.Processing(0f, 0, 0, "等待伺服器回應...")

                val downloadUrlStr = if (baseUrl.endsWith("/")) "${baseUrl}download/$filename" else "$baseUrl/download/$filename"
                val statusUrlStr = if (baseUrl.endsWith("/")) "${baseUrl}status/" else "$baseUrl/status/"

                while (true) {
                    delay(1500)

                    try {
                        val statusConn = URL(statusUrlStr).openConnection() as HttpURLConnection
                        statusConn.requestMethod = "GET"
                        if (statusConn.responseCode == 200) {
                            val statusString = statusConn.inputStream.bufferedReader().readText()
                            val statusJson = JSONObject(statusString)
                            val total = statusJson.optInt("total_frames", 0)
                            val current = statusJson.optInt("current_frames", 0)
                            val logs = statusJson.optString("logs", "")

                            val progress = if (total > 0) (current.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                            _upscalerState.value = UpscalerState.Processing(progress, current, total, logs)
                        }
                        statusConn.disconnect()
                    } catch (e: Exception) { e.printStackTrace() }

                    val checkConn = URL(downloadUrlStr).openConnection() as HttpURLConnection
                    checkConn.requestMethod = "GET"

                    if (checkConn.responseCode == 200 && checkConn.contentType?.contains("video") == true) {
                        checkConn.disconnect()
                        withContext(Dispatchers.Main) {
                            _upscalerState.value = UpscalerState.ReadyToDownload(filename, downloadUrlStr)
                        }
                        break
                    } else {
                        checkConn.disconnect()
                        continue
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                _upscalerState.value = UpscalerState.Error(e.localizedMessage ?: "未知錯誤發生")
            }
        }
    }

    fun downloadFinishedVideo(filename: String, downloadUrl: String) {
        _upscalerState.value = UpscalerState.Downloading
        scope.launch {
            try {
                val conn = URL(downloadUrl).openConnection() as HttpURLConnection
                conn.requestMethod = "GET"

                if (conn.responseCode == 200) {
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "MyVideoFactory")
                    if (!dir.exists()) dir.mkdirs()

                    val resultFile = File(dir, "Enhanced_$filename")
                    FileOutputStream(resultFile).use { out ->
                        conn.inputStream.use { it.copyTo(out) }
                    }
                    withContext(Dispatchers.Main) { _upscalerState.value = UpscalerState.Success(resultFile.absolutePath) }
                } else {
                    withContext(Dispatchers.Main) { _upscalerState.value = UpscalerState.Error("下載失敗") }
                }
                conn.disconnect()
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { _upscalerState.value = UpscalerState.Error(e.localizedMessage ?: "下載錯誤") }
            }
        }
    }

    fun reset() {
        _upscalerState.value = UpscalerState.Idle
    }
}

// =========================================================================
// AI 畫質提升控制卡片 UI
// =========================================================================
@Composable
fun VideoEnhancerCard(context: Context) {
    val settingsManager = remember { com.stevedaydream.promptassistant.data.SettingsManager(context) }
    val serverUrl by settingsManager.upscalerServerUrlFlow.collectAsState(initial = "https://")

    val upscalerState by UpscalerManager.upscalerState.collectAsState()

    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var showLogs by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedVideoUri = uri
    }

    Card(
        modifier = Modifier.fillMaxWidth().border(1.dp, TechCyan.copy(alpha = 0.3f), RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = TechCardDark),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.HighQuality, contentDescription = null, tint = TechCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text("AI 畫質提升 (RTX 5070 Ti)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("將影片傳送至本地伺服器，使用 Real-ESRGAN 模型進行無損畫質提升。", color = Color.Gray, fontSize = 12.sp, lineHeight = 18.sp)

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = serverUrl,
                onValueChange = { newUrl ->
                    coroutineScope.launch { settingsManager.saveUpscalerServerUrl(newUrl) }
                },
                placeholder = { Text("Cloudflare 網址 (如 https://xxx.trycloudflare.com)", color = Color.DarkGray, fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TechCyan,
                    unfocusedBorderColor = TechBorderDark,
                    focusedContainerColor = TechDarkSurface,
                    unfocusedContainerColor = TechDarkSurface,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = {
                    if (serverUrl.isNotBlank() && serverUrl.startsWith("http")) {
                        val urlStr = if (serverUrl.endsWith("/")) "${serverUrl}compare" else "$serverUrl/compare"
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(urlStr))
                        context.startActivity(intent)
                    } else {
                        Toast.makeText(context, "請先輸入有效的伺服器網址", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TechCyan),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechCyan.copy(alpha = 0.5f)),
            ) {
                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("開啟畫質對比實驗室 (Web)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = { videoPickerLauncher.launch("video/*") },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorderLight),
            ) {
                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (selectedVideoUri != null) "已選擇影片準備就緒" else "選擇手機內的影片", fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (val state = upscalerState) {
                is UpscalerState.Idle, is UpscalerState.Error -> {
                    if (state is UpscalerState.Error) {
                        Text("錯誤: ${state.msg}", color = TechDanger, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Button(
                        onClick = {
                            if (selectedVideoUri != null && serverUrl.isNotBlank() && serverUrl.startsWith("http")) {
                                UpscalerManager.startEnhance(context.applicationContext, serverUrl, selectedVideoUri!!)
                            } else {
                                Toast.makeText(context, "請輸入正確的伺服器網址並選擇影片", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = TechCyan),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("開始上傳並提升畫質", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
                is UpscalerState.Uploading -> {
                    LinearProgressIndicator(color = TechCyan, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("⬆️ 正在將影片推播至伺服器...", color = TechCyan, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
                is UpscalerState.Processing -> {
                    val animatedProgress by animateFloatAsState(targetValue = state.progress)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("AI 運算進度", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("${(state.progress * 100).toInt()}% (${state.currentFrame} / ${state.totalFrame} 幀)", color = TechCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    LinearProgressIndicator(
                        progress = animatedProgress,
                        color = TechCyan,
                        trackColor = TechBorderDark,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = { showLogs = !showLogs },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray),
                        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorderLight),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(if (showLogs) "隱藏終端機日誌" else "顯示終端機日誌", fontSize = 11.sp)
                    }

                    if (showLogs && state.logText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val scrollState = rememberScrollState()
                        LaunchedEffect(state.logText) {
                            scrollState.scrollTo(scrollState.maxValue)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .background(Color(0xFF1E1E1E), RoundedCornerShape(8.dp))
                                .border(1.dp, Color.DarkGray, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Text(
                                text = state.logText,
                                color = Color(0xFF00FF00),
                                fontSize = 10.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                modifier = Modifier.verticalScroll(scrollState).fillMaxWidth()
                            )
                        }
                    }
                }
                is UpscalerState.ReadyToDownload -> {
                    Button(
                        onClick = { UpscalerManager.downloadFinishedVideo(state.filename, state.downloadUrl) },
                        modifier = Modifier.fillMaxWidth().height(56.dp).shadow(8.dp, spotColor = Color(0xFF10B981)),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("雲端處理完畢！點擊下載影片", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }

                is UpscalerState.Downloading -> {
                    LinearProgressIndicator(color = TechCyan, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("⬇️ 正在將高畫質影片下載至手機...", color = TechCyan, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
                is UpscalerState.Success -> {
                    Row(modifier = Modifier.fillMaxWidth().background(Color(0xFF10B981).copy(alpha = 0.1f), RoundedCornerShape(8.dp)).border(1.dp, Color(0xFF10B981).copy(alpha = 0.3f), RoundedCornerShape(8.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF10B981))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("畫質提升完成！已存入設備", color = Color(0xFF10B981), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(state.path, color = Color.Gray, fontSize = 10.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            UpscalerManager.reset()
                            selectedVideoUri = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray),
                        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorderLight),
                    ) {
                        Text("處理下一支影片", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}