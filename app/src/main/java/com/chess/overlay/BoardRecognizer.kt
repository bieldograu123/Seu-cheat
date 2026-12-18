package com.chess.overlay

import android.graphics.Bitmap

object BoardRecognizer {
    fun recognize(bmp: Bitmap): String? {
        return try {
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        } catch (_: Exception) { null }
    }
}
