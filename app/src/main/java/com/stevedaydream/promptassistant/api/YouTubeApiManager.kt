// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/api/YouTubeApiManager.kt
package com.stevedaydream.promptassistant.api

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.time.Duration
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

// --- 修改開始：VideoResult 新增 durationSeconds 與 durationText ---
data class VideoResult(
    val videoId: String,
    val title: String,
    val views: String,
    val thumbnail: String,
    val durationSeconds: Int,
    val durationText: String
)
// --- 修改結束 ---

interface YouTubeApiService {
    @GET("search")
    suspend fun searchVideos(
        @Query("part") part: String = "snippet",
        @Query("q") query: String,
        @Query("publishedAfter") publishedAfter: String,
        @Query("type") type: String = "video",
        @Query("videoDuration") videoDuration: String? = null,
        @Query("maxResults") maxResults: Int = 50,
        @Query("key") apiKey: String
    ): YouTubeSearchResponse

    @GET("videos")
    suspend fun getVideoDetails(
        // --- 修改開始：多抓取 contentDetails ---
        @Query("part") part: String = "snippet,statistics,contentDetails",
        // --- 修改結束 ---
        @Query("id") ids: String,
        @Query("key") apiKey: String
    ): YouTubeVideoDetailsResponse
}

data class YouTubeSearchResponse(val items: List<SearchItem>?)
data class SearchItem(val id: VideoId?)
data class VideoId(val videoId: String?)

data class YouTubeVideoDetailsResponse(val items: List<VideoDetailItem>?)
// --- 修改開始：加入 ContentDetails 模型 ---
data class VideoDetailItem(val id: String?, val snippet: Snippet?, val statistics: Statistics?, val contentDetails: ContentDetails?)
data class ContentDetails(val duration: String?)
// --- 修改結束 ---

data class Snippet(
    val title: String?,
    val description: String?,
    val tags: List<String>?,
    val thumbnails: Thumbnails?
)

data class Thumbnails(val high: ThumbnailDetail?, val medium: ThumbnailDetail?)
data class ThumbnailDetail(val url: String?)
data class Statistics(val viewCount: String?)

class YouTubeApiManager {
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://www.googleapis.com/youtube/v3/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private val apiService = retrofit.create(YouTubeApiService::class.java)

    suspend fun searchViralVideos(
        apiKey: String, keyword: String, monthsAgo: Int, minViews: Long, isVideoTypeShorts: Boolean
    ): List<VideoResult> {
        return try {
            val pastDate = ZonedDateTime.now(ZoneOffset.UTC).minusMonths(monthsAgo.toLong())
            val dateString = pastDate.format(DateTimeFormatter.ISO_INSTANT)
            val durationType = if (isVideoTypeShorts) "short" else null

            val searchResponse = apiService.searchVideos(
                query = keyword, publishedAfter = dateString, videoDuration = durationType, apiKey = apiKey
            )

            val videoIds = searchResponse.items?.mapNotNull { it.id?.videoId } ?: emptyList()
            if (videoIds.isEmpty()) return emptyList()

            val idsString = videoIds.joinToString(",")
            val detailsResponse = apiService.getVideoDetails(ids = idsString, apiKey = apiKey)

            val results = mutableListOf<VideoResult>()

            detailsResponse.items?.forEach { item ->
                val viewCountStr = item.statistics?.viewCount ?: "0"
                val viewCountLong = viewCountStr.toLongOrNull() ?: 0L

                if (viewCountLong >= minViews) {
                    val formattedViews = formatViewCount(viewCountLong)
                    val title = item.snippet?.title ?: "未知標題"
                    val thumbnailUrl = item.snippet?.thumbnails?.high?.url
                        ?: item.snippet?.thumbnails?.medium?.url
                        ?: ""

                    // --- 修改開始：解析 ISO 8601 時間格式 (例如 PT1M15S) 轉成秒數 ---
                    val durationIso = item.contentDetails?.duration ?: "PT0S"
                    val durationSeconds = try {
                        Duration.parse(durationIso).seconds.toInt()
                    } catch (e: Exception) { 0 }
                    val durationText = formatDuration(durationSeconds)
                    // --- 修改結束 ---

                    results.add(VideoResult(item.id ?: "", title, formattedViews, thumbnailUrl, durationSeconds, durationText))
                }
            }

            results.sortByDescending { it.views.replace("萬", "0000").toLongOrNull() ?: 0L }
            results
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun getVideoDetailContext(apiKey: String, videoId: String): String {
        return try {
            val response = apiService.getVideoDetails(
                part = "snippet",
                ids = videoId,
                apiKey = apiKey
            )
            val item = response.items?.firstOrNull()
            val title = item?.snippet?.title ?: "未知標題"
            val desc = item?.snippet?.description ?: "無說明"
            val tags = item?.snippet?.tags?.joinToString(", ") ?: "無標籤"

            """
            【影片標題】：$title
            【創作者標註的關鍵字標籤】：$tags
            【影片詳細說明與資訊】：
            $desc
            """.trimIndent()
        } catch (e: Exception) {
            "無法取得影片資訊 (ID: $videoId)"
        }
    }

    private fun formatViewCount(count: Long): String {
        return if (count >= 10000) "${count / 10000}萬" else count.toString()
    }

    // --- 修改開始：將秒數轉換為 mm:ss 顯示格式 ---
    private fun formatDuration(durationSeconds: Int): String {
        val minutes = durationSeconds / 60
        val seconds = durationSeconds % 60
        return String.format("%d:%02d", minutes, seconds)
    }
    // --- 修改結束 ---
}