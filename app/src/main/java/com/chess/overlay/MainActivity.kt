package com.chess.overlay

import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private val REQ_CAPTURE = 1001

    
    private fun prepareStockfish() {
        val dest = java.io.File(filesDir, "stockfish")
        if (!dest.exists()) {
            try {
                assets.open("stockfish").use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                dest.setExecutable(true)
            } catch (e: Exception) {
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepareStockfish()
        setContentView(R.layout.activity_main)

        findViewById<Button>(R.id.btnOverlay).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Autorize 'Desenhar sobre outros apps'", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName")))
            } else {
                startForegroundService(Intent(this, OverlayService::class.java))
                Toast.makeText(this, "Overlay iniciado", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnCapture).setOnClickListener {
            val mpm = getSystemService(MediaProjectionManager::class.java)
            startActivityForResult(mpm.createScreenCaptureIntent(), REQ_CAPTURE)
        }

        findViewById<Button>(R.id.btnTest).setOnClickListener {
            thread {
                val best = StockfishEngine.bestMove(
                    fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                    context = applicationContext
                )
                runOnUiThread { Toast.makeText(this, "Stockfish: $best", Toast.LENGTH_LONG).show() }
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CAPTURE && resultCode == RESULT_OK && data != null) {
            val svc = Intent(this, ScreenCaptureService::class.java)
            svc.putExtra("resultCode", resultCode)
            svc.putExtra("data", data)
            startForegroundService(svc)
            Toast.makeText(this, "Captura autorizada", Toast.LENGTH_SHORT).show()
        }
    }
}
