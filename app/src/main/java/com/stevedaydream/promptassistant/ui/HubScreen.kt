// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/ui/HubScreen.kt
package com.stevedaydream.promptassistant.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stevedaydream.promptassistant.ui.theme.TechCardDark
import com.stevedaydream.promptassistant.ui.theme.TechCyan
import com.stevedaydream.promptassistant.ui.theme.TechDarkBackground

@Composable
fun HubScreen() {
    val context = LocalContext.current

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

            // --- Product Roadmap Section ---
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Product Roadmap", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Box(modifier = Modifier.background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 4.dp)) {
                        Text("v1.0.0", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Timeline Items
            item {
                RoadmapTimelineItem(
                    icon = Icons.Default.Check, iconColor = Color(0xFF10B981),
                    title = "Smart Auto-Crop", badgeText = "LIVE", badgeColor = Color(0xFF10B981),
                    description = "AI automatically detects subjects and reframes landscape videos to 9:16 vertical shorts."
                )
                RoadmapTimelineItem(
                    icon = Icons.Default.RocketLaunch, iconColor = TechCyan,
                    title = "Pro License Integration", badgeText = "IN PROGRESS", badgeColor = TechCyan,
                    description = "Direct access to royalty-free music and stock footage libraries within the editor.",
                    showProgress = true
                )
                RoadmapTimelineItem(
                    icon = Icons.Default.Lightbulb, iconColor = Color.Gray,
                    title = "Auto-posting", badgeText = "UP NEXT", badgeColor = Color.LightGray,
                    description = "Schedule and automatically publish your generated shorts directly to YouTube.",
                    isLast = true
                )
            }
        }

        // --- Floating Action Button (建議與回報) ---
        FloatingActionButton(
            onClick = {
                // 開啟預設 Email 信箱回報 Bug 或許願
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
fun ResourceCard(
    modifier: Modifier = Modifier, title: String, subtitle: String, actionText: String,
    icon: ImageVector, themeColor: Color, onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick).border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = TechCardDark), shape = RoundedCornerShape(16.dp)
    ) {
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

@Composable
fun RoadmapTimelineItem(
    icon: ImageVector, iconColor: Color, title: String, badgeText: String, badgeColor: Color,
    description: String, showProgress: Boolean = false, isLast: Boolean = false
) {
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        // 左側時間軸線條與圖示
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(40.dp)) {
            Box(
                modifier = Modifier.size(32.dp).background(TechDarkBackground, CircleShape).border(2.dp, iconColor, CircleShape).shadow(if (showProgress) 8.dp else 0.dp, spotColor = iconColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(16.dp))
            }
            if (!isLast) {
                Box(modifier = Modifier.width(2.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.1f)))
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // 右側內容
        Column(modifier = Modifier.weight(1f).padding(bottom = 32.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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