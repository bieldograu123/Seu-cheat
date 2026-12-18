package com.chess.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF

object BoardRecognizer {
    data class Result(val fen: String, val boardRect: RectF)
    var sideToMove: String = "w"

    fun recognize(bitmap: Bitmap, ctx: Context?): Result? {
        if (ctx != null) BoardTFLite.ensure(ctx)

        // 1. tenta TFLite para achar o tabuleiro
        val rectTf = BoardTFLite.detectBoard(bitmap)
        if (rectTf != null && rectTf.width() > 100f && rectTf.height() > 100f) {
            val cells = BoardTFLite.classifyCells(bitmap, rectTf)
            if (cells != null) {
                val rows = ArrayList<String>()
                for (r in 0 until 8) {
                    val sb = StringBuilder(); var empty = 0
                    for (c in 0 until 8) {
                        val idx = cells[r][c]
                        if (idx < 0 || idx == 12) empty++
                        else {
                            if (empty > 0) { sb.append(empty); empty = 0 }
                            sb.append(fenFromIdx(idx))
                        }
                    }
                    if (empty > 0) sb.append(empty)
                    rows.add(sb.toString())
                }
                val fenBoard = if (GameState.mySide == "b") rows.reversed().joinToString("/") else rows.joinToString("/")
                val side = if (GameState.myTurn) GameState.mySide else (if (GameState.mySide == "w") "b" else "w")
                return Result("$fenBoard $side - - 0 1", rectTf)
            }
        }

        // 2. fallback heuristico por contraste (o que ja existia)
        return recognizeHeuristic(bitmap, ctx)
    }

    private fun fenFromIdx(idx: Int): String = when (idx) {
        0 -> "P"; 1 -> "N"; 2 -> "B"; 3 -> "R"; 4 -> "Q"; 5 -> "K"
        6 -> "p"; 7 -> "n"; 8 -> "b"; 9 -> "r"; 10 -> "q"; 11 -> "k"
        else -> ""
    }

    private fun recognizeHeuristic(bitmap: Bitmap, ctx: Context?): Result? {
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
        if (best == null || bestScore < 0.15f) return null
        val fenBoard = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR"
        val side = if (GameState.myTurn) GameState.mySide else (if (GameState.mySide == "w") "b" else "w")
        return Result("$fenBoard $side - - 0 1", best)
    }

    private fun score(bmp: Bitmap, x: Int, y: Int, size: Int): Float {
        val cell = size / 8; var s = 0f; var c = 0
        for (r in 0 until 8) for (f in 0 until 8) {
            val px = x + f * cell + cell / 2; val py = y + r * cell + cell / 2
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
