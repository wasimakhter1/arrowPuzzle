package com.example.model

enum class Direction(val dx: Int, val dy: Int) {
  UP(0, -1),
  DOWN(0, 1),
  LEFT(-1, 0),
  RIGHT(1, 0);

  fun opposite(): Direction = when (this) {
    UP -> DOWN
    DOWN -> UP
    LEFT -> RIGHT
    RIGHT -> LEFT
  }
}

data class GridPoint(val x: Int, val y: Int) {
  operator fun plus(dir: Direction): GridPoint = GridPoint(x + dir.dx, y + dir.dy)
}

data class Arrow(
  val id: Int,
  val cells: List<GridPoint>,
  val direction: Direction,
) {
  val head: GridPoint get() = cells.last()
  val tail: GridPoint get() = cells.first()
}

enum class Difficulty(val label: String) {
  TUTORIAL("Tutorial"),
  EASY("Easy"),
  NORMAL("Normal"),
  HARD("Hard"),
  EXPERT("Expert"),
}

data class PuzzleLevel(
  val levelNumber: Int,
  val cols: Int,
  val rows: Int,
  val arrows: List<Arrow>,
  val difficulty: Difficulty,
  val isDailyChallenge: Boolean = false,
  val dailyDateKey: String? = null,
  val displayTitle: String = "Level $levelNumber",
  val activeCells: Set<GridPoint>? = null,
  val shapeName: String? = null,
) {
  fun isCellActive(x: Int, y: Int): Boolean {
    if (x !in 0 until cols || y !in 0 until rows) return false
    return activeCells == null || GridPoint(x, y) in activeCells
  }
}

enum class ThemePalette(val id: String, val displayName: String, val isDark: Boolean = false) {
  CLASSIC_BLUE("classic_blue", "Sky Blue"),
  EMERALD_ZEN("emerald_zen", "Emerald Zen"),
  ROYAL_VIOLET("royal_violet", "Royal Violet"),
  MIDNIGHT_DARK("midnight_dark", "Midnight Dark", isDark = true),
}
