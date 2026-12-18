package com.chess.overlay

import android.content.Context
import java.io.File
import kotlin.random.Random

object StockfishEngine {

    var style: EngineStyle = EngineStyle.HUMAN_2500

    fun bestMove(fen: String, context: Context?): String {
        val bin = File((context?.filesDir ?: File("/data/local/tmp")), "stockfish")
        if (!bin.exists()) return "stockfish nao encontrado"
        bin.setExecutable(true)

        val proc = ProcessBuilder(bin.absolutePath).redirectErrorStream(true).start()
        val out = proc.outputStream.bufferedWriter()
        val inp = proc.inputStream.bufferedReader()

        val movetime = when (style) {
            EngineStyle.HUMAN_2500 -> Random.nextInt(3000, 9000)
            EngineStyle.AGGRESSIVE -> Random.nextInt(1500, 4000)
            EngineStyle.POSITIONAL -> Random.nextInt(4000, 10000)
            EngineStyle.BLITZ -> Random.nextInt(500, 1500)
        }

        out.write("uci\n"); out.flush()
        out.write("setoption name UCI_LimitStrength value true\n")
        out.write("setoption name UCI_Elo value 2500\n")
        out.write("setoption name MultiPV value 5\n")
        if (style == EngineStyle.AGGRESSIVE) out.write("setoption name Skill Level value 20\n")
        if (style == EngineStyle.POSITIONAL) out.write("setoption name Skill Level value 18\n")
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

        val margin = when (style) {
            EngineStyle.HUMAN_2500 -> 30
            EngineStyle.AGGRESSIVE -> 15
            EngineStyle.POSITIONAL -> 25
            EngineStyle.BLITZ -> 50
        }
        val bestCp = moves.maxOf { it.second }
        val cands = moves.filter { bestCp - it.second <= margin }.map { it.first }
        return cands.randomOrNull() ?: best
    }
}
