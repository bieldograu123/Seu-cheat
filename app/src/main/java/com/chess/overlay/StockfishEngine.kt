package com.chess.overlay

import android.content.Context
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter

object StockfishEngine {
    @Volatile var style: EngineStyle = EngineStyle.HUMAN_2500

    private var proc: Process? = null
    private var writer: OutputStreamWriter? = null
    private var reader: BufferedReader? = null
    private val lock = Any()

    private fun ensure(ctx: Context) {
        if (proc != null && proc!!.isAlive) return
        val bin = File(ctx.filesDir, "stockfish")
        if (!bin.exists()) {
            ctx.assets.open("stockfish").use { i -> bin.outputStream().use { o -> i.copyTo(o) } }
            bin.setExecutable(true)
        }
        val p = ProcessBuilder(bin.absolutePath).redirectErrorStream(true).start()
        proc = p
        writer = OutputStreamWriter(p.outputStream)
        reader = BufferedReader(InputStreamReader(p.inputStream))
        uci("uci")
        uci("isready")
        uci("setoption name Threads value 2")
    }

    private fun uci(cmd: String) {
        writer?.apply { write("$cmd\n"); flush() }
    }

    private fun waitFor(token: String, timeoutMs: Long = 4000): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val line = reader?.readLine() ?: return false
            if (line.startsWith(token)) return true
        }
        return false
    }

    /** Consulta o livro de abertura embutido (assets/openings) antes do engine. */
    private fun openingFromBook(ctx: Context, fen: String): String? {
        return try {
            val dir = File(ctx.filesDir, "openings")
            if (!dir.exists()) {
                ctx.assets.list("openings")?.forEach { name ->
                    if (name.endsWith(".json") || name.endsWith(".txt")) {
                        dir.mkdirs()
                        val f = File(dir, name)
                        ctx.assets.open("openings/$name").use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                    }
                }
            }
            dir.listFiles()?.forEach { f ->
                val txt = f.readText()
                val idx = txt.indexOf(fen)
                if (idx >= 0) {
                    val line = txt.substring(idx).substringAfter("move", "").trim().split(Regex("\\s+")).firstOrNull()
                    if (!line.isNullOrBlank() && line.length in 4..5) return line
                }
            }
            null
        } catch (_: Exception) { null }
    }

    fun bestMove(fen: String, ctx: Context): String {
        synchronized(lock) {
            try {
                openingFromBook(ctx, fen)?.let { return it }
                ensure(ctx)
                val s = style
                uci("setoption name Skill Level value ${s.skill}")
                uci("position fen $fen")
                uci("go depth ${s.depth}")
                val deadline = System.currentTimeMillis() + 6000
                var move = ""
                while (System.currentTimeMillis() < deadline) {
                    val line = reader?.readLine() ?: break
                    if (line.startsWith("bestmove")) {
                        move = line.split(" ").getOrElse(1) { "" }
                        break
                    }
                }
                if (move.isNotEmpty() && move != "(none)") {
                    GameState.lastBestMove = move
                    return move
                }
                return "e2e4"
            } catch (e: Exception) {
                return "erro: ${e.message}"
            }
        }
    }

    /** Avaliação rápida em centipawns (para HUD de overlay). */
    fun evaluate(fen: String, ctx: Context): Int {
        synchronized(lock) {
            return try {
                ensure(ctx)
                uci("position fen $fen")
                uci("go depth 8")
                var cp = 0
                val deadline = System.currentTimeMillis() + 3000
                while (System.currentTimeMillis() < deadline) {
                    val line = reader?.readLine() ?: break
                    if (line.startsWith("info") && line.contains("score cp")) {
                        cp = Regex("score cp (-?\\d+)").find(line)?.groupValues?.get(1)?.toIntOrNull() ?: cp
                    }
                    if (line.startsWith("bestmove")) break
                }
                GameState.lastEvalCp = cp
                cp
            } catch (_: Exception) { 0 }
        }
    }

    fun shutdown() {
        synchronized(lock) {
            try { uci("quit"); proc?.destroy() } catch (_: Exception) { }
            proc = null; writer = null; reader = null
        }
    }
}
