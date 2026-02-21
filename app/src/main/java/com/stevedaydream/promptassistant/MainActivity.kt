// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/MainActivity.kt
// (保留原本所有的 import，另外新增以下兩個匯入)
package com.stevedaydream.promptassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.NavType
import com.stevedaydream.promptassistant.ui.DetailScreen
import com.stevedaydream.promptassistant.ui.HistoryDetailScreen
import com.stevedaydream.promptassistant.ui.HistoryScreen
import com.stevedaydream.promptassistant.ui.SearchScreen
import com.stevedaydream.promptassistant.ui.SettingsScreen
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    PromptAssistantApp()
                }
            }
        }
    }
}

sealed class BottomNavItem(val route: String, val title: String, val icon: ImageVector) {
    object Search : BottomNavItem("search", "搜尋爆款", Icons.Default.Search)
    object History : BottomNavItem("history", "歷史紀錄", Icons.Default.List)
    object Settings : BottomNavItem("settings", "系統設定", Icons.Default.Settings)
}

@Composable
fun PromptAssistantApp() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomBar = currentRoute == BottomNavItem.Search.route ||
            currentRoute == BottomNavItem.Settings.route ||
            currentRoute == BottomNavItem.History.route

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                BottomNavigationBar(navController = navController, currentRoute = currentRoute)
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomNavItem.Search.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(BottomNavItem.Search.route) {
                // --- 修改開始：導航參數加入 duration ---
                SearchScreen(
                    onVideoClick = { videoId, title, duration ->
                        val encodedTitle = URLEncoder.encode(title, StandardCharsets.UTF_8.toString())
                        navController.navigate("detail/$videoId?title=$encodedTitle&duration=$duration")
                    }
                )
                // --- 修改結束 ---
            }

            composable(BottomNavItem.History.route) {
                HistoryScreen(
                    onRemakeClick = { originalVideoId, title ->
                        val encodedTitle = URLEncoder.encode(title, StandardCharsets.UTF_8.toString())
                        // 歷史重做預設不帶秒數，設為 0
                        navController.navigate("detail/$originalVideoId?title=$encodedTitle&duration=0")
                    },
                    onCardClick = { promptId -> navController.navigate("history_detail/$promptId") }
                )
            }

            // --- 修改開始：加上 title 的導航參數解析 ---
            composable(
                route = "detail/{videoId}?title={title}&duration={duration}",
                arguments = listOf(
                    navArgument("videoId") { type = NavType.StringType },
                    navArgument("title") { type = NavType.StringType; defaultValue = "未知標題" },
                    navArgument("duration") { type = NavType.IntType; defaultValue = 0 }
                )
            ) { backStackEntry ->
                val videoId = backStackEntry.arguments?.getString("videoId") ?: ""
                val encodedTitle = backStackEntry.arguments?.getString("title") ?: ""
                val decodedTitle = URLDecoder.decode(encodedTitle, StandardCharsets.UTF_8.toString())
                val duration = backStackEntry.arguments?.getInt("duration") ?: 0

                DetailScreen(
                    videoId = videoId,
                    videoTitle = decodedTitle,
                    videoDuration = duration, // [新增]
                    onBackClick = { navController.popBackStack() }
                )
            }
            // --- 修改結束 ---

            composable("history_detail/{promptId}") { backStackEntry ->
                val promptId = backStackEntry.arguments?.getString("promptId")?.toIntOrNull() ?: 0
                HistoryDetailScreen(
                    promptId = promptId,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(BottomNavItem.Settings.route) {
                SettingsScreen()
            }
        }
    }
}

@Composable
fun BottomNavigationBar(navController: NavHostController, currentRoute: String?) {
    val items = listOf(BottomNavItem.Search, BottomNavItem.History, BottomNavItem.Settings)
    NavigationBar {
        items.forEach { item ->
            NavigationBarItem(
                icon = { Icon(imageVector = item.icon, contentDescription = item.title) },
                label = { Text(text = item.title) },
                selected = currentRoute == item.route,
                onClick = {
                    navController.navigate(item.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    }
}