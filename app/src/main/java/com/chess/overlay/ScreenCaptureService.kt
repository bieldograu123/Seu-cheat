package com.chess.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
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
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class ScreenCaptureService : Service() {
    companion object {
        var analyzeNow = false
        private const val MIN_INTERVAL_MS = 1500L
    }

    private var proj: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var ir: ImageReader? = null
    private val busy = AtomicBoolean(false)
    private val exec = Executors.newSingleThreadExecutor()
    private var ht: HandlerThread? = null
    private var lastAnalyzeMs = 0L

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = buildNotif()
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(1, n)

        val rc = intent?.getIntExtra("resultCode", -1) ?: return START_NOT_STICKY
        val data = intent.getParcelableExtra<Intent>("data") ?: return START_NOT_STICKY
        val mpm = getSystemService(MediaProjectionManager::class.java)
        proj = mpm.getMediaProjection(rc, data)

        val dm = resources.displayMetrics
        // meia resolucao para poupar CPU/bateria (o TFLite redimensiona para 64x64 de qualquer forma)
        val w = (dm.widthPixels / 2).coerceAtLeast(320)
        val h = (dm.heightPixels / 2).coerceAtLeast(320)

        ir = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        ht = HandlerThread("cap"); ht?.start()
        val handler = Handler(ht?.looper ?: android.os.Looper.getMainLooper())

        ir?.setOnImageAvailableListener({ r ->
            val img = try { r.acquireLatestImage() } catch (e: Exception) { null }
            if (img == null) return@setOnImageAvailableListener

            val now = System.currentTimeMillis()
            if (now - lastAnalyzeMs < MIN_INTERVAL_MS || !GameState.myTurn) {
                try { img.close() } catch (e: Exception) {}
                return@setOnImageAvailableListener
            }
            lastAnalyzeMs = now

            if (busy.compareAndSet(false, true)) {
                exec.execute {
                    try {
                        val bmp = toBitmap(img)
                        val res = BoardRecognizer.recognize(bmp, applicationContext)
                        if (res != null && res.fen != GameState.lastFen) {
                            val best = try { StockfishEngine.bestMove(res.fen, applicationContext) } catch (e: Exception) { null }
                            if (best != null) {
                                val mv = best.take(4)
                                if (mv.length == 4 && mv[0] in 'a'..'h' && mv[2] in 'a'..'h') {
                                    GameState.lastFen = res.fen
                                    ChessBus.listener?.invoke(mv.substring(0, 2), mv.substring(2, 4), res.boardRect)
                                }
                            }
                        }
                    } catch (e: Exception) {
                    } finally {
                        try { img.close() } catch (e: Exception) {}
                        busy.set(false)
                    }
                }
            } else {
                try { img.close() } catch (e: Exception) {}
            }
        }, handler)

        vd = proj?.createVirtualDisplay(
            "Cap", w, h, dm.densityDpi / 2,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            ir?.surface, null, null
        )
        return START_STICKY
    }

    private fun toBitmap(img: Image): Bitmap {
        val p = img.planes[0]
        val b: ByteBuffer = p.buffer
        val ps = p.pixelStride
        val rs = p.rowStride
        val pad = rs - ps * img.width
        val bmp = Bitmap.createBitmap(img.width + pad / ps, img.height, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(b)
        return Bitmap.createBitmap(bmp, 0, 0, img.width, img.height)
    }

    private fun buildNotif(): Notification {
        val ch = "cap"
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(ch, "Captura", NotificationManager.IMPORTANCE_LOW))
        }
        return Notification.Builder(this, ch)
            .setContentTitle("Analise de xadrez ativa")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .build()
    }

    override fun onDestroy() {
        try { vd?.release() } catch (e: Exception) {}
        try { ir?.close() } catch (e: Exception) {}
        try { proj?.stop() } catch (e: Exception) {}
        try { ht?.quitSafely() } catch (e: Exception) {}
        exec.shutdownNow()
        super.onDestroy()
    }
}
