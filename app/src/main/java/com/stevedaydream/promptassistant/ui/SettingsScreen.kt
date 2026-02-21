// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/SettingsScreen.kt
package com.stevedaydream.promptassistant.ui

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.stevedaydream.promptassistant.api.DriveBackupManager
import com.stevedaydream.promptassistant.api.GoogleAuthManager
import com.stevedaydream.promptassistant.data.SettingsManager
import com.stevedaydream.promptassistant.ui.theme.*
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

    val driveBackupManager = remember { DriveBackupManager(context) }
    var isBackingUp by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }

    var geminiVisible by remember { mutableStateOf(false) }
    var youtubeVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val account = googleAuthManager.getLastSignedInAccount(context)
        if (account != null) {
            loggedInUser = account.displayName
            loggedInEmail = account.email
        }
    }

    val signInLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.StartActivityForResult()) { result ->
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
        modifier = Modifier.fillMaxSize().background(TechDarkBackground).verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        // --- Header / Profile Section ---
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 24.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(56.dp).clip(CircleShape).background(Color.DarkGray).border(2.dp, TechCyan.copy(alpha = 0.5f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(32.dp))
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(loggedInUser ?: "Guest User", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(loggedInEmail ?: "Sign in to sync data", style = MaterialTheme.typography.bodySmall, color = TechCyan)
                }
            }
            if (loggedInUser != null) {
                OutlinedButton(
                    onClick = { googleAuthManager.signOut { loggedInUser = null; loggedInEmail = null } },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorderLight)
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Logout", fontSize = 10.sp)
                }
            } else {
                Button(onClick = { signInLauncher.launch(googleAuthManager.getSignInIntent()) }, colors = ButtonDefaults.buttonColors(containerColor = TechCyan)) {
                    Text("Login", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        // --- Upgrade to Pro Card ---
        val proGradient = Brush.linearGradient(colors = listOf(TechAccentGold, TechCyan))
        Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(proGradient).padding(1.dp)) {
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Color(0xFF111827).copy(alpha = 0.9f)).padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("PREMIUM PLAN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TechAccentGold, letterSpacing = 1.sp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = TechAccentGold, modifier = Modifier.size(12.dp))
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Upgrade to Pro", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Unlock unlimited AI generation.", fontSize = 12.sp, color = Color.LightGray)
                }
                Button(onClick = { /* TODO: Pro 升級邏輯 */ }, colors = ButtonDefaults.buttonColors(containerColor = Color.White), shape = RoundedCornerShape(8.dp)) {
                    Text("Get Started", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- API Configuration ---
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Api, contentDescription = null, tint = TechCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Text("API Configuration", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(modifier = Modifier.weight(1f))
            Text("How to get keys?", fontSize = 10.sp, color = TechCyan, modifier = Modifier.clickable { uriHandler.openUri("https://aistudio.google.com/app/apikey") })
        }
        Spacer(modifier = Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = TechCardDark), border = androidx.compose.foundation.BorderStroke(1.dp, TechBorderDark), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Gemini Key
                Text("GEMINI API KEY", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray, letterSpacing = 1.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Box(modifier = Modifier.fillMaxWidth().background(TechDarkSurface, RoundedCornerShape(8.dp)).border(1.dp, TechBorderLight, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        BasicTextField(
                            value = geminiApiKey, onValueChange = { coroutineScope.launch { settingsManager.saveGeminiApiKey(it) } },
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp), modifier = Modifier.weight(1f), cursorBrush = SolidColor(TechCyan),
                            visualTransformation = if (geminiVisible) VisualTransformation.None else PasswordVisualTransformation()
                        )
                        Icon(if (geminiVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp).clickable { geminiVisible = !geminiVisible })
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                // YouTube Key
                Text("YOUTUBE DATA API", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray, letterSpacing = 1.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Box(modifier = Modifier.fillMaxWidth().background(TechDarkSurface, RoundedCornerShape(8.dp)).border(1.dp, TechBorderLight, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VideoSettings, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        BasicTextField(
                            value = youtubeApiKey, onValueChange = { coroutineScope.launch { settingsManager.saveYouTubeApiKey(it) } },
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp), modifier = Modifier.weight(1f), cursorBrush = SolidColor(TechCyan),
                            visualTransformation = if (youtubeVisible) VisualTransformation.None else PasswordVisualTransformation()
                        )
                        Icon(if (youtubeVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp).clickable { youtubeVisible = !youtubeVisible })
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- Cloud Sync ---
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CloudSync, contentDescription = null, tint = TechCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Cloud Sync", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = TechCardDark), border = androidx.compose.foundation.BorderStroke(1.dp, TechBorderDark), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                if (isBackingUp || isRestoring) {
                    LinearProgressIndicator(color = TechCyan, modifier = Modifier.fillMaxWidth())
                    Text(if (isBackingUp) "Backing up to Drive..." else "Restoring data...", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                val account = googleAuthManager.getLastSignedInAccount(context)
                                if (account != null) {
                                    isBackingUp = true
                                    coroutineScope.launch {
                                        val result = driveBackupManager.backupData(account)
                                        isBackingUp = false
                                        Toast.makeText(context, result.getOrNull() ?: "Backup failed", Toast.LENGTH_LONG).show()
                                    }
                                } else { Toast.makeText(context, "Please login first", Toast.LENGTH_SHORT).show() }
                            },
                            modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = TechDarkSurface), border = androidx.compose.foundation.BorderStroke(1.dp, TechBorderLight), shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Backup Now", color = Color.White, fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                val account = googleAuthManager.getLastSignedInAccount(context)
                                if (account != null) {
                                    isRestoring = true
                                    coroutineScope.launch {
                                        val result = driveBackupManager.restoreData(account)
                                        isRestoring = false
                                        if (result.isSuccess) {
                                            Toast.makeText(context, "Restore Success! Restarting...", Toast.LENGTH_LONG).show()
                                            delay(1500)
                                            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                                            intent?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                                            context.startActivity(intent)
                                            exitProcess(0)
                                        } else { Toast.makeText(context, "Restore failed", Toast.LENGTH_LONG).show() }
                                    }
                                } else { Toast.makeText(context, "Please login first", Toast.LENGTH_SHORT).show() }
                            },
                            modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = TechDanger.copy(alpha = 0.1f)), border = androidx.compose.foundation.BorderStroke(1.dp, TechDanger.copy(alpha = 0.3f)), shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, tint = TechDanger, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Restore Data", color = TechDanger, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- Community ---
        Button(
            onClick = { /* TODO: Discord 連結 */ },
            modifier = Modifier.fillMaxWidth().height(64.dp).shadow(8.dp, spotColor = Color(0xFF5865F2)),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5865F2)), shape = RoundedCornerShape(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(40.dp).background(Color.White.copy(alpha = 0.2f), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Forum, contentDescription = null, tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("Join Community", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Get help & share prompts", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                    }
                }
                Icon(Icons.Default.ArrowForward, contentDescription = null, tint = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}