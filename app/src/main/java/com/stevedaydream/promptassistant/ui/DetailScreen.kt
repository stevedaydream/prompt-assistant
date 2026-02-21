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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.stevedaydream.promptassistant.api.GeminiApiManager
import com.stevedaydream.promptassistant.api.YouTubeApiManager
import com.stevedaydream.promptassistant.data.AppDatabase
import com.stevedaydream.promptassistant.data.PromptEntity
import com.stevedaydream.promptassistant.data.SettingsManager
import com.stevedaydream.promptassistant.service.FloatingScreenshotService
import com.stevedaydream.promptassistant.ui.theme.*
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
    val aiModels = listOf("Google Veo 3", "Sora 2")
    var selectedModel by remember { mutableStateOf(aiModels[0]) }
    var targetScreenshotCount by remember { mutableStateOf(4f) }

    var rawAiResponse by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }

    val localImagePaths by ScreenshotStore.capturedImagePaths.collectAsState()

    LaunchedEffect(videoId) { ScreenshotStore.clear() }

    val mediaProjectionManager = remember { context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager }

    val screenCaptureLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && result.data != null) {
            startSmartScreenshotFlow(context, targetScreenshotCount.toInt(), videoDuration, videoId, result.resultCode, result.data!!)
        } else { Toast.makeText(context, "必須允許螢幕擷取才能截圖喔！", Toast.LENGTH_SHORT).show() }
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.StartActivityForResult()) {
        if (Settings.canDrawOverlays(context)) { screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent()) }
        else { Toast.makeText(context, "需要懸浮窗權限才能在 YouTube 顯示截圖按鈕", Toast.LENGTH_SHORT).show() }
    }

    Box(modifier = Modifier.fillMaxSize().background(TechDarkBackground)) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 100.dp)) { // 底部留白給固定按鈕

            // --- Top Navigation ---
            Row(modifier = Modifier.fillMaxWidth().background(TechDarkBackground.copy(alpha = 0.9f)).padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackClick) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.Gray) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("WORKSPACE", color = TechCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("ID: #${videoId.take(6).uppercase()}", color = Color.DarkGray, fontSize = 10.sp)
                }
                IconButton(onClick = { /* Menu */ }) { Icon(Icons.Default.MoreVert, contentDescription = "Menu", tint = Color.Gray) }
            }
            Divider(color = TechBorderDark)

            Column(modifier = Modifier.padding(16.dp)) {
                // --- Video Info ---
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Text(videoTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(modifier = Modifier.background(TechCardLight, RoundedCornerShape(4.dp)).border(1.dp, TechBorderLight, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Timer, contentDescription = null, tint = TechCyan, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(String.format("%02d:%02ds", videoDuration / 60, videoDuration % 60), color = TechCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Source: YouTube Shorts", color = Color.Gray, fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.height(24.dp))

                // --- Smart Capture Section ---
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("SMART CAPTURE", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Frame Count: ${targetScreenshotCount.toInt()}", color = TechCyan, fontSize = 10.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))

                // Slider & Button Card
                Card(colors = CardDefaults.cardColors(containerColor = TechCardDark.copy(alpha = 0.4f)), border = androidx.compose.foundation.BorderStroke(1.dp, TechCyan.copy(alpha = 0.1f)), shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Slider(
                            value = targetScreenshotCount, onValueChange = { targetScreenshotCount = it },
                            valueRange = 1f..9f, steps = 7,
                            colors = SliderDefaults.colors(thumbColor = TechCyan, activeTrackColor = TechCyan.copy(alpha = 0.5f), inactiveTrackColor = TechBorderDark)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                if (!Settings.canDrawOverlays(context)) {
                                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                    overlayPermissionLauncher.launch(intent)
                                } else { screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent()) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = TechCyan.copy(alpha = 0.1f)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, TechCyan.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.ScreenshotMonitor, contentDescription = null, tint = TechCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Launch YouTube Smart Capture", color = TechCyan)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Image Grid
                val gridItems = (0 until targetScreenshotCount.toInt()).toList()
                Column {
                    gridItems.chunked(3).forEach { rowItems ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            rowItems.forEach { index ->
                                val hasImage = index < localImagePaths.size
                                Box(
                                    modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp))
                                        .background(if (hasImage) TechCardDark else TechDarkSurface)
                                        .border(1.dp, if (hasImage) TechBorderLight else TechBorderDark, RoundedCornerShape(8.dp))
                                        .clickable(enabled = hasImage) { previewImagePath = localImagePaths[index] },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (hasImage) {
                                        AsyncImage(model = localImagePaths[index], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().padding(1.dp).clip(RoundedCornerShape(7.dp)))
                                        IconButton(
                                            onClick = { ScreenshotStore.removePath(localImagePaths[index]) },
                                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                        ) { Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(12.dp)) }
                                    } else {
                                        Icon(Icons.Default.Add, contentDescription = "Empty Slot", tint = TechBorderLight, modifier = Modifier.size(24.dp))
                                    }
                                }
                            }
                            repeat(3 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // --- Model Selection ---
                Text("MODEL SELECTION", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    aiModels.forEach { model ->
                        val isSelected = selectedModel == model
                        val isVeo = model.contains("Veo")
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) TechCyan.copy(alpha = 0.1f) else TechCardDark)
                                .border(1.dp, if (isSelected) TechCyan.copy(alpha = 0.4f) else TechBorderLight, RoundedCornerShape(12.dp))
                                .clickable { selectedModel = model }.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(40.dp).background(if (isSelected) TechCyan.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f), CircleShape), contentAlignment = Alignment.Center) {
                                Icon(if(isVeo) Icons.Default.Videocam else Icons.Default.SmartToy, contentDescription = null, tint = if (isSelected) TechCyan else Color.White)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(model, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(if(isVeo) "Standard Quality • Fast" else "Cinematic 4K • High Detail", color = if(isSelected) TechCyan.copy(alpha=0.8f) else Color.Gray, fontSize = 10.sp)
                            }
                            RadioButton(selected = isSelected, onClick = { selectedModel = model }, colors = RadioButtonDefaults.colors(selectedColor = TechCyan, unselectedColor = Color.Gray))
                        }
                    }
                }

                if(rawAiResponse.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    ResultSection(title = "AI 生成結果", content = rawAiResponse, context = context)
                }
            }
        }

        // --- Sticky Bottom Action Area ---
        Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(colors = listOf(Color.Transparent, TechDarkBackground, TechDarkBackground))).padding(16.dp)) {
            Button(
                onClick = {
                    if (savedApiKey.isBlank() || savedYouTubeApiKey.isBlank()) { Toast.makeText(context, "請確認 API Keys 已設定", Toast.LENGTH_SHORT).show(); return@Button }
                    isGenerating = true
                    coroutineScope.launch(Dispatchers.IO) {
                        withContext(Dispatchers.Main) { rawAiResponse = "正在彙整資料並呼叫 AI..." }
                        val fullVideoContext = youtubeApiManager.getVideoDetailContext(savedYouTubeApiKey, videoId)
                        val existingThemesString = promptDao.getAllPrompts().flatMap { it.themes.split(",") }.map { it.trim() }.filter { it.isNotEmpty() }.toSet().joinToString(", ")
                        val bitmaps = localImagePaths.mapNotNull { BitmapFactory.decodeFile(it) }

                        val result = geminiApiManager.generateVideoStrategyAndPrompts(savedApiKey, fullVideoContext, targetScreenshotCount.toInt(), selectedModel, existingThemesString, similarityRule, bitmaps)
                        withContext(Dispatchers.Main) { rawAiResponse = result; isGenerating = false }

                        // 自動存入資料庫
                        if (!result.startsWith("生成失敗") && !result.startsWith("API")) {
                            val extractedTitle = Regex("""【影片標題】([\s\S]*?)(?=【|$)""").find(result)?.groupValues?.get(1)?.trim() ?: "AI 生成"
                            val extractedStoryboard = Regex("""【分鏡提示詞】([\s\S]*?)(?=【|$)""").find(result)?.groupValues?.get(1)?.trim() ?: result
                            val extractedScript = Regex("""【劇本提示詞】([\s\S]*?)(?=【|$)""").find(result)?.groupValues?.get(1)?.trim() ?: ""
                            val extractedDesc = Regex("""【影片說明】([\s\S]*?)(?=【|$)""").find(result)?.groupValues?.get(1)?.trim() ?: ""
                            val extractedHash = Regex("""【Hashtags】([\s\S]*?)(?=【|$)""").find(result)?.groupValues?.get(1)?.trim() ?: ""
                            val extractedThemes = Regex("""【核心主題標籤】([\s\S]*?)(?=【|$)""").find(result)?.groupValues?.get(1)?.trim() ?: "未分類"

                            if (promptDao.checkDuplicate(extractedStoryboard) == 0) {
                                promptDao.insertPrompt(PromptEntity(originalVideoId = videoId, storyboardPrompt = extractedStoryboard, scriptPrompt = extractedScript, title = extractedTitle, description = extractedDesc, hashtags = extractedHash, themes = extractedThemes, imagePaths = localImagePaths.joinToString(",")))
                                withContext(Dispatchers.Main) { Toast.makeText(context, "成功儲存至資料庫！", Toast.LENGTH_SHORT).show() }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp).shadow(16.dp, spotColor = TechCyan, ambientColor = TechCyan),
                colors = ButtonDefaults.buttonColors(containerColor = TechCyan),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isGenerating) "GENERATING..." else "1-CLICK AI GENERATE", color = Color.Black, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
            }
        }
    }

    // --- Manual Crop Dialog (保持原本強大的 Canvas 裁切邏輯，但改為深色風格) ---
    if (previewImagePath != null) {
        Dialog(onDismissRequest = { previewImagePath = null }) {
            Card(modifier = Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = TechCardDark)) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("手動裁切去雜訊", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))
                    var imgRatio by remember { mutableStateOf(1f) }
                    LaunchedEffect(previewImagePath) {
                        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(previewImagePath, options)
                        if (options.outHeight > 0) imgRatio = options.outWidth.toFloat() / options.outHeight.toFloat()
                    }
                    var cropXRange by remember { mutableStateOf(0f..1f) }
                    var cropYRange by remember { mutableStateOf(0f..1f) }

                    Box(modifier = Modifier.fillMaxWidth().aspectRatio(imgRatio).clip(RoundedCornerShape(8.dp))) {
                        AsyncImage(model = previewImagePath, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width; val h = size.height
                            val l = w * cropXRange.start; val r = w * cropXRange.endInclusive
                            val t = h * cropYRange.start; val b = h * cropYRange.endInclusive
                            drawRect(Color.Black.copy(alpha=0.6f), Offset(0f,0f), Size(w,t))
                            drawRect(Color.Black.copy(alpha=0.6f), Offset(0f,b), Size(w,h-b))
                            drawRect(Color.Black.copy(alpha=0.6f), Offset(0f,t), Size(l,b-t))
                            drawRect(Color.Black.copy(alpha=0.6f), Offset(r,t), Size(w-r,b-t))
                            drawRect(Color.Red, Offset(l,t), Size(r-l,b-t), style = Stroke(6f))
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("水平保留 (左右)", color = Color.Gray, fontSize = 12.sp); RangeSlider(value = cropXRange, onValueChange = { cropXRange = it }, colors = SliderDefaults.colors(thumbColor = TechCyan, activeTrackColor = TechCyan))
                    Text("垂直保留 (上下)", color = Color.Gray, fontSize = 12.sp); RangeSlider(value = cropYRange, onValueChange = { cropYRange = it }, colors = SliderDefaults.colors(thumbColor = TechCyan, activeTrackColor = TechCyan))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { previewImagePath = null }) { Text("Cancel", color = Color.Gray) }
                        Button(onClick = {
                            coroutineScope.launch(Dispatchers.IO) {
                                val original = BitmapFactory.decodeFile(previewImagePath)
                                val x = (original.width * cropXRange.start).toInt().coerceIn(0, original.width)
                                val y = (original.height * cropYRange.start).toInt().coerceIn(0, original.height)
                                val w = (original.width * (cropXRange.endInclusive - cropXRange.start)).toInt().coerceAtLeast(1)
                                val h = (original.height * (cropYRange.endInclusive - cropYRange.start)).toInt().coerceAtLeast(1)
                                val safeW = if (x + w > original.width) original.width - x else w
                                val safeH = if (y + h > original.height) original.height - y else h
                                val cropped = Bitmap.createBitmap(original, x, y, safeW, safeH)
                                val newFile = File(context.cacheDir, "crop_${System.currentTimeMillis()}.jpg")
                                FileOutputStream(newFile).use { cropped.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                                withContext(Dispatchers.Main) {
                                    ScreenshotStore.replacePath(previewImagePath!!, newFile.absolutePath)
                                    previewImagePath = null
                                }
                            }
                        }, colors = ButtonDefaults.buttonColors(containerColor = TechCyan)) { Text("Save Crop", color = Color.Black) }
                    }
                }
            }
        }
    }
}

// ResultSection 保持不變，可沿用或稍作顏色調整
@Composable
fun ResultSection(title: String, content: String, context: Context) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), colors = CardDefaults.cardColors(containerColor = TechCardLight)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TechCyan)
                OutlinedButton(onClick = { copyToClipboard(context, title, content) }) { Text("一鍵複製整段", color = Color.White) }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(content, style = MaterialTheme.typography.bodyMedium, color = Color.LightGray)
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
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) { context.startForegroundService(serviceIntent) } else { context.startService(serviceIntent) }
    val ytIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$videoId"))
    ytIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY)
    try { context.startActivity(ytIntent) } catch (e: Exception) { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY) }) }
}