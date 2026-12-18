package com.chess.overlay

import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.abs

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private var iconView: View? = null
    private var arrowView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        val icon = object : View(this) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.CYAN }
            override fun onDraw(canvas: Canvas) {
                canvas.drawCircle(width / 2f, height / 2f, width / 4f, p)
            }
        }
        val iconParams = WindowManager.LayoutParams(
            80, 80,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40; y = 200
        }

        icon.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0; private var initialY = 0
            private var initialTouchX = 0f; private var initialTouchY = 0f
            private var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = iconParams.x; initialY = iconParams.y
                        initialTouchX = e.rawX; initialTouchY = e.rawY; moved = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - initialTouchX).toInt()
                        val dy = (e.rawY - initialTouchY).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) moved = true
                        iconParams.x = initialX + dx; iconParams.y = initialY + dy
                        wm.updateViewLayout(v, iconParams)
                    }
                    MotionEvent.ACTION_UP -> { if (!moved) toggleArrow() }
                }
                return true
            }
        })

        wm.addView(icon, iconParams)
        iconView = icon
    }

    private fun toggleArrow() {
        if (arrowView != null) { wm.removeView(arrowView); arrowView = null; return }

        val view = object : View(this) {
            override fun onDraw(canvas: Canvas) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.CYAN; strokeWidth = 12f; style = Paint.Style.STROKE
                }
                val path = Path()
                path.moveTo(width * 0.25f, height * 0.75f)
                path.lineTo(width * 0.75f, height * 0.25f)
                canvas.drawPath(path, p)
                canvas.drawLine(width * 0.75f, height * 0.25f, width * 0.75f - 60f, height * 0.25f + 20f, p)
                canvas.drawLine(width * 0.75f, height * 0.25f, width * 0.75f - 20f, height * 0.25f + 60f, p)
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(view, params)
        arrowView = view
    }

    override fun onDestroy() {
        iconView?.let { wm.removeView(it) }
        arrowView?.let { wm.removeView(it) }
        super.onDestroy()
    }
}
