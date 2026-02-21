// 檔案路徑: app/src/main/java/com/stevedaydream/promptassistant/service/FloatingScreenshotService.kt
package com.stevedaydream.promptassistant.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast // [新增]
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext // [新增]
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.*
import androidx.savedstate.*
import com.stevedaydream.promptassistant.utils.ScreenshotStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

class FloatingScreenshotService : Service() {
    private lateinit var windowManager: WindowManager
    private lateinit var composeView: ComposeView
    private val lifecycleOwner = CustomLifecycleOwner()

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            virtualDisplay?.release()
            imageReader?.close()
            mediaProjection = null
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()

        val notification = NotificationCompat.Builder(this, "floating_channel")
            .setContentTitle("智慧截圖運行中")
            .setContentText("請在 YouTube 進行截圖")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(1, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val targetCount = intent?.getIntExtra("TARGET_COUNT", 6) ?: 6
        val duration = intent?.getIntExtra("DURATION", 0) ?: 0
        val resultCode = intent?.getIntExtra("RESULT_CODE", 0) ?: 0

        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra("RESULT_DATA", Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra("RESULT_DATA")
        }

        if (resultCode != 0 && resultData != null) {
            setupMediaProjection(resultCode, resultData)
        }

        showFloatingWindow(targetCount, duration)
        return START_NOT_STICKY
    }

    private fun setupMediaProjection(resultCode: Int, data: Intent) {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

        // --- 修改開始：正確的初始化順序 (解決 IllegalStateException) ---
        mediaProjection = mpm.getMediaProjection(resultCode, data)
        mediaProjection?.registerCallback(projectionCallback, null)
        // --- 修改結束 ---

        val metrics = resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "ScreenCapture",
            width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface, null, null
        )
    }

    private fun captureScreen(onCaptured: (String?) -> Unit) {
        val image = imageReader?.acquireLatestImage() ?: imageReader?.acquireNextImage()
        if (image != null) {
            try {
                val planes = image.planes
                val buffer = planes[0].buffer
                val pixelStride = planes[0].pixelStride
                val rowStride = planes[0].rowStride
                val rowPadding = rowStride - pixelStride * image.width

                val bitmap = Bitmap.createBitmap(
                    image.width + rowPadding / pixelStride,
                    image.height,
                    Bitmap.Config.ARGB_8888
                )
                bitmap.copyPixelsFromBuffer(buffer)

                // 判斷是否為直式影片 (Shorts)
                val isPortrait = image.height > image.width

                // 智能微裁切：若為直式，自動切除頂部狀態列(15%)、底部文案區(20%)、右側按鈕區(15%)
                val cropTop = if (isPortrait) (image.height * 0.15).toInt() else 0
                val cropBottom = if (isPortrait) (image.height * 0.20).toInt() else 0
                val cropRight = if (isPortrait) (image.width * 0.15).toInt() else 0

                val cropWidth = image.width - cropRight
                val cropHeight = image.height - cropTop - cropBottom

                // 產生去雜訊後的乾淨 Bitmap
                val smartCroppedBitmap = Bitmap.createBitmap(bitmap, 0, cropTop, cropWidth, cropHeight)

                val file = File(cacheDir, "screenshot_${System.currentTimeMillis()}.jpg")
                FileOutputStream(file).use { out ->
                    smartCroppedBitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                onCaptured(file.absolutePath)
            } catch (e: Exception) {
                e.printStackTrace()
                onCaptured(null)
            } finally {
                image.close()
            }
        } else {
            onCaptured(null)
        }
    }

    private fun showFloatingWindow(targetCount: Int, duration: Int) {
        if (this::composeView.isInitialized) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 300
        }

        composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setContent {
                FloatingUI(
                    targetCount = targetCount,
                    duration = duration,
                    onDrag = { dx, dy ->
                        params.x += dx.toInt()
                        params.y += dy.toInt()
                        windowManager.updateViewLayout(this@apply, params)
                    },
                    onCaptureRequested = { onFinish ->
                        captureScreen { path ->
                            if (path != null) ScreenshotStore.addPath(path)
                            onFinish(path != null)
                        }
                    },
                    onComplete = {
                        stopSelf()
                        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
                        launchIntent?.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        startActivity(launchIntent)
                    }
                )
            }
        }
        lifecycleOwner.start()
        windowManager.addView(composeView, params)
    }

    override fun onDestroy() {
        super.onDestroy()
        virtualDisplay?.release()
        imageReader?.close()
        mediaProjection?.stop()
        if (this::composeView.isInitialized) {
            windowManager.removeView(composeView)
            lifecycleOwner.stop()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("floating_channel", "Floating Service", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}

private class CustomLifecycleOwner : SavedStateRegistryOwner, ViewModelStoreOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    fun start() {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun stop() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}

@Composable
fun FloatingUI(targetCount: Int, duration: Int, onDrag: (Float, Float) -> Unit, onCaptureRequested: ((Boolean) -> Unit) -> Unit, onComplete: () -> Unit) {
    // --- 修改開始：取得正確的 Context 解決 Unresolved label 問題 ---
    val context = LocalContext.current
    // --- 修改結束 ---

    var currentCount by remember { mutableStateOf(0) }
    var isPulsing by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableStateOf(0) }
    var isVisible by remember { mutableStateOf(true) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(currentCount) {
        if (duration > 0 && targetCount > 0 && currentCount < targetCount) {
            val intervalSec = (duration / targetCount).coerceAtLeast(1)
            secondsLeft = intervalSec
            while (secondsLeft > 0) {
                isPulsing = secondsLeft == 1
                delay(1000L)
                secondsLeft--
            }
            isPulsing = true
        } else {
            isPulsing = false
        }
    }

    val infiniteTransition = rememberInfiniteTransition()
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isPulsing) 1.25f else 1f,
        animationSpec = infiniteRepeatable(animation = tween(400, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
        label = "pulse"
    )

    val bgColor = if (isPulsing) Color(0xFFFF4081) else Color.Black.copy(alpha = 0.7f)

    if (isVisible) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .scale(scale)
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(bgColor)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onDrag(dragAmount.x, dragAmount.y)
                        }
                    }
                    .clickable {
                        coroutineScope.launch {
                            isVisible = false
                            delay(250) // 稍微加長等待時間確保按鈕完全消失再截圖

                            onCaptureRequested { success ->
                                if (success) {
                                    currentCount++
                                } else {
                                    // 使用傳入的 context 顯示 Toast
                                    Toast.makeText(context, "截圖失敗，請檢查權限", Toast.LENGTH_SHORT).show()
                                }
                                isVisible = true

                                if (currentCount >= targetCount) {
                                    onComplete()
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Camera, contentDescription = "截圖", tint = Color.White)
                    Text("$currentCount/$targetCount", color = Color.White, fontSize = 12.sp)
                }
            }

            if (duration > 0 && currentCount < targetCount) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(text = if (secondsLeft > 0) "下張: ${secondsLeft}s" else "該截圖囉!", color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}