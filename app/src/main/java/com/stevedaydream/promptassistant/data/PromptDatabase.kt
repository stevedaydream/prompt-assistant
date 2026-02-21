// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/data/PromptDatabase.kt
package com.stevedaydream.promptassistant.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update

@Entity(tableName = "generated_prompts")
data class PromptEntity(
    @androidx.room.PrimaryKey(autoGenerate = true) val id: Int = 0,
    val originalVideoId: String,
    val storyboardPrompt: String,
    val scriptPrompt: String,
    val title: String,
    val description: String,
    val hashtags: String,
    val themes: String,
    // --- 修改開始：新增圖片路徑欄位 ---
    val imagePaths: String = "", // 用於儲存本機截圖的檔案路徑 (以逗號分隔)
    // --- 修改結束 ---
    val generatedAt: Long = System.currentTimeMillis()
)

@Dao
interface PromptDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrompt(prompt: PromptEntity)

    @Query("SELECT * FROM generated_prompts ORDER BY generatedAt DESC")
    suspend fun getAllPrompts(): List<PromptEntity>

    @Query("SELECT COUNT(*) FROM generated_prompts WHERE storyboardPrompt = :prompt OR scriptPrompt = :prompt")
    suspend fun checkDuplicate(prompt: String): Int

    @Delete
    suspend fun deletePrompt(prompt: PromptEntity)

    @Query("SELECT * FROM generated_prompts WHERE id = :id")
    suspend fun getPromptById(id: Int): PromptEntity?

    @Update
    suspend fun updatePrompt(prompt: PromptEntity)
}

// --- 修改開始：將 version 升級為 3 ---
@Database(entities = [PromptEntity::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    // --- 修改結束 ---
    abstract fun promptDao(): PromptDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "shorts_factory_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}