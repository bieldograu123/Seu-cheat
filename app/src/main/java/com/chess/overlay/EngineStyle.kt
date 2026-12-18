package com.chess.overlay

enum class EngineStyle(val label: String, val depth: Int, val skill: Int) {
    HUMAN_2500("2500 Humano", 18, 20),
    AGGRESSIVE("Agressivo", 14, 20),
    POSITIONAL("Posicional", 16, 18),
    BLITZ("Blitz", 10, 14),
    COACH("Coach (didático)", 12, 10),
    BLIND("Modo Cego", 15, 16)
}
