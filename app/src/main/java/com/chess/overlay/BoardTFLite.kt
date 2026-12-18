package com.chess.overlay

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

object BoardTFLite {
    private var square: Interpreter? = null
    private var squareLoaded = false
    private val labels = arrayOf(".","P","N","B","R","Q","K","p","n","b","r","q","k")

    fun ensure(ctx: Context) {
        if (!squareLoaded) {
            try {
                val bytes = ctx.assets.open("boardmodel/v3-64/square.tflite").use { it.readBytes() }
                val buf = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
                buf.put(bytes); buf.rewind()
                square = Interpreter(buf)
                squareLoaded = true
            } catch (e: Exception) { }
        }
    }

    // cells: 64 bitmaps (cada uma 64x64 ou redimensionada para 64x64)
    // retorna Array(64) com o char FEN correspondente ou "." se vazia
    fun classify64(cells: List<Bitmap?>): Array<String?>? {
        val itp = square ?: return null
        return try {
            val input = ByteBuffer.allocateDirect(64 * 64 * 64 * 3 * 4).order(ByteOrder.nativeOrder())
            for (i in 0 until 64) {
                val cell = cells.getOrNull(i)
                val bmp = if (cell != null) Bitmap.createScaledBitmap(cell, 64, 64, true)
                          else Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
                for (y in 0 until 64) for (x in 0 until 64) {
                    val p = bmp.getPixel(x, y)
                    input.putFloat(((p shr 16) and 0xff) / 255f)
                    input.putFloat(((p shr 8) and 0xff) / 255f)
                    input.putFloat((p and 0xff) / 255f)
                }
            }
            input.rewind()
            val output = Array(1) { Array(64) { FloatArray(13) } }
            itp.run(input, output)

            val res = Array<String?>(64) { null }
            for (i in 0 until 64) {
                val probs = output[0][i]
                var best = 0; var bestV = -1f
                for (k in 0 until 13) if (probs[k] > bestV) { bestV = probs[k]; best = k }
                res[i] = labels[best]
            }
            res
        } catch (e: Exception) { null }
    }
}
