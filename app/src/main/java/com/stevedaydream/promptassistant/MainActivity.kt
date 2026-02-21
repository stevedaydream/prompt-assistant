// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/MainActivity.kt
package com.stevedaydream.promptassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
// --- 修改開始：引入擴充的 Outlined 系列圖標 ---
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Factory
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
// --- 修改結束 ---
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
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
// --- 修改開始：引入新增的 HubScreen 與科技感色彩 ---
import com.stevedaydream.promptassistant.ui.HubScreen
// --- 修改結束 ---
import com.stevedaydream.promptassistant.ui.SearchScreen
import com.stevedaydream.promptassistant.ui.SettingsScreen
import com.stevedaydream.promptassistant.ui.theme.PromptAssistantTheme
import com.stevedaydream.promptassistant.ui.theme.TechCyan
import com.stevedaydream.promptassistant.ui.theme.TechDarkBackground
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

// --- 修改開始：重新定義導航項目，對應 4 大板塊 ---
sealed class BottomNavItem(val route: String, val title: String, val icon: ImageVector) {
    object Discover : BottomNavItem("discover", "Discover", Icons.Outlined.Search)
    object Factory : BottomNavItem("factory", "Factory", Icons.Outlined.Factory)
    object Hub : BottomNavItem("hub", "Hub", Icons.Outlined.Explore)
    object Profile : BottomNavItem("profile", "Profile", Icons.Outlined.Person)
}
// --- 修改結束 ---

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PromptAssistantTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    PromptAssistantApp()
                }
            }
        }
    }
}

@Composable
fun PromptAssistantApp() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // --- 修改開始：更新顯示 BottomBar 的判斷邏輯 ---
    val showBottomBar = currentRoute in listOf(
        BottomNavItem.Discover.route,
        BottomNavItem.Factory.route,
        BottomNavItem.Hub.route,
        BottomNavItem.Profile.route
    )
    // --- 修改結束 ---

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                BottomNavigationBar(navController = navController, currentRoute = currentRoute)
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomNavItem.Discover.route, // 預設首頁為 Discover
            modifier = Modifier.padding(innerPadding)
        ) {
            // --- 修改開始：綁定對應的 4 大畫面 ---
            composable(BottomNavItem.Discover.route) {
                SearchScreen(
                    onVideoClick = { videoId, title, duration ->
                        val encodedTitle = URLEncoder.encode(title, StandardCharsets.UTF_8.toString())
                        navController.navigate("detail/$videoId?title=$encodedTitle&duration=$duration")
                    }
                )
            }

            composable(BottomNavItem.Factory.route) {
                HistoryScreen(
                    onRemakeClick = { originalVideoId, title ->
                        val encodedTitle = URLEncoder.encode(title, StandardCharsets.UTF_8.toString())
                        navController.navigate("detail/$originalVideoId?title=$encodedTitle&duration=0")
                    },
                    onCardClick = { promptId -> navController.navigate("history_detail/$promptId") }
                )
            }

            composable(BottomNavItem.Hub.route) {
                HubScreen()
            }

            composable(BottomNavItem.Profile.route) {
                SettingsScreen()
            }
            // --- 修改結束 ---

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
                    videoDuration = duration,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable("history_detail/{promptId}") { backStackEntry ->
                val promptId = backStackEntry.arguments?.getString("promptId")?.toIntOrNull() ?: 0
                HistoryDetailScreen(
                    promptId = promptId,
                    onBackClick = { navController.popBackStack() }
                )
            }
        }
    }
}

// --- 修改開始：自訂帶有科技感光暈效果的底部導覽列 ---
@Composable
fun BottomNavigationBar(navController: NavHostController, currentRoute: String?) {
    val items = listOf(BottomNavItem.Discover, BottomNavItem.Factory, BottomNavItem.Hub, BottomNavItem.Profile)

    NavigationBar(
        containerColor = TechDarkBackground,
        contentColor = Color.Gray,
        tonalElevation = 8.dp
    ) {
        items.forEach { item ->
            val selected = currentRoute == item.route
            NavigationBarItem(
                icon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = if (selected) TechCyan else Color.Gray
                    )
                },
                label = {
                    Text(
                        text = item.title,
                        color = if (selected) TechCyan else Color.Gray,
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                selected = selected,
                onClick = {
                    navController.navigate(item.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = Color.Transparent // 移除原生的橢圓形背景，改用純色切換
                )
            )
        }
    }
}
// --- 修改結束 ---