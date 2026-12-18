package com.chess.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import kotlin.concurrent.thread

class OverlayService : Service() {

    companion object {
        @Volatile var instance: OverlayService? = null
        private const val CH_ID = "chess_overlay"
        fun updateState() {
            instance?.let { svc ->
                android.os.Handler(android.os.Looper.getMainLooper()).post { svc.refreshHud() }
            }
        }
    }

    private lateinit var wm: WindowManager
    private var hud: TextView? = null
    private var params: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        addHud()
    }

    private fun addHud() {
        val tv = TextView(this).apply {
            setTextColor(Color.parseColor("#00E5FF"))
            setBackgroundColor(Color.parseColor("#CC0D1117"))
            textSize = 13f
            setPadding(24, 16, 24, 16)
            text = "Chess Overlay • aguardando..."
        }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 40; y = 200 }

        tv.setOnTouchListener(object : View.OnTouchListener {
            private var dx = 0; private var dy = 0
            override fun onTouch(v: View?, e: MotionEvent?): Boolean {
                when (e?.action) {
                    MotionEvent.ACTION_DOWN -> { dx = params!!.x - e.rawX.toInt(); dy = params!!.y - e.rawY.toInt(); return true }
                    MotionEvent.ACTION_MOVE -> { params!!.x = e.rawX.toInt() + dx; params!!.y = e.rawY.toInt() + dy; wm.updateViewLayout(tv, params); return true }
                }
                return false
            }
        })
        wm.addView(tv, p)
        hud = tv; params = p
        refreshHud()
    }

    fun refreshHud() {
        if (GameState.blindMode) {
            hud?.text = "Modo Cego • ${GameState.lastFen.take(20)}..."
            return
        }
        val eval = GameState.lastEvalCp
        val sign = if (eval >= 0) "+" else ""
        hud?.text = "FEN: ${GameState.lastFen.take(24)}...\n" +
                "Eval: $sign${eval}cp • Melhor: ${GameState.lastBestMove}\n" +
                GameState.coachTip
    }

    override fun onDestroy() {
        try { hud?.let { wm.removeView(it) } } catch (_: Exception) { }
        instance = null
        super.onDestroy()
    }
}
