package com.chess.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import kotlin.concurrent.thread

class ScreenCaptureService : Service() {

    companion object {
        @Volatile var analyzeNow: Boolean = false
        @Volatile var lastBitmap: Bitmap? = null
        private const val CH_ID = "chess_capture"
    }

    private var projection: MediaProjection? = null
    private var vDisplay: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var ht: HandlerThread? = null
    private var busy = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(2, buildNotification())
        val code = intent?.getIntExtra("resultCode", -1) ?: -1
        val data: Intent? = intent?.getParcelableExtra("data")
        if (code != -1 && data != null && projection == null) startProjection(code, data)
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CH_ID, "Captura", NotificationManager.IMPORTANCE_LOW))
        }
        return Notification.Builder(this)
            .setContentTitle("Chess Overlay")
            .setContentText("Captura ativa")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .apply { if (Build.VERSION.SDK_INT >= 26) setChannelId(CH_ID) }
            .build()
    }

    private fun startProjection(code: Int, data: Intent) {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mpm.getMediaProjection(code, data)
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }
        val w = dm.widthPixels; val h = dm.heightPixels
        reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        vDisplay = projection?.createVirtualDisplay(
            "chess-cap", w, h, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader?.surface, null, null
        )
        ht = HandlerThread("cap").also { it.start() }
        val handler = Handler(ht?.looper ?: Looper.getMainLooper())
        reader?.setOnImageAvailableListener({ r ->
            if (busy) return@setOnImageAvailableListener
            val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            busy = true
            try {
                val plane = img.planes[0]
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.copyPixelsFromBuffer(plane.buffer)
                lastBitmap = bmp
                if (analyzeNow) {
                    analyzeNow = false
                    thread { runAnalysis(bmp) }
                }
            } finally {
                img.close(); busy = false
            }
        }, handler)
    }

    private fun runAnalysis(bmp: Bitmap) {
        try { BoardTFLite.load(applicationContext) } catch (_: Exception) { }
        try {
            val fen = BoardRecognizer.recognize(bmp) ?: return
            GameState.lastFen = fen
            GameState.pushHistory(fen)
            val move = StockfishEngine.bestMove(fen, applicationContext)
            GameState.lastBestMove = move
            val cp = StockfishEngine.evaluate(fen, applicationContext)
            GameState.coachTip = buildCoachTip(fen, move, cp)
            OverlayService.updateState()
        } catch (_: Exception) { }
    }

    private fun buildCoachTip(fen: String, move: String, cp: Int): String {
        val who = if (cp >= 0) "Brancas" else "Pretas"
        return "Avaliação: $who +${kotlin.math.abs(cp)}cp • Melhor: $move"
    }

    override fun onDestroy() {
        try { vDisplay?.release() } catch (_: Exception) { }
        try { reader?.close() } catch (_: Exception) { }
        try { projection?.stop() } catch (_: Exception) { }
        ht?.quitSafely()
        super.onDestroy()
    }
}
