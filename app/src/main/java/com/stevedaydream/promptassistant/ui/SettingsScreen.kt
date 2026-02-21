// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/SettingsScreen.kt
package com.stevedaydream.promptassistant.ui

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.stevedaydream.promptassistant.api.DriveBackupManager
import com.stevedaydream.promptassistant.api.GoogleAuthManager
import com.stevedaydream.promptassistant.data.SettingsManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.system.exitProcess

@Composable
fun SettingsScreen() {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val googleAuthManager = remember { GoogleAuthManager(context) }
    val settingsManager = remember { SettingsManager(context) }

    val geminiApiKey by settingsManager.geminiApiKeyFlow.collectAsState(initial = "")
    val youtubeApiKey by settingsManager.youtubeApiKeyFlow.collectAsState(initial = "")

    var loggedInUser by remember { mutableStateOf<String?>(null) }
    var loggedInEmail by remember { mutableStateOf<String?>(null) }

    var showYouTubeApiGuide by remember { mutableStateOf(false) }
    var showGeminiApiGuide by remember { mutableStateOf(false) }

    val driveBackupManager = remember { DriveBackupManager(context) }

    // --- 修改開始：新增還原狀態 ---
    var isBackingUp by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    // --- 修改結束 ---

    LaunchedEffect(Unit) {
        val account = googleAuthManager.getLastSignedInAccount(context)
        if (account != null) {
            loggedInUser = account.displayName
            loggedInEmail = account.email
        }
    }

    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            val account = googleAuthManager.handleSignInResult(task)
            if (account != null) {
                loggedInUser = account.displayName
                loggedInEmail = account.email
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("系統設定", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(24.dp))

        // Gemini API 區塊
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Gemini API 封裝區", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = geminiApiKey,
                    onValueChange = { newValue ->
                        coroutineScope.launch { settingsManager.saveGeminiApiKey(newValue) }
                    },
                    label = { Text("請貼上 Gemini API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { uriHandler.openUri("https://aistudio.google.com/app/apikey") }) {
                        Text("前往 Google AI Studio 申請")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = { showGeminiApiGuide = true }) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Gemini 申請教學",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // YouTube API 區塊
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("YouTube API 封裝區", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = youtubeApiKey,
                    onValueChange = { newValue ->
                        coroutineScope.launch { settingsManager.saveYouTubeApiKey(newValue) }
                    },
                    label = { Text("請貼上 YouTube API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { uriHandler.openUri("https://console.cloud.google.com/apis/library/youtube.googleapis.com") }) {
                        Text("前往 Google Cloud Console 申請")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = { showYouTubeApiGuide = true }) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "YouTube 申請教學",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Google 帳號與雲端同步區塊
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Google 帳號與雲端同步區", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))

                if (loggedInUser != null) {
                    Text("已登入：$loggedInUser", style = MaterialTheme.typography.bodyLarge)
                    Text("Email：$loggedInEmail", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            googleAuthManager.signOut {
                                loggedInUser = null
                                loggedInEmail = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("登出帳號")
                    }
                } else {
                    Button(
                        onClick = {
                            val intent = googleAuthManager.getSignInIntent()
                            signInLauncher.launch(intent)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("綁定 Google 帳戶登入")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // --- 修改開始：加入還原按鈕與進度條 ---
                if (isBackingUp || isRestoring) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = if (isBackingUp) "打包壓縮與雲端備份中，請稍候..." else "正在下載並還原資料，請稍候...",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                } else {
                    // 備份按鈕
                    OutlinedButton(
                        onClick = {
                            val account = googleAuthManager.getLastSignedInAccount(context)
                            if (account != null) {
                                isBackingUp = true
                                coroutineScope.launch {
                                    val result = driveBackupManager.backupData(account)
                                    isBackingUp = false
                                    Toast.makeText(context, result.getOrNull() ?: "備份失敗: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                }
                            } else {
                                Toast.makeText(context, "請先綁定 Google 帳戶", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = loggedInUser != null
                    ) {
                        Text("備份 Room 與 API 設定至 Google Drive")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 還原按鈕
                    OutlinedButton(
                        onClick = {
                            val account = googleAuthManager.getLastSignedInAccount(context)
                            if (account != null) {
                                isRestoring = true
                                coroutineScope.launch {
                                    val result = driveBackupManager.restoreData(account)
                                    isRestoring = false
                                    if (result.isSuccess) {
                                        Toast.makeText(context, result.getOrNull(), Toast.LENGTH_LONG).show()
                                        // 強制重啟 App 以載入新的資料庫檔案
                                        delay(1500) // 預留時間讓 Toast 顯示
                                        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                                        intent?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                        exitProcess(0) // 殺掉舊的 Process
                                    } else {
                                        Toast.makeText(context, "還原失敗: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            } else {
                                Toast.makeText(context, "請先綁定 Google 帳戶", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = loggedInUser != null,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error) // 稍微標示顏色
                    ) {
                        Text("從 Google Drive 還原備份 (將會重啟 App)")
                    }
                }
                // --- 修改結束 ---
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }

    // ... (底部的 Alert Dialogs 教學邏輯保持不變) ...
    if (showGeminiApiGuide) {
        AlertDialog(
            onDismissRequest = { showGeminiApiGuide = false },
            title = { Text("Gemini API 申請教學") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("1. 點擊按鈕前往 Google AI Studio。")
                    Text("2. 登入您的 Google 帳號，並同意服務條款。")
                    Text("3. 在左側選單點選「Get API key (取得 API 金鑰)」。")
                    Text("4. 點擊藍色的「Create API key (建立 API 金鑰)」按鈕。")
                    Text("5. 選擇建立新專案或使用現有專案。")
                    Text("6. 複製畫面上彈出的字串，貼回這個 App 的 Gemini 欄位中即可！")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "💡 註：此金鑰會儲存在手機本地。Gemini 部分模型有免費額度，請安心測試。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showGeminiApiGuide = false }) {
                    Text("我瞭解了")
                }
            }
        )
    }

    if (showYouTubeApiGuide) {
        AlertDialog(
            onDismissRequest = { showYouTubeApiGuide = false },
            title = { Text("YouTube API 申請教學") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("1. 點擊旁邊的按鈕前往 Google Cloud Console 網頁。")
                    Text("2. 登入您的 Google 帳號，並同意服務條款。")
                    Text("3. 在頂部導覽列點擊「選取專案」>「新增專案」，輸入任意名稱後點擊「建立」。")
                    Text("4. 專案建立完成後，在搜尋列搜尋「YouTube Data API v3」並點擊進入，按下「啟用」。")
                    Text("5. 啟用後，點擊左側選單的「憑證」。")
                    Text("6. 點擊上方的「建立憑證」> 選擇「API 金鑰」。")
                    Text("7. 複製畫面上彈出的金鑰字串，貼回這個 App 即可完成設定！")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "💡 註：此金鑰僅用於搜尋公開影片，且只會儲存在您的手機本地，非常安全。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showYouTubeApiGuide = false }) {
                    Text("我瞭解了")
                }
            }
        )
    }
}