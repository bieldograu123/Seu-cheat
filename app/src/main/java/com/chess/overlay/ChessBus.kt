package com.chess.overlay

import android.graphics.RectF

object ChessBus {
    var listener: ((String, String, RectF) -> Unit)? = null
    var boardRect: RectF? = null
}
