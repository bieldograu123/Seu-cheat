package com.biel.cheat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

class EspView(ctx: Context) : View(ctx) {
    override fun onDraw(canvas: Canvas) {
        val s = context as CheatService
        if (!s.espEnabled) return
        val p = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = s.boxColor }
        val t = Paint().apply { color = s.targetColor; textSize = 28f }
        s.targets.forEach { tg ->
            canvas.drawRect(tg.cx - tg.w/2, tg.cy - tg.h/2, tg.cx + tg.w/2, tg.cy + tg.h/2, p)
            canvas.drawText("alvo", tg.cx - 20, tg.cy - tg.h/2 - 8, t)
        }
        val f = Paint().apply { style = Paint.Style.STROKE; color = 0x88FFFFFF.toInt(); strokeWidth = 2f }
        canvas.drawCircle(s.screenW / 2f, s.screenH / 2f, s.fov, f)
    }
}
