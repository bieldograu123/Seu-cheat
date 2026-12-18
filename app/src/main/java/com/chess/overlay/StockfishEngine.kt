package com.chess.overlay

import android.content.Context
import java.io.File
import kotlin.random.Random

object StockfishEngine {

    fun bestMove(fen: String, context: Context?): String {
        val bin = File((context?.filesDir ?: File("/data/local/tmp")), "stockfish")
        if (!bin.exists()) return "stockfish nao encontrado"
        bin.setExecutable(true)

        val proc = ProcessBuilder(bin.absolutePath)
            .redirectErrorStream(true)
            .start()
        val out = proc.outputStream.bufferedWriter()
        val inp = proc.inputStream.bufferedReader()

        val movetime = Random.nextInt(3000, 9000)

        out.write("uci\n"); out.flush()
        out.write("setoption name UCI_LimitStrength value true\n")
        out.write("setoption name UCI_Elo value 2500\n")
        out.write("setoption name MultiPV value 5\n")
        out.write("position fen $fen\n")
        out.write("go depth 18 movetime $movetime\n")
        out.flush()

        val moves = mutableListOf<Pair<String, Int>>()
        var best: String? = null

        while (true) {
            val line = inp.readLine() ?: break
            if (line.startsWith("info") && line.contains("multipv")) {
                val cp = Regex("score cp (-?\\d+)").find(line)?.groupValues?.get(1)?.toIntOrNull()
                val pv = Regex(" pv ([a-h][1-8][a-h][1-8])").find(line)?.groupValues?.get(1)
                if (pv != null && cp != null) moves.add(pv to cp)
            }
            if (line.startsWith("bestmove")) {
                best = line.split(" ")[1]
                break
            }
        }
        proc.destroy()

        if (moves.isEmpty() || best == null) return best ?: "sem resposta"

        val bestCp = moves.maxOf { it.second }
        val candidatos = moves.filter { bestCp - it.second <= 30 }.map { it.first }
        if (candidatos.isEmpty()) return best
        return candidatos.random()
    }
}
