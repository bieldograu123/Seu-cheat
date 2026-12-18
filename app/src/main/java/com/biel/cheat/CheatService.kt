package com.biel.cheat

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.*
import android.content.*
import android.graphics.*
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.*
import kotlin.math.*

class CheatService : AccessibilityService() {

    private lateinit var overlay: WindowManager
    private lateinit var menuView: View
    private lateinit var espView: EspView

    var espEnabled = true
    var aimEnabled = false
    var fov = 220f
    var smooth = 0.35f
    var boxColor = Color.RED
    var targetColor = Color.GREEN

    private var projection: MediaProjection? = null
    private var vDisplay: VirtualDisplay? = null
    private var reader: ImageReader? = null
    var screenW = 0; var screenH = 0; private var density = 0

    data class Target(val cx: Float, val cy: Float, val w: Float, val h: Float)
    @Volatile var targets: List<Target> = emptyList()

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlay = getSystemService(WINDOW_SERVICE) as WindowManager
        val dm = resources.displayMetrics
        screenW = dm.widthPixels; screenH = dm.heightPixels; density = dm.densityDpi

        espView = EspView(this)
        val espParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        overlay.addView(espView, espParams)

        menuView = buildMenu()
        val menuParams = WindowManager.LayoutParams(
            320, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 40; y = 200 }
        overlay.addView(menuView, menuParams)

        val app = application as CheatApp
        if (app.grantData != null) {
            onProjectionGranted(app.grantCode, app.grantData!!)
        } else {
            startCaptureRequest()
        }
    }

    private fun buildMenu(): View {
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xCC000000.toInt())
            setPadding(24, 24, 24, 24)
        }
        fun row(label: String, init: Boolean, onChange: (Boolean) -> Unit) {
            val cb = CheckBox(this).apply { text = label; isChecked = init; setTextColor(Color.WHITE) }
            cb.setOnCheckedChangeListener { _, v -> onChange(v) }
            ll.addView(cb)
        }
        row("ESP", espEnabled) { espEnabled = it }
        row("Aimbot", aimEnabled) { aimEnabled = it }

        fun slider(label: String, min: Int, max: Int, init: Int, onChange: (Int) -> Unit) {
            val tv = TextView(this).apply { text = "$label: $init"; setTextColor(Color.WHITE) }
            val sb = SeekBar(this).apply { this.max = max - min; progress = init - min }
            sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    val v = p + min; tv.text = "$label: $v"; onChange(v)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
            ll.addView(tv); ll.addView(sb)
        }
        slider("FOV", 80, 600, fov.toInt()) { fov = it.toFloat() }
        slider("Smooth %", 5, 100, (smooth * 100).toInt()) { smooth = it / 100f }

        val aimBtn = Button(this).apply { text = "Mirar agora" }
        aimBtn.setOnClickListener { if (aimEnabled) aimAtBestTarget() }
        ll.addView(aimBtn)
        return ll
    }

    private fun startCaptureRequest() {
        val i = Intent(this, CaptureActivity::class.java)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(i)
    }

    fun onProjectionGranted(code: Int, data: Intent) {
        val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mgr.getMediaProjection(code, data)
        reader = ImageReader.newInstance(screenW, screenH, PixelFormat.RGBA_8888, 2)
        vDisplay = projection?.createVirtualDisplay(
            "cap", screenW, screenH, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader?.surface, null, null
        )
        reader?.setOnImageAvailableListener({ r ->
            val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            try { processFrame(img) } finally { img.close() }
        }, null)
    }

    private fun processFrame(img: android.media.Image) {
        val plane = img.planes[0]
        val buf = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val w = img.width; val h = img.height
        val threshold = 140
        val cols = 32; val rows = 18
        val cw = w / cols; val ch = h / rows
        val grid = Array(rows) { BooleanArray(cols) }
        for (ry in 0 until rows) for (cx in 0 until cols) {
            var sum = 0; var n = 0
            val x0 = cx * cw; val y0 = ry * ch
            for (y in y0 until min(y0 + ch, h) step 4) for (x in x0 until min(x0 + cw, w) step 4) {
                val idx = y * rowStride + x * pixelStride
                if (idx + 2 < buf.capacity()) {
                    val r = buf.get(idx).toInt() and 0xFF
                    val g = buf.get(idx + 1).toInt() and 0xFF
                    val b = buf.get(idx + 2).toInt() and 0xFF
                    sum += (r + g + b) / 3; n++
                }
            }
            grid[ry][cx] = n > 0 && (sum / n) > threshold
        }
        val visited = Array(rows) { BooleanArray(cols) }
        val out = mutableListOf<Target>()
        for (ry in 0 until rows) for (cx in 0 until cols) {
            if (grid[ry][cx] && !visited[ry][cx]) {
                var minX = cx; var maxX = cx; var minY = ry; var maxY = ry
                val q = ArrayDeque<Pair<Int,Int>>()
                q.add(ry to cx); visited[ry][cx] = true
                while (q.isNotEmpty()) {
                    val (y, x) = q.removeFirst()
                    minX = min(minX, x); maxX = max(maxX, x)
                    minY = min(minY, y); maxY = max(maxY, y)
                    for ((dy, dx) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                        val ny = y + dy; val nx = x + dx
                        if (ny in 0 until rows && nx in 0 until cols && grid[ny][nx] && !visited[ny][nx]) {
                            visited[ny][nx] = true; q.add(ny to nx)
                        }
                    }
                }
                val bw = (maxX - minX + 1) * cw; val bh = (maxY - minY + 1) * ch
                if (bw in 60..600 && bh in 80..900) {
                    out.add(Target(
                        (minX * cw + bw / 2).toFloat(),
                        (minY * ch + bh / 2).toFloat(),
                        bw.toFloat(), bh.toFloat()
                    ))
                }
            }
        }
        targets = out
        if (aimEnabled) aimAtBestTarget()
        Handler(Looper.getMainLooper()).post { espView.invalidate() }
    }

    private fun aimAtBestTarget() {
        val cx = screenW / 2f; val cy = screenH / 2f
        val best = targets.minByOrNull { hypot(it.cx - cx, it.cy - cy) } ?: return
        val dx = best.cx - cx; val dy = best.cy - cy
        val dist = hypot(dx, dy)
        if (dist > fov) return
        val jx = cx + dx * smooth; val jy = cy + dy * smooth
        dispatchGesture(
            GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(
                    Path().apply { moveTo(cx, cy); lineTo(jx, jy) }, 0, 80
                )).build(), null, null
        )
    }

    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() {
        super.onDestroy()
        vDisplay?.release(); projection?.stop()
        overlay.removeView(espView); overlay.removeView(menuView)
    }
}
