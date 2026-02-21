// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/theme/Theme.kt
package com.stevedaydream.promptassistant.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// --- 修改開始：套用全新的 MyVideoFactory 科技感配色 ---
private val DarkColorScheme = darkColorScheme(
    primary = TechCyan,
    onPrimary = TechDarkBackground,
    primaryContainer = TechCyanDim.copy(alpha = 0.2f),
    onPrimaryContainer = TechCyan,

    background = TechDarkBackground,
    onBackground = TextPrimaryDark,

    surface = TechDarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = TechCardDark,
    onSurfaceVariant = TextSecondaryDark,

    outline = TechBorderDark,
    error = TechDanger
)
// --- 修改結束 ---

@Composable
fun PromptAssistantTheme(
    darkTheme: Boolean = true, // 強制深色模式
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = DarkColorScheme

    // --- 修改開始：狀態列顏色改為最深的背景色 ---
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = TechDarkBackground.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }
    // --- 修改結束 ---

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}