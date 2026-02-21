// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/api/DriveBackupManager.kt
package com.stevedaydream.promptassistant.api

import android.content.Context
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.FileContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.io.File as JavaFile

class DriveBackupManager(private val context: Context) {

    // ==========================================
    // 1. 備份功能 (Backup)
    // ==========================================
    suspend fun backupData(account: GoogleSignInAccount): Result<String> = withContext(Dispatchers.IO) {
        try {
            val backupZip = createBackupZip()
            if (backupZip == null || !backupZip.exists()) {
                return@withContext Result.failure(Exception("找不到需要備份的資料"))
            }

            val driveService = getDriveService(account)
            val fileName = "PromptAssistant_Backup.zip"
            val fileMetadata = com.google.api.services.drive.model.File().apply {
                name = fileName
                mimeType = "application/zip"
            }
            val mediaContent = FileContent("application/zip", backupZip)

            val fileList = driveService.files().list()
                .setQ("name='$fileName' and trashed=false")
                .setSpaces("drive")
                .execute()
            val existingFile = fileList.files.firstOrNull()

            if (existingFile != null) {
                driveService.files().update(existingFile.id, null, mediaContent).execute()
            } else {
                driveService.files().create(fileMetadata, mediaContent).execute()
            }

            backupZip.delete()
            Result.success("Google Drive 備份成功！請至雲端硬碟查看。")
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    // ==========================================
    // 2. 還原功能 (Restore)
    // ==========================================
    suspend fun restoreData(account: GoogleSignInAccount): Result<String> = withContext(Dispatchers.IO) {
        try {
            val driveService = getDriveService(account)
            val fileName = "PromptAssistant_Backup.zip"

            // 尋找雲端上的備份檔
            val fileList = driveService.files().list()
                .setQ("name='$fileName' and trashed=false")
                .setSpaces("drive")
                .execute()

            val existingFile = fileList.files.firstOrNull()
                ?: return@withContext Result.failure(Exception("在雲端硬碟中找不到備份檔案 (PromptAssistant_Backup.zip)"))

            // 下載檔案到本地暫存區
            val zipFile = JavaFile(context.cacheDir, "Downloaded_Backup.zip")
            FileOutputStream(zipFile).use { outputStream ->
                driveService.files().get(existingFile.id).executeMediaAndDownloadTo(outputStream)
            }

            // 解壓縮並覆蓋現有檔案
            unzipAndRestore(zipFile)
            zipFile.delete()

            Result.success("還原成功！App 即將重新啟動以載入最新資料。")
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    // ==========================================
    // 輔助函式
    // ==========================================
    private fun getDriveService(account: GoogleSignInAccount): Drive {
        val credential = GoogleAccountCredential.usingOAuth2(context, listOf(DriveScopes.DRIVE_FILE)).apply {
            selectedAccount = account.account
        }
        return Drive.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance(), credential)
            .setApplicationName("PromptAssistant").build()
    }

    private fun createBackupZip(): JavaFile? {
        return try {
            val zipFile = JavaFile(context.cacheDir, "PromptAssistant_Backup.zip")
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                val dbFile = context.getDatabasePath("shorts_factory_database")
                val dbWalFile = JavaFile(dbFile.path + "-wal")
                val dbShmFile = JavaFile(dbFile.path + "-shm")
                val dataStoreFile = JavaFile(context.filesDir, "datastore/app_settings.preferences_pb")

                val filesToBackup = listOf(dbFile, dbWalFile, dbShmFile, dataStoreFile)

                for (file in filesToBackup) {
                    if (file.exists()) {
                        zos.putNextEntry(ZipEntry(file.name))
                        FileInputStream(file).use { fis -> fis.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
            zipFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun unzipAndRestore(zipFile: JavaFile) {
        ZipInputStream(FileInputStream(zipFile)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val fileName = entry.name
                // 判斷該檔案應該還原到哪一個資料夾
                val targetFile = when {
                    fileName.startsWith("shorts_factory_database") -> {
                        JavaFile(context.getDatabasePath("shorts_factory_database").parentFile, fileName)
                    }
                    fileName == "app_settings.preferences_pb" -> {
                        JavaFile(context.filesDir, "datastore/$fileName")
                    }
                    else -> null
                }

                targetFile?.let { file ->
                    file.parentFile?.mkdirs() // 確保資料夾存在
                    FileOutputStream(file).use { fos ->
                        zis.copyTo(fos)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }
}