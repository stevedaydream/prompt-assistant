// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/utils/ScreenshotStore.kt
package com.stevedaydream.promptassistant.utils

import kotlinx.coroutines.flow.MutableStateFlow

object ScreenshotStore {
    // 存放截圖的本地路徑，Compose 可以直接觀察這個 Flow
    val capturedImagePaths = MutableStateFlow<List<String>>(emptyList())

    fun clear() {
        capturedImagePaths.value = emptyList()
    }

    fun addPath(path: String) {
        val current = capturedImagePaths.value.toMutableList()
        current.add(path)
        capturedImagePaths.value = current
    }

    fun removePath(path: String) {
        val current = capturedImagePaths.value.toMutableList()
        current.remove(path)
        capturedImagePaths.value = current
    }

    // --- 修改開始：新增替換特定路徑功能，以保持截圖時間軸順序不變 ---
    fun replacePath(oldPath: String, newPath: String) {
        val current = capturedImagePaths.value.toMutableList()
        val index = current.indexOf(oldPath)
        if (index != -1) {
            current[index] = newPath
            capturedImagePaths.value = current
        }
    }
    // --- 修改結束 ---
}