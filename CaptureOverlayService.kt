package com.example.ffvisualassist

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import java.nio.ByteBuffer
import kotlin.math.abs

class CaptureOverlayService : Service() {
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var overlay: TextView? = null
    private var previous: IntArray? = null
    private var frames = 0
    private lateinit var worker: Handler

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotification()
        startForeground(42, notification())
        val resultCode = intent?.getIntExtra("resultCode", 0) ?: 0
        val data = intent?.getParcelableExtra<Intent>("captureData") ?: return START_NOT_STICKY
        val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mgr.getMediaProjection(resultCode, data)
        val thread = HandlerThread("screen-analysis").apply { start() }
        worker = Handler(thread.looper)
        createOverlay()
        startCapture()
        return START_STICKY
    }

    private fun createNotification() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("ff_visual", "FF Visual Assist", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notification(): Notification {
        return if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, "ff_visual").setContentTitle("FF Visual Assist")
                .setContentText("Análise visual da tela ativa").setSmallIcon(android.R.drawable.ic_menu_view).build()
        else @Suppress("DEPRECATION") Notification.Builder(this)
            .setContentTitle("FF Visual Assist").setSmallIcon(android.R.drawable.ic_menu_view).build()
    }

    private fun createOverlay() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        overlay = TextView(this).apply {
            text = "FF VISUAL\nAguardando quadros..."
            textSize = 12f
            setTextColor(0xFF00FF9D.toInt())
            setBackgroundColor(0xCC101820.toInt())
            setPadding(18, 12, 18, 12)
        }
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                   else WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.END; x = 18; y = 120 }
        wm.addView(overlay, params)
    }

    private fun startCapture() {
        val metrics = resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi
        reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        reader?.setOnImageAvailableListener({ source ->
            var image: Image? = null
            try {
                image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
                analyze(image)
            } finally { image?.close() }
        }, worker)
        virtualDisplay = projection?.createVirtualDisplay(
            "FFVisualCapture", width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader?.surface, null, worker
        )
    }

    private fun analyze(image: Image) {
        val plane = image.planes[0]
        val buffer: ByteBuffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val paddedWidth = image.width + rowPadding / pixelStride
        val sampleW = 24
        val sampleH = 14
        val current = IntArray(sampleW * sampleH)
        for (gy in 0 until sampleH) {
            for (gx in 0 until sampleW) {
                val x = gx * image.width / sampleW
                val y = gy * image.height / sampleH
                val index = y * rowStride + x * pixelStride
                val r = buffer.get(index).toInt() and 255
                val g = buffer.get(index + 1).toInt() and 255
                val b = buffer.get(index + 2).toInt() and 255
                current[gy * sampleW + gx] = (r * 30 + g * 59 + b * 11) / 100
            }
        }
        val old = previous
        var changed = 0
        if (old != null) for (i in current.indices) {
            if (abs(current[i] - old[i]) > 24) changed++
        }
        previous = current
        frames++
        val activity = if (old == null) 0 else changed * 100 / current.size
        overlay?.post {
            overlay?.text = "FF VISUAL\nQuadros: $frames\nMudança na tela: $activity%\nPersonagens: não identificados"
        }
    }

    override fun onDestroy() {
        try {
            virtualDisplay?.release()
            reader?.close()
            projection?.stop()
            overlay?.let { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(it) }
        } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
