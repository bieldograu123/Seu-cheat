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

class MainActivity : AppCompatActivity() {
    private val REQ_CAP = 1001
    private val REQ_NOTIF = 1002
    private val styles = arrayOf("2500", "Agressivo", "Posicional", "Blitz", "Coach", "Modo Cego")

    private fun animateIn(view: View, delay: Long) {
        view.alpha = 0f; view.translationY = 60f
        view.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(500)
            .setInterpolator(DecelerateInterpolator()).start()
    }
    private fun updateSideButtons() {
        val w = findViewById<MaterialButton>(R.id.btnWhite); val b = findViewById<MaterialButton>(R.id.btnBlack)
        val t = findViewById<MaterialButton>(R.id.btnMyTurn)
        val cyan = Color.parseColor("#00E5FF"); val surf = Color.parseColor("#21262D")
        if (GameState.mySide == "w") { w.setBackgroundColor(cyan); w.setTextColor(Color.parseColor("#0D1117")); b.setBackgroundColor(surf); b.setTextColor(Color.parseColor("#E6EDF3")) }
        else { b.setBackgroundColor(cyan); b.setTextColor(Color.parseColor("#0D1117")); w.setBackgroundColor(surf); w.setTextColor(Color.parseColor("#E6EDF3")) }
        t.text = if (GameState.myTurn) "Minha vez: LIGADO" else "Minha vez: DESLIGADO"
        t.setBackgroundColor(if (GameState.myTurn) Color.parseColor("#3FB950") else surf)
        t.setTextColor(if (GameState.myTurn) Color.parseColor("#0D1117") else Color.parseColor("#E6EDF3"))
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); setContentView(R.layout.activity_main)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
        }
        val spinner = findViewById<Spinner>(R.id.spinnerStyle)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, styles)
        animateIn(findViewById(R.id.cardMain), 0); animateIn(findViewById(R.id.cardGame), 120); animateIn(findViewById(R.id.cardExtra), 240)
        findViewById<Button>(R.id.btnOverlay).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Autorize overlay", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName")))
            } else { startForegroundService(Intent(this, OverlayService::class.java)); Toast.makeText(this, "Overlay iniciado", Toast.LENGTH_SHORT).show() }
        }
        findViewById<Button>(R.id.btnCapture).setOnClickListener {
            val mpm = getSystemService(MediaProjectionManager::class.java)
            startActivityForResult(mpm.createScreenCaptureIntent(), REQ_CAP)
        }
        findViewById<Button>(R.id.btnTest).setOnClickListener { Toast.makeText(this, "Stockfish em breve", Toast.LENGTH_SHORT).show() }
        findViewById<Button>(R.id.btnBoardTest).setOnClickListener { startActivity(Intent(this, BoardTestActivity::class.java)) }
        findViewById<Button>(R.id.btnAnalyzeNow).setOnClickListener { ScreenCaptureService.analyzeNow = true; Toast.makeText(this, "Analisando...", Toast.LENGTH_SHORT).show() }
        findViewById<Button>(R.id.btnWhite).setOnClickListener { GameState.mySide = "w"; updateSideButtons() }
        findViewById<Button>(R.id.btnBlack).setOnClickListener { GameState.mySide = "b"; updateSideButtons() }
        findViewById<Button>(R.id.btnMyTurn).setOnClickListener { GameState.myTurn = !GameState.myTurn; updateSideButtons() }
        findViewById<Button>(R.id.btnBlindMode).setOnClickListener { GameState.blindMode = !GameState.blindMode; OverlayService.updateState() }
        findViewById<Button>(R.id.btnCoach).setOnClickListener { Toast.makeText(this, "Coach em breve", Toast.LENGTH_SHORT).show() }
        updateSideButtons()
    }
    override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        if (rc == REQ_CAP && res == RESULT_OK && data != null) {
            val i = Intent(this, ScreenCaptureService::class.java)
            i.putExtra("resultCode", res); i.putExtra("data", data)
            ContextCompat.startForegroundService(this, i); Toast.makeText(this, "Captura autorizada", Toast.LENGTH_SHORT).show()
        }
    }
}
