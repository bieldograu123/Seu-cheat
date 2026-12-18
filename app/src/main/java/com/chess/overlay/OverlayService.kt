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
    private var arrowFrom: String? = null
    private var arrowTo: String? = null
    private var boardRect: android.graphics.RectF? = null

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

        // recebe comandos via broadcast local do ScreenCaptureService
        ChessBus.listener = { from, to, rect ->
            arrowFrom = from
            arrowTo = to
            boardRect = rect
            drawArrow()
        }
    }

    private fun toggleArrow() {
        if (arrowView != null) {
            wm.removeView(arrowView)
            arrowView = null
        } else {
            drawArrow()
        }
    }

    private fun drawArrow() {
        if (arrowView == null) {
            val view = object : View(this) {
                override fun onDraw(canvas: Canvas) {
                    val from = arrowFrom
                    val to = arrowTo
                    val rect = boardRect
                    if (from == null || to == null || rect == null) {
                        // seta padrao diagonal (teste visual)
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.CYAN; strokeWidth = 12f; style = Paint.Style.STROKE
                        }
                        val path = Path()
                        path.moveTo(width * 0.25f, height * 0.75f)
                        path.lineTo(width * 0.75f, height * 0.25f)
                        canvas.drawPath(path, p)
                        return
                    }

                    val cell = rect.width() / 8f
                    fun centerOf(sq: String): Pair<Float, Float> {
                        val file = sq[0] - 'a'
                        val rank = sq[1] - '1'
                        val x = rect.left + (file + 0.5f) * cell
                        val y = rect.top + ((7 - rank) + 0.5f) * cell
                        return x to y
                    }

                    val (sx, sy) = centerOf(from)
                    val (tx, ty) = centerOf(to)
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.CYAN; strokeWidth = 12f; style = Paint.Style.STROKE
                    }
                    canvas.drawLine(sx, sy, tx, ty, p)
                    // ponta da seta
                    val dx = tx - sx
                    val dy = ty - sy
                    val len = kotlin.math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                    if (len > 1f) {
                        val ux = dx / len
                        val uy = dy / len
                        val px = -uy
                        val py = ux
                        val head = 40f
                        val h1x = tx - ux * head + px * head * 0.5f
                        val h1y = ty - uy * head + py * head * 0.5f
                        val h2x = tx - ux * head - px * head * 0.5f
                        val h2y = ty - uy * head - py * head * 0.5f
                        canvas.drawLine(tx, ty, h1x, h1y, p)
                        canvas.drawLine(tx, ty, h2x, h2y, p)
                    }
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
        } else {
            arrowView?.invalidate()
        }
    }

    override fun onDestroy() {
        iconView?.let { wm.removeView(it) }
        arrowView?.let { wm.removeView(it) }
        ChessBus.listener = null
        super.onDestroy()
    }
}

object ChessBus {
    var listener: ((String, String, android.graphics.RectF) -> Unit)? = null
}
