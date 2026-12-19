package com.chess.overlay

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private val REQ_CAP = 1001
    private val REQ_NOTIF = 1002
    private val styles = arrayOf("2500 Humano", "Agressivo", "Posicional", "Blitz", "Coach", "Modo Cego")

    private fun prepStockfish(); try { BoardTFLite.load(applicationContext) } catch (_: Exception) { } {
        val d = java.io.File(filesDir, "stockfish")
        if (!d.exists()) {
            try {
                assets.open("stockfish").use { i -> d.outputStream().use { o -> i.copyTo(o) } }
                d.setExecutable(true)
            } catch (_: Exception) { }
        }
    }

    private fun animateIn(view: View, delay: Long) {
        view.alpha = 0f; view.translationY = 60f
        view.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(500)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    private fun updateSideButtons() {
        val w = findViewById<MaterialButton>(R.id.btnWhite)
        val b = findViewById<MaterialButton>(R.id.btnBlack)
        val t = findViewById<MaterialButton>(R.id.btnMyTurn)
        val cyan = Color.parseColor("#00E5FF"); val surf = Color.parseColor("#21262D")
        if (GameState.mySide == "w") {
            w.setBackgroundColor(cyan); w.setTextColor(Color.parseColor("#0D1117"))
            b.setBackgroundColor(surf); b.setTextColor(Color.parseColor("#E6EDF3"))
        } else {
            b.setBackgroundColor(cyan); b.setTextColor(Color.parseColor("#0D1117"))
            w.setBackgroundColor(surf); w.setTextColor(Color.parseColor("#E6EDF3"))
        }
        t.text = if (GameState.myTurn) "Minha vez: LIGADO" else "Minha vez: DESLIGADO"
        t.setBackgroundColor(if (GameState.myTurn) Color.parseColor("#3FB950") else surf)
        t.setTextColor(if (GameState.myTurn) Color.parseColor("#0D1117") else Color.parseColor("#E6EDF3"))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepStockfish(); try { BoardTFLite.load(applicationContext) } catch (_: Exception) { }
        setContentView(R.layout.activity_main)

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
        }

        val spinner = findViewById<Spinner>(R.id.spinnerStyle)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, styles)

        animateIn(findViewById(R.id.cardMain), 0)
        animateIn(findViewById(R.id.cardGame), 120)
        animateIn(findViewById(R.id.cardExtra), 240)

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
            startActivityForResult(mpm.createScreenCaptureIntent(), REQ_CAP)
        }

        findViewById<Button>(R.id.btnTest).setOnClickListener {
            StockfishEngine.style = when (spinner.selectedItemPosition) {
                0 -> EngineStyle.HUMAN_2500
                1 -> EngineStyle.AGGRESSIVE
                2 -> EngineStyle.POSITIONAL
                3 -> EngineStyle.BLITZ
                4 -> EngineStyle.COACH
                else -> EngineStyle.BLIND
            }
            thread {
                val r = try {
                    StockfishEngine.bestMove("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", applicationContext)
                } catch (e: Exception) { "erro: ${e.message}" }
                runOnUiThread { Toast.makeText(this, "Stockfish: $r", Toast.LENGTH_LONG).show() }
            }
        }

        findViewById<Button>(R.id.btnBoardTest).setOnClickListener {
            startActivity(Intent(this, BoardTestActivity::class.java))
        }

        findViewById<Button>(R.id.btnAnalyzeNow).setOnClickListener {
            ScreenCaptureService.analyzeNow = true
            Toast.makeText(this, "Analisando próximo frame...", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnWhite).setOnClickListener {
            GameState.mySide = "w"; updateSideButtons()
        }
        findViewById<Button>(R.id.btnBlack).setOnClickListener {
            GameState.mySide = "b"; updateSideButtons()
        }
        findViewById<Button>(R.id.btnMyTurn).setOnClickListener {
            GameState.myTurn = !GameState.myTurn
            GameState.lastFen = ""
            updateSideButtons()
        }

        findViewById<Button>(R.id.btnBlindMode)?.setOnClickListener {
            GameState.blindMode = !GameState.blindMode
            Toast.makeText(this, "Modo Cego: ${if (GameState.blindMode) "LIGADO" else "DESLIGADO"}", Toast.LENGTH_SHORT).show()
            OverlayService.updateState()
        }

        findViewById<Button>(R.id.btnCoach)?.setOnClickListener {
            thread {
                val tip = StockfishEngine.evaluate(GameState.lastFen, applicationContext)
                runOnUiThread {
                    Toast.makeText(this, "Eval: $tip cp", Toast.LENGTH_LONG).show()
                }
            }
        }

        updateSideButtons()
    }

    override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        if (rc == REQ_CAP && res == RESULT_OK && data != null) {
            val i = Intent(this, ScreenCaptureService::class.java)
            i.putExtra("resultCode", res); i.putExtra("data", data)
            ContextCompat.startForegroundService(this, i)
            Toast.makeText(this, "Captura autorizada", Toast.LENGTH_SHORT).show()
        }
    }
}
