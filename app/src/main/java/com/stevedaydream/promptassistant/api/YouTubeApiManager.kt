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
import java.time.temporal.ChronoUnit

data class VideoResult(
    val videoId: String,
    val title: String,
    val views: String,
    val thumbnail: String,
    val durationSeconds: Int,
    val durationText: String,
    val viewsPerDay: Long // 新增：爆發潛力指數
)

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
        @Query("part") part: String = "snippet,statistics,contentDetails",
        @Query("id") ids: String,
        @Query("key") apiKey: String
    ): YouTubeVideoDetailsResponse

    // 新增：直接抓取熱門榜單 API
    @GET("videos")
    suspend fun getMostPopularVideos(
        @Query("part") part: String = "snippet,statistics,contentDetails",
        @Query("chart") chart: String = "mostPopular",
        @Query("regionCode") regionCode: String = "TW", // 預設抓取台灣熱門
        @Query("maxResults") maxResults: Int = 50,
        @Query("key") apiKey: String
    ): YouTubeVideoDetailsResponse
}

data class YouTubeSearchResponse(val items: List<SearchItem>?)
data class SearchItem(val id: VideoId?)
data class VideoId(val videoId: String?)

data class YouTubeVideoDetailsResponse(val items: List<VideoDetailItem>?)
data class VideoDetailItem(val id: String?, val snippet: Snippet?, val statistics: Statistics?, val contentDetails: ContentDetails?)
data class ContentDetails(val duration: String?)

data class Snippet(
    val title: String?,
    val description: String?,
    val tags: List<String>?,
    val thumbnails: Thumbnails?,
    val publishedAt: String? // 新增：發布時間，用來計算潛力指數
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

    // 模式一：關鍵字引導搜尋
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

            processVideoDetails(detailsResponse.items, minViews)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    // 模式二：無關鍵字熱門探索 (自動過濾出 Shorts)
    suspend fun getTrendingShorts(apiKey: String, minViews: Long): List<VideoResult> {
        return try {
            val detailsResponse = apiService.getMostPopularVideos(apiKey = apiKey)
            // 探索模式預設強制過濾 60 秒內的影片
            val allResults = processVideoDetails(detailsResponse.items, minViews)
            allResults.filter { it.durationSeconds in 1..60 }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    // 共用的資料處理與潛力指數計算邏輯
    private fun processVideoDetails(items: List<VideoDetailItem>?, minViews: Long): List<VideoResult> {
        val results = mutableListOf<VideoResult>()
        val now = ZonedDateTime.now(ZoneOffset.UTC)

        items?.forEach { item ->
            val viewCountStr = item.statistics?.viewCount ?: "0"
            val viewCountLong = viewCountStr.toLongOrNull() ?: 0L

            if (viewCountLong >= minViews) {
                val formattedViews = formatViewCount(viewCountLong)
                val title = item.snippet?.title ?: "未知標題"
                val thumbnailUrl = item.snippet?.thumbnails?.high?.url
                    ?: item.snippet?.thumbnails?.medium?.url
                    ?: ""

                val durationIso = item.contentDetails?.duration ?: "PT0S"
                val durationSeconds = try {
                    Duration.parse(durationIso).seconds.toInt()
                } catch (e: Exception) { 0 }
                val durationText = formatDuration(durationSeconds)

                // 計算爆發潛力指數 (Views per Day)
                val publishedAtStr = item.snippet?.publishedAt
                var viewsPerDay = 0L
                if (publishedAtStr != null) {
                    try {
                        val publishedDate = ZonedDateTime.parse(publishedAtStr)
                        val daysBetween = ChronoUnit.DAYS.between(publishedDate, now).coerceAtLeast(1)
                        viewsPerDay = viewCountLong / daysBetween
                    } catch (e: Exception) { e.printStackTrace() }
                }

                results.add(VideoResult(item.id ?: "", title, formattedViews, thumbnailUrl, durationSeconds, durationText, viewsPerDay))
            }
        }

        // 預設依據「爆發潛力指數」排序，而非總觀看次數
        results.sortByDescending { it.viewsPerDay }
        return results
    }

    suspend fun getVideoDetailContext(apiKey: String, videoId: String): String {
        return try {
            val response = apiService.getVideoDetails(part = "snippet", ids = videoId, apiKey = apiKey)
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

    private fun formatDuration(durationSeconds: Int): String {
        val minutes = durationSeconds / 60
        val seconds = durationSeconds % 60
        return String.format("%d:%02d", minutes, seconds)
    }
}