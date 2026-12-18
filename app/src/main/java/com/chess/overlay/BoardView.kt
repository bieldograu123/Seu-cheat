package com.chess.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class BoardView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {

    private val light = Paint().apply { color = Color.rgb(240, 217, 181) }
    private val dark = Paint().apply { color = Color.rgb(181, 136, 99) }
    private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textAlign = Paint.Align.CENTER }
    private val pieces = arrayOf(
        "rnbqkbnr", "pppppppp", "........", "........",
        "........", "........", "PPPPPPPP", "RNBQKBNR"
    )

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat()
        val cell = s / 8f
        val offsetX = (width - s) / 2f
        val offsetY = (height - s) / 2f
        for (r in 0 until 8) for (c in 0 until 8) {
            val rect = RectF(offsetX + c * cell, offsetY + r * cell,
                offsetX + (c + 1) * cell, offsetY + (r + 1) * cell)
            canvas.drawRect(rect, if ((r + c) % 2 == 0) light else dark)
            val ch = pieces[r][c]
            if (ch != '.') {
                piecePaint.textSize = cell * 0.7f
                canvas.drawText(ch.uppercase(), rect.centerX(), rect.centerY() + cell * 0.25f, piecePaint)
            }
        }
        ChessBus.boardRect = RectF(offsetX, offsetY, offsetX + s, offsetY + s)
    }
}
