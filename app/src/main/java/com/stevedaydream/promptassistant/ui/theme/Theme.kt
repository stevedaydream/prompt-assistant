// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/theme/Theme.kt
package com.stevedaydream.promptassistant.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// --- 修改開始：套用全新的科技感暗色配色 ---
private val DarkColorScheme = darkColorScheme(
    primary = TechCyan,
    onPrimary = TechDarkBackground,
    primaryContainer = TechCyanDim.copy(alpha = 0.2f),
    onPrimaryContainer = TechCyan,

    secondary = TechBlue,
    onSecondary = TechDarkBackground,

    tertiary = TechPurple,
    onTertiary = TechDarkBackground,

    background = TechDarkBackground,
    onBackground = TextPrimaryDark,

    surface = TechDarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = TechDarkSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,

    error = Color(0xFFEF4444)
)
// --- 修改結束 ---

// --- 修改開始：套用全新的現代感亮色配色 ---
private val LightColorScheme = lightColorScheme(
    primary = TechPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = TechPrimaryLight.copy(alpha = 0.1f),
    onPrimaryContainer = TechPrimaryLight,

    secondary = TechSecondaryLight,
    onSecondary = Color.White,

    tertiary = TechTertiaryLight,
    onTertiary = Color.White,

    background = TechLightBackground,
    onBackground = TextPrimaryLight,

    surface = TechLightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = TechLightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,

    error = Color(0xFFDC2626)
)
// --- 修改結束 ---

@Composable
fun PromptAssistantTheme(
    // --- 修改開始：強制將預設值設為 true，永遠啟用深色科技感主題 ---
    darkTheme: Boolean = true,
    // --- 修改結束 ---

    // 預設關閉動態取色，以確保科技感色彩呈現
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    // 修改狀態列顏色以搭配主題
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}