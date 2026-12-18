package com.chess.overlay

import java.util.concurrent.CopyOnWriteArrayList

object GameState {
    @Volatile var mySide: String = "w"
    @Volatile var myTurn: Boolean = false
    @Volatile var lastFen: String = ""
    @Volatile var lastEvalCp: Int = 0
    @Volatile var lastBestMove: String = ""
    @Volatile var coachTip: String = ""
    @Volatile var blindMode: Boolean = false
    @Volatile var autoMoveEnabled: Boolean = false

    val history = CopyOnWriteArrayList<String>()

    fun pushHistory(fen: String) {
        if (history.isEmpty() || history.last() != fen) {
            history.add(fen)
            if (history.size > 100) history.removeAt(0)
        }
    }

    fun reset() {
        lastFen = ""
        lastEvalCp = 0
        lastBestMove = ""
        coachTip = ""
        history.clear()
    }
}
