package com.chess.overlay

import android.graphics.Bitmap
import android.graphics.RectF

object BoardRecognizer {

    data class Result(val fen: String, val boardRect: RectF)

    fun recognize(bitmap: Bitmap): Result? {
        val w = bitmap.width; val h = bitmap.height
        val left = (w * 0.05f).toInt(); val top = (h * 0.15f).toInt()
        val right = (w * 0.95f).toInt(); val bottom = (h * 0.85f).toInt()

        var best: RectF? = null; var bestScore = 0f
        val steps = 12
        for (i in 0..steps) for (j in 0..steps) {
            val size = (minOf(right - left, bottom - top) * (0.4f + 0.6f * i / steps)).toInt()
            val x = left + ((right - left - size) * j / steps)
            val y = top + ((bottom - top - size) * (i / steps))
            val score = scoreBoard(bitmap, x, y, size)
            if (score > bestScore) { bestScore = score; best = RectF(x.toFloat(), y.toFloat(), (x + size).toFloat(), (y + size).toFloat()) }
        }
        if (best == null || bestScore < 0.15f) return null

        // FEN heuristica (posicao inicial). Para ler pecas reais, implementar classificacao por casa.
        val fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        return Result(fen, best)
    }

    private fun scoreBoard(bmp: Bitmap, x: Int, y: Int, size: Int): Float {
        val cell = size / 8
        var sum = 0f; var count = 0
        for (r in 0 until 8) for (c in 0 until 8) {
            val px = x + c * cell + cell / 2; val py = y + r * cell + cell / 2
            if (px in 0 until bmp.width && py in 0 until bmp.height) {
                val p = bmp.getPixel(px, py)
                val lum = (((p shr 16) and 0xff) + ((p shr 8) and 0xff) + (p and 0xff)) / 3f
                val expectLight = (r + c) % 2 == 0
                if (expectLight == (lum > 128)) sum += 1f
                count++
            }
        }
        return if (count == 0) 0f else sum / count
    }
}
