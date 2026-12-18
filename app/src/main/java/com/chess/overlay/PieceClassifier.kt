package com.chess.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color

object PieceClassifier {
    private val names = arrayOf("wP","wN","wB","wR","wQ","wK","bP","bN","bB","bR","bQ","bK")

    fun load(ctx: Context): Map<String, FloatArray> {
        val m = HashMap<String, FloatArray>()
        for (n in names) {
            try {
                val b = ctx.assets.open("pieces/$n.png").use { BitmapFactory.decodeStream(it) }
                m[n] = gray(Bitmap.createScaledBitmap(b, 64, 64, true))
            } catch (e: Exception) { }
        }
        return m
    }

    private fun gray(bmp: Bitmap): FloatArray {
        val w = bmp.width; val h = bmp.height; val a = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val p = bmp.getPixel(x, y)
            a[y * w + x] = (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)) / 255f
        }
        return a
    }

    fun classify(cell: Bitmap, templates: Map<String, FloatArray>): String {
        if (templates.isEmpty()) return "."
        val g = gray(Bitmap.createScaledBitmap(cell, 64, 64, true))
        val mean = g.average().toFloat(); var vs = 0f
        for (v in g) vs += (v - mean) * (v - mean)
        if (vs / g.size < 0.002f) return "."
        var best = "."; var bestErr = Float.MAX_VALUE
        for ((n, t) in templates) {
            var e = 0f
            for (i in g.indices) { val d = g[i] - t[i]; e += d * d }
            if (e < bestErr) { bestErr = e; best = n }
        }
        return best
    }
}
