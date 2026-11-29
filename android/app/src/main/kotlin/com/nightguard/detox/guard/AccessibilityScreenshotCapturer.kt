package com.nightguard.detox.guard

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import android.view.Display
import androidx.annotation.RequiresApi
import com.nightguard.detox.DetoxAccessibilityService
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Silent on-demand screen capturer for Android 11+ (API 30+) using AccessibilityService.takeScreenshot().
 * Copies the HardwareBuffer directly to ARGB_8888 on CPU and downsamples row-by-row to avoid
 * offscreen OpenGLRenderer failures on emulators and strict GPU drivers.
 */
@RequiresApi(Build.VERSION_CODES.R)
class AccessibilityScreenshotCapturer : ScreenFrameCapturer {

    companion object {
        private const val TAG = "AccessScreenshotCapturer"
        private const val CAPTURE_WIDTH = 360
        private const val SCREENSHOT_TIMEOUT_MS = 2_500L
    }

    override val captureModeName: String = "Silent Accessibility"

    private val callbackExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "AccessScreenshotCallback").apply { isDaemon = true }
    }

    @Volatile
    private var isPaused = false

    private var rowPixels = IntArray(0)
    private var rgbaBuffer: ByteBuffer = ByteBuffer.allocateDirect(0)

    override suspend fun <T> captureFrame(
        allowCachedStatic: Boolean,
        consumer: (FrameData) -> T
    ): T? {
        if (isPaused) return null
        val service = DetoxAccessibilityService.instance ?: return null

        val result = withTimeoutOrNull(SCREENSHOT_TIMEOUT_MS) {
            suspendCancellableCoroutine<AccessibilityService.ScreenshotResult?> { cont ->
                try {
                    service.takeScreenshot(
                        Display.DEFAULT_DISPLAY,
                        callbackExecutor,
                        object : AccessibilityService.TakeScreenshotCallback {
                            override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                                if (cont.isActive) {
                                    cont.resume(screenshot)
                                } else {
                                    runCatching { screenshot.hardwareBuffer.close() }
                                }
                            }

                            override fun onFailure(errorCode: Int) {
                                Log.d(TAG, "takeScreenshot failed with code=$errorCode")
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "takeScreenshot threw: ${e.message}")
                    if (cont.isActive) cont.resume(null)
                }
            }
        } ?: return null

        val hwBuffer = result.hardwareBuffer
        var wrappedBitmap: Bitmap? = null
        var swBitmap: Bitmap? = null

        return try {
            wrappedBitmap = Bitmap.wrapHardwareBuffer(hwBuffer, result.colorSpace) ?: return null
            swBitmap = wrappedBitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return null

            val srcW = swBitmap.width.coerceAtLeast(1)
            val srcH = swBitmap.height.coerceAtLeast(1)
            val targetW = CAPTURE_WIDTH
            val rawTargetH = ((targetW.toFloat() * srcH) / srcW).toInt().coerceAtLeast(120)
            val targetH = if (rawTargetH % 2 == 0) rawTargetH else rawTargetH + 1

            if (rowPixels.size < srcW) {
                rowPixels = IntArray(srcW)
            }
            val neededBytes = targetW * targetH * 4
            if (rgbaBuffer.capacity() < neededBytes) {
                rgbaBuffer = ByteBuffer.allocateDirect(neededBytes)
            }

            rgbaBuffer.clear()
            for (dy in 0 until targetH) {
                val srcY = (((dy + 0.5f) * srcH) / targetH).toInt().coerceIn(0, srcH - 1)
                swBitmap.getPixels(rowPixels, 0, srcW, 0, srcY, srcW, 1)
                for (dx in 0 until targetW) {
                    val srcX = (((dx + 0.5f) * srcW) / targetW).toInt().coerceIn(0, srcW - 1)
                    val px = rowPixels[srcX]
                    rgbaBuffer.put(((px ushr 16) and 0xFF).toByte())
                    rgbaBuffer.put(((px ushr 8) and 0xFF).toByte())
                    rgbaBuffer.put((px and 0xFF).toByte())
                    rgbaBuffer.put(0xFF.toByte())
                }
            }
            rgbaBuffer.flip()

            consumer(FrameData(rgbaBuffer, targetW, targetH, targetW * 4, 4))
        } finally {
            runCatching { swBitmap?.recycle() }
            runCatching { wrappedBitmap?.recycle() }
            runCatching { hwBuffer.close() }
        }
    }

    override fun pause() {
        isPaused = true
    }

    override fun resume() {
        isPaused = false
    }

    override fun release() {
        isPaused = true
        runCatching { callbackExecutor.shutdownNow() }
    }
}
