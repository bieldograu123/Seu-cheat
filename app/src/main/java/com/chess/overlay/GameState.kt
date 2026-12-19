package com.chess.overlay
import java.util.concurrent.CopyOnWriteArrayList
object GameState {
    @Volatile var mySide = "w"
    @Volatile var myTurn = false
    @Volatile var lastFen = ""
    @Volatile var lastEvalCp = 0
    @Volatile var lastBestMove = ""
    @Volatile var coachTip = ""
    @Volatile var blindMode = false
    val history = CopyOnWriteArrayList<String>()
    fun pushHistory(fen: String) {
        if (history.isEmpty() || history.last() != fen) {
            history.add(fen); if (history.size > 100) history.removeAt(0)
        }
    }
}
