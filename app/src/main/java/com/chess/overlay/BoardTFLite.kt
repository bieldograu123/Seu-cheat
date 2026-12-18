package com.chess.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

object BoardTFLite {
    private var locator: Interpreter? = null
    private var square: Interpreter? = null
    private var locatorLoaded = false
    private var squareLoaded = false

    fun ensure(ctx: Context) {
        if (!locatorLoaded) {
            try {
                val m = ctx.assets.open("boardmodel/locator/locator.tflite").use { it.readBytes() }
                val buf = ByteBuffer.allocateDirect(m.size).order(ByteOrder.nativeOrder())
                buf.put(m); buf.rewind()
                locator = Interpreter(buf)
                locatorLoaded = true
            } catch (e: Exception) { }
        }
        if (!squareLoaded) {
            try {
                val m = ctx.assets.open("boardmodel/v3-64/square.tflite").use { it.readBytes() }
                val buf = ByteBuffer.allocateDirect(m.size).order(ByteOrder.nativeOrder())
                buf.put(m); buf.rewind()
                square = Interpreter(buf)
                squareLoaded = true
            } catch (e: Exception) { }
        }
    }

    // Detecta a area do tabuleiro (retorna null se nao carregou ou nao achou)
    fun detectBoard(bmp: Bitmap): RectF? {
        val itp = locator ?: return null
        return try {
            // O modelo do APK espera entrada 256x256 (ajustar se o output shape diferir)
            val small = Bitmap.createScaledBitmap(bmp, 256, 256, true)
            val input = ByteBuffer.allocateDirect(256 * 256 * 3).order(ByteOrder.nativeOrder())
            for (y in 0 until 256) for (x in 0 until 256) {
                val p = small.getPixel(x, y)
                input.put(((p shr 16) and 0xff).toByte())
                input.put(((p shr 8) and 0xff).toByte())
                input.put((p and 0xff).toByte())
            }
            input.rewind()
            val out = Array(1) { FloatArray(4) } // x1,y1,x2,y2 (ajustar conforme contract.json)
            itp.run(input, out)
            val o = out[0]
            RectF(o[0] * bmp.width, o[1] * bmp.height, o[2] * bmp.width, o[3] * bmp.height)
        } catch (e: Exception) { null }
    }

    // Classifica as 64 casas: retorna array 8x8 de indice de peca (0..11) ou -1 (vazia)
    fun classifyCells(bmp: Bitmap, rect: RectF): Array<IntArray>? {
        val itp = square ?: return null
        return try {
            val cellW = rect.width() / 8f; val cellH = rect.height() / 8f
            val res = Array(8) { IntArray(8) { -1 } }
            val inputSize = 64
            for (r in 0 until 8) for (c in 0 until 8) {
                val x = (rect.left + c * cellW).toInt().coerceIn(0, bmp.width - 1)
                val y = (rect.top + r * cellH).toInt().coerceIn(0, bmp.height - 1)
                val cw = cellW.toInt().coerceAtLeast(8).coerceAtMost(bmp.width - x)
                val ch = cellH.toInt().coerceAtLeast(8).coerceAtMost(bmp.height - y)
                val cell = Bitmap.createBitmap(bmp, x, y, cw, ch)
                val small = Bitmap.createScaledBitmap(cell, inputSize, inputSize, true)
                val input = ByteBuffer.allocateDirect(inputSize * inputSize * 3).order(ByteOrder.nativeOrder())
                for (yy in 0 until inputSize) for (xx in 0 until inputSize) {
                    val p = small.getPixel(xx, yy)
                    input.put(((p shr 16) and 0xff).toByte())
                    input.put(((p shr 8) and 0xff).toByte())
                    input.put((p and 0xff).toByte())
                }
                input.rewind()
                val out = Array(1) { FloatArray(13) } // 12 pecas + vazia (ajustar conforme contract.json)
                itp.run(input, out)
                var best = -1; var bestV = -1f
                for (i in out[0].indices) {
                    if (out[0][i] > bestV) { bestV = out[0][i]; best = i }
                }
                res[r][c] = best
            }
            res
        } catch (e: Exception) { null }
    }
}
