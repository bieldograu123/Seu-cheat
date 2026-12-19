package com.chess.overlay

import android.graphics.Bitmap

object BoardRecognizer {
    fun recognize(bmp: Bitmap): String? {
        return try {
            val box = BoardTFLite.locateBoard(bmp) ?: return fallback()
            val left = box[0]; val top = box[1]; val right = box[2]; val bottom = box[3]
            val w = right - left; val h = bottom - top
            if (w <= 0 || h <= 0) return fallback()
            val sq = w / 8
            val rows = StringBuilder()
            for (r in 0 until 8) {
                var empty = 0
                val row = StringBuilder()
                for (c in 0 until 8) {
                    val x = left + c * sq
                    val y = top + r * sq
                    val tile = Bitmap.createBitmap(bmp, x, y, sq, sq)
                    val label = BoardTFLite.classifySquare(tile)
                    if (label == "e") {
                        empty++
                    } else {
                        if (empty > 0) { row.append(empty); empty = 0 }
                        row.append(toFenChar(label))
                    }
                }
                if (empty > 0) row.append(empty)
                rows.append(row)
                if (r < 7) rows.append("/")
            }
            val fen = "$rows w KQkq - 0 1"
            GameState.lastFen = fen
            GameState.pushHistory(fen)
            fen
        } catch (e: Exception) {
            fallback()
        }
    }

    private fun toFenChar(label: String): Char = when (label) {
        "wK" -> 'K'; "wQ" -> 'Q'; "wR" -> 'R'; "wB" -> 'B'; "wN" -> 'N'; "wP" -> 'P'
        "bK" -> 'k'; "bQ" -> 'q'; "bR" -> 'r'; "bB" -> 'b'; "bN" -> 'n'; "bP" -> 'p'
        else -> '1'
    }

    private fun fallback(): String = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
}
