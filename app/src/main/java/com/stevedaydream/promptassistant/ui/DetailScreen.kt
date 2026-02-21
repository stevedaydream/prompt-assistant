// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/DetailScreen.kt
package com.stevedaydream.promptassistant.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.stevedaydream.promptassistant.api.GeminiApiManager
import com.stevedaydream.promptassistant.api.YouTubeApiManager
import com.stevedaydream.promptassistant.data.AppDatabase
import com.stevedaydream.promptassistant.data.PromptEntity
import com.stevedaydream.promptassistant.data.SettingsManager
import com.stevedaydream.promptassistant.service.FloatingScreenshotService
import com.stevedaydream.promptassistant.utils.ScreenshotStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Composable
fun DetailScreen(videoId: String, videoTitle: String, videoDuration: Int, onBackClick: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val db = remember { AppDatabase.getDatabase(context) }
    val promptDao = db.promptDao()
    val geminiApiManager = remember { GeminiApiManager() }
    val youtubeApiManager = remember { YouTubeApiManager() }
    val settingsManager = remember { SettingsManager(context) }

    val savedApiKey by settingsManager.geminiApiKeyFlow.collectAsState(initial = "")
    val savedYouTubeApiKey by settingsManager.youtubeApiKeyFlow.collectAsState(initial = "")

    var similarityRule by remember { mutableStateOf("請避開上述已存在的主題，發想不同的動作、動物或環境等全新系列，不要有高度重複感。") }
    val aiModels = listOf("Google Veo 3", "Sora 2 (Web)")
    var selectedModel by remember { mutableStateOf(aiModels[0]) }
    var promptCount by remember { mutableStateOf("3") }
    var rawAiResponse by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }

    var targetScreenshotCount by remember { mutableStateOf(6f) }

    var previewImagePath by remember { mutableStateOf<String?>(null) }

    val localImagePaths by ScreenshotStore.capturedImagePaths.collectAsState()

    LaunchedEffect(videoId) {
        ScreenshotStore.clear()
    }

    val mediaProjectionManager = remember { context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && result.data != null) {
            startSmartScreenshotFlow(
                context = context,
                targetCount = targetScreenshotCount.toInt(),
                duration = videoDuration,
                videoId = videoId,
                resultCode = result.resultCode,
                data = result.data!!
            )
        } else {
            Toast.makeText(context, "必須允許螢幕擷取才能截圖喔！", Toast.LENGTH_SHORT).show()
        }
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(context)) {
            screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
        } else {
            Toast.makeText(context, "需要懸浮窗權限才能在 YouTube 上顯示截圖按鈕！", Toast.LENGTH_SHORT).show()
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Button(onClick = onBackClick) { Text("返回搜尋結果") }
        Spacer(modifier = Modifier.height(16.dp))

        Text("分析與模仿生成", style = MaterialTheme.typography.headlineMedium)
        Text("$videoTitle (影片長度: $videoDuration 秒)", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary)
        Spacer(modifier = Modifier.height(16.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("智慧截圖設定", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("目標張數：${targetScreenshotCount.toInt()} 張")
                    Slider(
                        value = targetScreenshotCount,
                        onValueChange = { targetScreenshotCount = it },
                        valueRange = 1f..9f,
                        steps = 7,
                        modifier = Modifier.padding(horizontal = 16.dp).weight(1f)
                    )
                }

                Button(
                    onClick = {
                        if (!Settings.canDrawOverlays(context)) {
                            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                            overlayPermissionLauncher.launch(intent)
                        } else {
                            screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                ) {
                    Text("前往 YouTube 智慧截圖")
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("自助上傳區塊 (${localImagePaths.size}/${targetScreenshotCount.toInt()})", style = MaterialTheme.typography.titleMedium)
                    if (localImagePaths.isNotEmpty()) {
                        TextButton(onClick = { ScreenshotStore.clear() }) {
                            Text("清空截圖", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val gridItems = (0 until targetScreenshotCount.toInt()).toList()
                Column {
                    gridItems.chunked(3).forEach { rowItems ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { index ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.LightGray.copy(alpha = 0.5f))
                                        .clickable(enabled = index < localImagePaths.size) {
                                            previewImagePath = localImagePaths[index]
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (index < localImagePaths.size) {
                                        val currentPath = localImagePaths[index]

                                        AsyncImage(
                                            model = currentPath,
                                            contentDescription = "截圖 ${index + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )

                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.TopEnd
                                        ) {
                                            IconButton(
                                                onClick = { ScreenshotStore.removePath(currentPath) },
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .background(
                                                        color = Color.Black.copy(alpha = 0.5f),
                                                        shape = RoundedCornerShape(bottomStart = 8.dp)
                                                    )
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "刪除此截圖",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }

                                    } else {
                                        Text("截圖 ${index + 1}", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            repeat(3 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = similarityRule, onValueChange = { similarityRule = it },
            label = { Text("內容差異化與相似度規則") }, modifier = Modifier.fillMaxWidth(), minLines = 3
        )
        Spacer(modifier = Modifier.height(16.dp))

        Text("目標生成模型：", style = MaterialTheme.typography.titleMedium)
        Row {
            aiModels.forEach { model ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 16.dp)) {
                    RadioButton(selected = selectedModel == model, onClick = { selectedModel = model })
                    Text(text = model, modifier = Modifier.clickable { selectedModel = model })
                }
            }
        }

        OutlinedTextField(
            value = promptCount, onValueChange = { promptCount = it },
            label = { Text("分鏡圖數量 (預設3)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                if (savedApiKey.isBlank()) { Toast.makeText(context, "請輸入 Gemini API Key", Toast.LENGTH_SHORT).show(); return@Button }
                if (savedYouTubeApiKey.isBlank()) { Toast.makeText(context, "請輸入 YouTube API Key", Toast.LENGTH_SHORT).show(); return@Button }

                isGenerating = true

                coroutineScope.launch(Dispatchers.IO) {
                    withContext(Dispatchers.Main) { rawAiResponse = "正在爬取 YouTube 影片說明與關鍵字..." }
                    val fullVideoContext = youtubeApiManager.getVideoDetailContext(savedYouTubeApiKey, videoId)

                    withContext(Dispatchers.Main) { rawAiResponse = "正在彙整歷史主題 Index 並呼叫 AI 中..." }
                    val existingData = promptDao.getAllPrompts()
                    val existingThemesString = existingData.flatMap { it.themes.split(",") }.map { it.trim() }.filter { it.isNotEmpty() }.toSet().joinToString(", ")

                    val bitmaps = localImagePaths.mapNotNull { path -> BitmapFactory.decodeFile(path) }

                    val result = geminiApiManager.generateVideoStrategyAndPrompts(
                        apiKey = savedApiKey,
                        videoContext = fullVideoContext,
                        promptCount = promptCount.toIntOrNull() ?: 3,
                        targetModel = selectedModel,
                        existingThemes = existingThemesString,
                        similarityRule = similarityRule,
                        images = bitmaps
                    )

                    withContext(Dispatchers.Main) {
                        rawAiResponse = result
                        isGenerating = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isGenerating) "AI 視覺與語意分析生成中..." else "一鍵結合截圖分析並生成")
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (rawAiResponse.isNotEmpty() && !rawAiResponse.startsWith("正在")) {
            ResultSection(title = "AI 生成結果", content = rawAiResponse, context = context)

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    coroutineScope.launch(Dispatchers.IO) {
                        val extractedTitle = Regex("""【影片標題】([\s\S]*?)(?=【|$)""").find(rawAiResponse)?.groupValues?.get(1)?.trim() ?: "AI 綜合生成"
                        val extractedStoryboard = Regex("""【分鏡提示詞】([\s\S]*?)(?=【|$)""").find(rawAiResponse)?.groupValues?.get(1)?.trim() ?: rawAiResponse
                        val extractedScript = Regex("""【劇本提示詞】([\s\S]*?)(?=【|$)""").find(rawAiResponse)?.groupValues?.get(1)?.trim() ?: ""
                        val extractedDesc = Regex("""【影片說明】([\s\S]*?)(?=【|$)""").find(rawAiResponse)?.groupValues?.get(1)?.trim() ?: ""
                        val extractedHash = Regex("""【Hashtags】([\s\S]*?)(?=【|$)""").find(rawAiResponse)?.groupValues?.get(1)?.trim() ?: ""
                        val extractedThemes = Regex("""【核心主題標籤】([\s\S]*?)(?=【|$)""").find(rawAiResponse)?.groupValues?.get(1)?.trim() ?: "未分類"

                        val duplicateCount = promptDao.checkDuplicate(extractedStoryboard)

                        if (duplicateCount > 0) {
                            withContext(Dispatchers.Main) { Toast.makeText(context, "資料庫已存在相同的分鏡提示詞，已過濾！", Toast.LENGTH_SHORT).show() }
                        } else {
                            val newPrompt = PromptEntity(
                                originalVideoId = videoId, storyboardPrompt = extractedStoryboard, scriptPrompt = extractedScript,
                                title = extractedTitle, description = extractedDesc, hashtags = extractedHash, themes = extractedThemes,
                                imagePaths = localImagePaths.joinToString(",")
                            )
                            promptDao.insertPrompt(newPrompt)
                            withContext(Dispatchers.Main) { Toast.makeText(context, "成功儲存！已建立標籤索引：$extractedThemes", Toast.LENGTH_LONG).show() }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) { Text("儲存至本地資料庫 (包含圖片)") }
        }
    }

    if (previewImagePath != null) {
        Dialog(onDismissRequest = { previewImagePath = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("手動裁切去雜訊", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))

                    var imgRatio by remember { mutableStateOf(1f) }
                    LaunchedEffect(previewImagePath) {
                        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(previewImagePath, options)
                        if (options.outHeight > 0) {
                            imgRatio = options.outWidth.toFloat() / options.outHeight.toFloat()
                        }
                    }

                    var cropXRange by remember { mutableStateOf(0f..1f) }
                    var cropYRange by remember { mutableStateOf(0f..1f) }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(imgRatio)
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        AsyncImage(
                            model = previewImagePath,
                            contentDescription = "Preview Image",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val width = size.width
                            val height = size.height
                            val left = width * cropXRange.start
                            val right = width * cropXRange.endInclusive
                            val top = height * cropYRange.start
                            val bottom = height * cropYRange.endInclusive

                            drawRect(color = Color.Black.copy(alpha = 0.6f), topLeft = Offset(0f, 0f), size = Size(width, top))
                            drawRect(color = Color.Black.copy(alpha = 0.6f), topLeft = Offset(0f, bottom), size = Size(width, height - bottom))
                            drawRect(color = Color.Black.copy(alpha = 0.6f), topLeft = Offset(0f, top), size = Size(left, bottom - top))
                            drawRect(color = Color.Black.copy(alpha = 0.6f), topLeft = Offset(right, top), size = Size(width - right, bottom - top))

                            drawRect(
                                color = Color.Red,
                                topLeft = Offset(left, top),
                                size = Size(right - left, bottom - top),
                                style = Stroke(width = 6f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text("水平保留範圍 (左右裁切)", style = MaterialTheme.typography.bodySmall)
                    RangeSlider(value = cropXRange, onValueChange = { cropXRange = it })

                    Text("垂直保留範圍 (上下裁切)", style = MaterialTheme.typography.bodySmall)
                    RangeSlider(value = cropYRange, onValueChange = { cropYRange = it })

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { previewImagePath = null }) {
                            Text("取消", color = MaterialTheme.colorScheme.secondary)
                        }
                        Button(
                            onClick = {
                                coroutineScope.launch(Dispatchers.IO) {
                                    val original = BitmapFactory.decodeFile(previewImagePath)
                                    val x = (original.width * cropXRange.start).toInt().coerceIn(0, original.width)
                                    val y = (original.height * cropYRange.start).toInt().coerceIn(0, original.height)
                                    val w = (original.width * (cropXRange.endInclusive - cropXRange.start)).toInt().coerceAtLeast(1)
                                    val h = (original.height * (cropYRange.endInclusive - cropYRange.start)).toInt().coerceAtLeast(1)

                                    val safeW = if (x + w > original.width) original.width - x else w
                                    val safeH = if (y + h > original.height) original.height - y else h

                                    val cropped = Bitmap.createBitmap(original, x, y, safeW, safeH)

                                    val newFile = File(context.cacheDir, "manual_crop_${System.currentTimeMillis()}.jpg")
                                    FileOutputStream(newFile).use { out ->
                                        cropped.compress(Bitmap.CompressFormat.JPEG, 90, out)
                                    }

                                    withContext(Dispatchers.Main) {
                                        // --- 修改開始：呼叫 replacePath 保持順序 ---
                                        val oldPath = previewImagePath!!
                                        ScreenshotStore.replacePath(oldPath, newFile.absolutePath)
                                        // --- 修改結束 ---

                                        previewImagePath = null
                                        Toast.makeText(context, "手動裁切已儲存！", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        ) {
                            Text("儲存裁切")
                        }
                    }
                }
            }
        }
    }
}

// 輔助函式保持不變
@Composable
fun ResultSection(title: String, content: String, context: Context) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                OutlinedButton(onClick = { copyToClipboard(context, title, content) }) { Text("一鍵複製整段") }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(content, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clipData = ClipData.newPlainText(label, text)
    clipboardManager.setPrimaryClip(clipData)
}

fun startSmartScreenshotFlow(context: Context, targetCount: Int, duration: Int, videoId: String, resultCode: Int, data: Intent) {
    val serviceIntent = Intent(context, FloatingScreenshotService::class.java).apply {
        putExtra("TARGET_COUNT", targetCount)
        putExtra("DURATION", duration)
        putExtra("RESULT_CODE", resultCode)
        putExtra("RESULT_DATA", data)
    }

    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
        context.startForegroundService(serviceIntent)
    } else {
        context.startService(serviceIntent)
    }

    val ytIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$videoId"))
    ytIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY)
    try {
        context.startActivity(ytIntent)
    } catch (e: Exception) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY)
        })
    }
}