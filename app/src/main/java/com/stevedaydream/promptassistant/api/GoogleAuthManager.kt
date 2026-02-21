// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/api/GoogleAuthManager.kt
package com.stevedaydream.promptassistant.api

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import com.google.api.services.drive.DriveScopes

class GoogleAuthManager(context: Context) {

    // 設定登入選項：要求使用者的 Email 與基本個人資料
    // 若未來要存取 Google Drive，後續還需在此加入 requestScopes()
    private val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestEmail()
        .requestProfile()
        .requestScopes(Scope(DriveScopes.DRIVE_FILE)) // 請求 Google Drive 檔案讀寫權限
        .build()

    private val googleSignInClient: GoogleSignInClient = GoogleSignIn.getClient(context, gso)

    // 取得登入用的 Intent
    fun getSignInIntent(): Intent {
        return googleSignInClient.signInIntent
    }

    // 檢查是否已經有登入過帳號
    fun getLastSignedInAccount(context: Context): GoogleSignInAccount? {
        return GoogleSignIn.getLastSignedInAccount(context)
    }

    // 處理回傳的登入結果
    fun handleSignInResult(completedTask: Task<GoogleSignInAccount>): GoogleSignInAccount? {
        return try {
            completedTask.getResult(ApiException::class.java)
        } catch (e: ApiException) {
            e.printStackTrace()
            null
        }
    }

    // 登出功能
    fun signOut(onComplete: () -> Unit) {
        googleSignInClient.signOut().addOnCompleteListener {
            onComplete()
        }
    }
}