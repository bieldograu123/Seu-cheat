package com.chess.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF

object BoardRecognizer {
    data class Result(val fen: String, val boardRect: RectF)
    var sideToMove: String = "w"

    fun recognize(bitmap: Bitmap, ctx: Context?): Result? {
        if (ctx != null) BoardTFLite.ensure(ctx)

        // 1. detecta o tabuleiro (heuristica por contraste)
        val rect = detectBoard(bitmap) ?: return null

        // 2. recorta as 64 casas na ordem top-left -> bottom-right (row-major)
        val cells = ArrayList<Bitmap?>()
        val cellW = rect.width() / 8f
        val cellH = rect.height() / 8f
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val x = (rect.left + c * cellW).toInt().coerceIn(0, maxOf(0, bitmap.width - 8))
                val y = (rect.top + r * cellH).toInt().coerceIn(0, maxOf(0, bitmap.height - 8))
                val cw = minOf(cellW.toInt().coerceAtLeast(8), bitmap.width - x)
                val ch = minOf(cellH.toInt().coerceAtLeast(8), bitmap.height - y)
                cells.add(Bitmap.createBitmap(bitmap, x, y, cw, ch))
            }
        }

        // 3. classifica com TFLite
        val labels = BoardTFLite.classify64(cells)
        val rows = ArrayList<String>()
        if (labels != null) {
            for (r in 0 until 8) {
                val sb = StringBuilder(); var empty = 0
                for (c in 0 until 8) {
                    val ch = labels[r * 8 + c]
                    if (ch == "." || ch.isNullOrEmpty()) empty++
                    else {
                        if (empty > 0) { sb.append(empty); empty = 0 }
                        sb.append(ch)
                    }
                }
                if (empty > 0) sb.append(empty)
                rows.add(sb.toString())
            }
        } else {
            // fallback: posicao inicial
            rows.addAll(listOf("rnbqkbnr","pppppppp","8","8","8","8","PPPPPPPP","RNBQKBNR"))
        }

        val fenBoard = if (GameState.mySide == "b") rows.reversed().joinToString("/") else rows.joinToString("/")
        val side = if (GameState.myTurn) GameState.mySide else (if (GameState.mySide == "w") "b" else "w")
        return Result("$fenBoard $side - - 0 1", rect)
    }

    private fun detectBoard(bitmap: Bitmap): RectF? {
        val w = bitmap.width; val h = bitmap.height
        val left = (w * 0.02f).toInt(); val top = (h * 0.10f).toInt()
        val right = (w * 0.98f).toInt(); val bottom = (h * 0.90f).toInt()
        var best: RectF? = null; var bestScore = 0f
        val steps = 12
        for (i in 0..steps) for (j in 0..steps) {
            val size = (minOf(right - left, bottom - top) * (0.35f + 0.65f * i / steps)).toInt()
            val x = left + ((right - left - size) * j / steps)
            val y = top + ((bottom - top - size) * (i / steps))
            val score = score(bitmap, x, y, size)
            if (score > bestScore) { bestScore = score; best = RectF(x.toFloat(), y.toFloat(), (x + size).toFloat(), (y + size).toFloat()) }
        }
        return if (best != null && bestScore >= 0.15f) best else null
    }

    private fun score(bmp: Bitmap, x: Int, y: Int, size: Int): Float {
        val cell = size / 8; var s = 0f; var c = 0
        for (r in 0 until 8) for (f in 0 until 8) {
            val px = x + f * cell + cell / 2
            val py = y + r * cell + cell / 2
            if (px in 0 until bmp.width && py in 0 until bmp.height) {
                val p = bmp.getPixel(px, py)
                val lum = (((p shr 16) and 0xff) + ((p shr 8) and 0xff) + (p and 0xff)) / 3f
                if (((r + f) % 2 == 0) == (lum > 128)) s += 1f
                c++
            }
        }
        return if (c == 0) 0f else s / c
    }
}
