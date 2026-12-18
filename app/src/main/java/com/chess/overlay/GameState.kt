package com.chess.overlay

object GameState {
    @Volatile var mySide: String = "w"
    @Volatile var myTurn: Boolean = false
    @Volatile var lastFen: String = ""
    @Volatile var lastBoardSignature: Int = 0
}
