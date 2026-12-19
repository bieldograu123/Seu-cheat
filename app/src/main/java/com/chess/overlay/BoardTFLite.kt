package com.chess.overlay

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

object BoardTFLite {
    private var locator: Interpreter? = null
    private var square: Interpreter? = null
    private var contract: String = ""

    fun load(ctx: Context) {
        if (locator == null) locator = Interpreter(loadModelFile(ctx, "boardmodel/locator/locator.tflite"))
        if (square == null) square = Interpreter(loadModelFile(ctx, "boardmodel/v1all/square.tflite"))
        if (contract.isEmpty()) {
            contract = ctx.assets.open("boardmodel/v1all/contract.json")
                .bufferedReader().use { it.readText() }
        }
    }

    private fun loadModelFile(ctx: Context, asset: String): ByteBuffer {
        val fd = ctx.assets.openFd(asset)
        FileInputStream(fd.fileDescriptor).use { fis ->
            val channel = fis.channel
            val startOffset = fd.startOffset
            val declaredLength = fd.declaredLength
            return channel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
        }
    }

    fun locateBoard(bmp: Bitmap): IntArray? {
        val l = locator ?: return null
        val input = Bitmap.createScaledBitmap(bmp, 640, 640, true)
        val buf = ByteBuffer.allocateDirect(1 * 640 * 640 * 3 * 4).order(ByteOrder.nativeOrder())
        val pixels = IntArray(640 * 640)
        input.getPixels(pixels, 0, 640, 0, 0, 640, 640)
        for (p in pixels) {
            buf.putFloat(((p shr 16 and 0xFF) / 255f))
            buf.putFloat(((p shr 8 and 0xFF) / 255f))
            buf.putFloat(((p and 0xFF) / 255f))
        }
        buf.rewind()
        val out = Array(1) { FloatArray(4) }
        l.run(buf, out)
        val a = out[0]
        return if (a.size >= 4) intArrayOf(
            (a[0] * bmp.width).toInt(), (a[1] * bmp.height).toInt(),
            (a[2] * bmp.width).toInt(), (a[3] * bmp.height).toInt()
        ) else null
    }

    fun classifySquare(bmp: Bitmap): String {
        val s = square ?: return "e"
        val input = Bitmap.createScaledBitmap(bmp, 64, 64, true)
        val buf = ByteBuffer.allocateDirect(1 * 64 * 64 * 3 * 4).order(ByteOrder.nativeOrder())
        val pixels = IntArray(64 * 64)
        input.getPixels(pixels, 0, 64, 0, 0, 64, 64)
        for (p in pixels) {
            buf.putFloat(((p shr 16 and 0xFF) / 255f))
            buf.putFloat(((p shr 8 and 0xFF) / 255f))
            buf.putFloat(((p and 0xFF) / 255f))
        }
        buf.rewind()
        val out = Array(1) { FloatArray(13) }
        s.run(buf, out)
        val idx = out[0].indices.maxByOrNull { out[0][it] } ?: 12
        return listOf("wK","wQ","wR","wB","wN","wP","bK","bQ","bR","bB","bN","bP","e")[idx]
    }
}
