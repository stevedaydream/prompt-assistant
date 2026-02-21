// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/HistoryDetailScreen.kt
package com.stevedaydream.promptassistant.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stevedaydream.promptassistant.api.GeminiApiManager
import com.stevedaydream.promptassistant.data.AppDatabase
import com.stevedaydream.promptassistant.data.PromptEntity
import com.stevedaydream.promptassistant.data.SettingsManager
import com.stevedaydream.promptassistant.ui.theme.*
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
        Box(modifier = Modifier.fillMaxSize().background(TechDarkBackground), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = TechCyan)
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(TechDarkBackground)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 100.dp) // 底部留白給固定儲存按鈕
        ) {
            // --- Top Navigation ---
            Row(
                modifier = Modifier.fillMaxWidth().background(TechDarkBackground.copy(alpha = 0.9f)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.Gray)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("EDIT DETAILS", color = TechCyan, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("ID: #${promptId}", color = Color.DarkGray, fontSize = 10.sp)
                }
            }
            Divider(color = TechBorderDark)

            Column(modifier = Modifier.padding(16.dp)) {

                // --- 主題標籤 (Theme Badge) ---
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("INDEX / THEME", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(modifier = Modifier.background(TechCyan.copy(alpha = 0.1f), RoundedCornerShape(4.dp)).border(1.dp, TechCyan.copy(alpha = 0.3f), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Text(currentEntity!!.themes, color = TechCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))

                if (isOptimizing) {
                    LinearProgressIndicator(color = TechCyan, trackColor = TechBorderDark, modifier = Modifier.fillMaxWidth().height(2.dp))
                    Text("AI 正在發揮創意重寫中...", color = TechCyan, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // --- 各個編輯欄位 ---
                FieldSection(
                    label = "YouTube 標題",
                    value = titleText,
                    onValueChange = { titleText = it },
                    onOptimizeClick = { optimizeSpecificField("YouTube 影片標題", titleText) { titleText = it } }
                )

                FieldSection(
                    label = "Hashtags (#標籤)",
                    value = hashtagsText,
                    onValueChange = { hashtagsText = it },
                    onOptimizeClick = { optimizeSpecificField("爆款 Hashtags", hashtagsText) { hashtagsText = it } }
                )

                FieldSection(
                    label = "影片說明內容",
                    value = descriptionText,
                    onValueChange = { descriptionText = it },
                    minLines = 3,
                    onOptimizeClick = { optimizeSpecificField("YouTube 影片說明文案", descriptionText) { descriptionText = it } }
                )

                FieldSection(
                    label = "分鏡圖 Prompts (Midjourney/Veo 適用)",
                    value = storyboardText,
                    onValueChange = { storyboardText = it },
                    minLines = 5,
                    onOptimizeClick = { optimizeSpecificField("影片分鏡與畫面描述 Prompts", storyboardText) { storyboardText = it } }
                )

                FieldSection(
                    label = "劇本與旁白",
                    value = scriptText,
                    onValueChange = { scriptText = it },
                    minLines = 4,
                    onOptimizeClick = { optimizeSpecificField("影片劇本與旁白內容", scriptText) { scriptText = it } }
                )
            }
        }

        // --- Sticky Bottom Save Area ---
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(colors = listOf(Color.Transparent, TechDarkBackground, TechDarkBackground)))
                .padding(16.dp)
        ) {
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
                modifier = Modifier.fillMaxWidth().height(56.dp).shadow(12.dp, spotColor = TechCyan, ambientColor = TechCyan),
                colors = ButtonDefaults.buttonColors(containerColor = TechCyan),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Save, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SAVE ALL CHANGES", color = Color.Black, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
            }
        }
    }
}

// 可重複使用的輸入區塊元件 (賽博龐克風格重構)
@Composable
fun FieldSection(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    minLines: Int = 1,
    onOptimizeClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = TechCardDark),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorderDark)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)

                // AI 優化小按鈕 (帶有青色底色的現代感按鈕)
                IconButton(
                    onClick = onOptimizeClick,
                    modifier = Modifier.size(32.dp).background(TechCyan.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                ) {
                    Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = "AI 優化", tint = TechCyan, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            // Text Field
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                minLines = minLines,
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TechCyan,
                    unfocusedBorderColor = TechBorderLight,
                    cursorColor = TechCyan,
                    focusedContainerColor = TechDarkSurface,
                    unfocusedContainerColor = TechDarkSurface
                ),
                shape = RoundedCornerShape(8.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Copy Button
            val context = LocalContext.current
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(
                    onClick = { copyToClipboard(context, label, value) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorderLight),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy", fontSize = 12.sp)
                }
            }
        }
    }
}