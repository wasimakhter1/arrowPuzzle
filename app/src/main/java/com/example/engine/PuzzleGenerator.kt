package com.example.engine

import com.example.model.Arrow
import com.example.model.Difficulty
import com.example.model.Direction
import com.example.model.GridPoint
import com.example.model.PuzzleLevel
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

object PuzzleGenerator {

  private enum class BoardShape(
    val label: String,
    val approxFill: Float,
    val aspectColsOverRows: Float,
  ) {
    RECTANGLE("Classic", 1.00f, 0.92f),
    HEART("Heart", 0.62f, 1.08f),
    TROPHY("Trophy", 0.48f, 0.96f),
    DIAMOND("Diamond", 0.52f, 1.00f),
    STAR("Star", 0.44f, 1.04f),
    CROWN("Crown", 0.57f, 1.22f),
    SHIELD("Shield", 0.72f, 0.92f),
    HOURGLASS("Hourglass", 0.58f, 0.92f),
  }

  private val SHAPED_ROTATION = listOf(
    BoardShape.HEART,
    BoardShape.TROPHY,
    BoardShape.STAR,
    BoardShape.DIAMOND,
    BoardShape.CROWN,
    BoardShape.SHIELD,
    BoardShape.HOURGLASS,
  )

  private val DIR_PERMS: Array<Array<Direction>> = run {
    val perms = ArrayList<Array<Direction>>(24)
    val dirs = Direction.entries
    for (a in dirs) for (b in dirs) if (b != a) for (c in dirs) if (c != a && c != b) for (d in dirs) {
      if (d != a && d != b && d != c) perms.add(arrayOf(a, b, c, d))
    }
    perms.toTypedArray()
  }

  private val levelCache = java.util.concurrent.ConcurrentHashMap<Int, PuzzleLevel>()
  private val dailyCache = java.util.concurrent.ConcurrentHashMap<String, PuzzleLevel>()

  fun clearCaches() {
    levelCache.clear()
    dailyCache.clear()
  }

  fun prewarmLevel(levelNumber: Int) {
    val safeLevel = levelNumber.coerceAtLeast(1)
    if (!levelCache.containsKey(safeLevel)) {
      generateLevel(safeLevel)
    }
  }

  fun prewarmDailyChallenge(dateKey: String, displayTitle: String) {
    if (!dailyCache.containsKey(dateKey)) {
      generateDailyChallenge(dateKey, displayTitle)
    }
  }

  fun generateLevel(levelNumber: Int): PuzzleLevel {
    val safeLevel = levelNumber.coerceAtLeast(1)
    levelCache[safeLevel]?.let { return it }
    val generated = when (safeLevel) {
      1 -> createLevel1()
      2 -> createLevel2()
      else -> {
        val spec = levelSpecFor(safeLevel)
        val seed = safeLevel * 2654435761L + 1013904223L
        val activeCells = spec.precomputedMask ?: buildShapeMask(spec.shape, spec.cols, spec.rows)
        val arrows = generateSolvableArrows(
          cols = spec.cols,
          rows = spec.rows,
          activeMask = activeCells,
          minLen = spec.minLen,
          maxLen = spec.maxLen,
          bendProbability = spec.bendProb,
          targetFill = spec.targetFill,
          dependencyWeight = spec.dependencyWeight,
          hardBias = spec.hardBias,
          seed = seed,
        )
        PuzzleLevel(
          levelNumber = safeLevel,
          cols = spec.cols,
          rows = spec.rows,
          arrows = arrows,
          difficulty = spec.difficulty,
          isDailyChallenge = false,
          displayTitle = "Level $safeLevel",
          activeCells = if (spec.shape == BoardShape.RECTANGLE) null else activeCells,
          shapeName = if (spec.shape == BoardShape.RECTANGLE) null else spec.shape.label,
        )
      }
    }
    if (levelCache.size >= 18) levelCache.clear()
    levelCache[safeLevel] = generated
    return generated
  }

  private fun levelSpecFor(levelNumber: Int): LevelSpec {
    return when {
      // Strictly increasing grid size & difficulty on EVERY level 3..20
      levelNumber in 3..20 -> {
        val (cols, rows) = when (levelNumber) {
          3 -> 8 to 9
          4 -> 11 to 12
          5 -> 14 to 15   // ~34-38 arrows matching Level 5 reference
          6 -> 14 to 16
          7 -> 15 to 16
          8 -> 15 to 17
          9 -> 16 to 17
          10 -> 16 to 18
          11 -> 16 to 19
          12 -> 17 to 19
          13 -> 17 to 20
          14 -> 18 to 20
          15 -> 18 to 21
          16 -> 19 to 21
          17 -> 19 to 22
          18 -> 20 to 22
          19 -> 20 to 23
          else -> 21 to 23
        }
        val t = levelNumber - 3
        val difficulty = when {
          levelNumber <= 3 -> Difficulty.NORMAL
          levelNumber <= 9 -> Difficulty.HARD
          else -> Difficulty.EXPERT
        }
        val minLen = when {
          levelNumber <= 8 -> 3
          else -> 4
        }
        val maxLen = when {
          levelNumber == 3 -> 8
          levelNumber == 4 -> 9
          levelNumber == 5 -> 10
          levelNumber == 6 -> 11
          levelNumber <= 10 -> 12
          else -> 12 + ((levelNumber - 10) * 8) / 10
        }
        LevelSpec(
          cols = cols,
          rows = rows,
          shape = BoardShape.RECTANGLE,
          difficulty = difficulty,
          minLen = minLen,
          maxLen = maxLen,
          bendProb = (0.84f + (t / 17f) * 0.11f).coerceAtMost(0.95f),
          targetFill = (0.965f + (t / 17f) * 0.02f).coerceAtMost(0.985f),
          dependencyWeight = 115 + t * 9,
          hardBias = (0.58f + (t / 8f) * 0.42f).coerceIn(0.58f, 1.0f),
        )
      }
      // Unlimited Levels 21+: Shaped boards growing in active cells & complexity EVERY single level
      else -> {
        val idx = levelNumber - 21
        val shape = SHAPED_ROTATION[idx % SHAPED_ROTATION.size]
        val extraAfter65 = (levelNumber - 65).coerceAtLeast(0)
        val linearPart = (levelNumber - 20).coerceAtMost(45) * 35
        val unlimitedPart = (kotlin.math.sqrt(extraAfter65.toDouble()) * 58.0).toInt()
        val targetActiveCells = (535 + linearPart + unlimitedPart).coerceAtMost(2500)

        val (cols, rows, mask) = dimensionsForActiveTarget(shape, targetActiveCells)
        val minLen = if (levelNumber <= 38) 3 else 4
        val maxLen = (21 + (idx + 1) / 4).coerceAtMost(30)
        val bendProb = (0.91f + (idx + 1) * 0.0015f).coerceAtMost(0.96f)
        val dependencyWeight = (220 + (idx + 1) * 3).coerceAtMost(340)
        val targetFill = (0.975f + (idx + 1) * 0.0005f).coerceAtMost(0.99f)

        LevelSpec(
          cols = cols,
          rows = rows,
          shape = shape,
          difficulty = Difficulty.EXPERT,
          minLen = minLen,
          maxLen = maxLen,
          bendProb = bendProb,
          targetFill = targetFill,
          dependencyWeight = dependencyWeight,
          hardBias = 1.0f,
          precomputedMask = mask,
        )
      }
    }
  }

  private fun dimensionsForActiveTarget(
    shape: BoardShape,
    targetActiveCells: Int,
  ): Triple<Int, Int, Set<GridPoint>> {
    val estBoxArea = (targetActiveCells / shape.approxFill) * 0.72
    var rows = kotlin.math.sqrt(estBoxArea / shape.aspectColsOverRows).toInt().coerceAtLeast(16)
    var cols = (rows * shape.aspectColsOverRows).toInt().coerceAtLeast(16)
    var mask = buildShapeMask(shape, cols, rows)
    var shrinkGuard = 0
    while (mask.size >= targetActiveCells && cols > 14 && rows > 14 && shrinkGuard < 20) {
      if (shrinkGuard % 2 == 0) cols-- else rows--
      mask = buildShapeMask(shape, cols, rows)
      shrinkGuard++
    }
    var guard = 0
    while (mask.size < targetActiveCells && guard < 60) {
      if (guard % 2 == 0) cols++ else rows++
      mask = buildShapeMask(shape, cols, rows)
      guard++
    }
    return Triple(cols, rows, mask)
  }

  fun generateDailyChallenge(dateKey: String, displayTitle: String): PuzzleLevel {
    dailyCache[dateKey]?.let { cached ->
      return if (cached.displayTitle == displayTitle) cached else cached.copy(displayTitle = displayTitle)
    }
    val hash = dateKey.fold(1125899906842597L) { acc, c -> acc * 31L + c.code }
    val dayOfMonth = dateKey.substringAfterLast("-").toIntOrNull() ?: 1
    // Daily Challenges are always Expert with large shaped & deeply locked 1-3 way boards
    val shape = when (dayOfMonth % 6) {
      0 -> BoardShape.TROPHY
      1 -> BoardShape.HEART
      2 -> BoardShape.STAR
      3 -> BoardShape.CROWN
      4 -> BoardShape.DIAMOND
      else -> BoardShape.RECTANGLE
    }
    val (cols, rows, activeCells) = dimensionsForActiveTarget(shape, 660)
    val arrows = generateSolvableArrows(
      cols = cols,
      rows = rows,
      activeMask = activeCells,
      minLen = 5,
      maxLen = 32,
      bendProbability = 0.94f,
      targetFill = 0.985f,
      dependencyWeight = 310,
      hardBias = 1.0f,
      seed = hash,
    )
    val generated = PuzzleLevel(
      levelNumber = dayOfMonth,
      cols = cols,
      rows = rows,
      arrows = arrows,
      difficulty = Difficulty.EXPERT,
      isDailyChallenge = true,
      dailyDateKey = dateKey,
      displayTitle = displayTitle,
      activeCells = if (shape == BoardShape.RECTANGLE) null else activeCells,
      shapeName = if (shape == BoardShape.RECTANGLE) null else shape.label,
    )
    if (dailyCache.size >= 18) dailyCache.clear()
    dailyCache[dateKey] = generated
    return generated
  }

  private fun buildShapeMask(shape: BoardShape, cols: Int, rows: Int): Set<GridPoint> {
    if (shape == BoardShape.RECTANGLE) {
      val set = HashSet<GridPoint>(cols * rows)
      for (x in 0 until cols) {
        for (y in 0 until rows) {
          set.add(GridPoint(x, y))
        }
      }
      return set
    }

    val raw = Array(cols) { BooleanArray(rows) }
    for (x in 0 until cols) {
      for (y in 0 until rows) {
        val nx = (x.toFloat() / (cols - 1).coerceAtLeast(1)) * 2f - 1f // -1..1
        val ny = (y.toFloat() / (rows - 1).coerceAtLeast(1)) * 2f - 1f // -1..1 (top = -1, bottom = +1)

        raw[x][y] = when (shape) {
          BoardShape.HEART -> {
            // Classic upright heart curve: y flipped so +1 is top
            val hx = nx * 1.15f
            val hy = -ny * 1.15f + 0.12f
            val a = hx * hx + hy * hy - 1f
            (a * a * a - hx * hx * hy * hy * hy) <= 0.03f
          }

          BoardShape.TROPHY -> {
            val ax = abs(nx)
            when {
              // Top cup rim & bowl (ny in -0.96 .. 0.18)
              ny < 0.18f -> {
                val bowlHalfW = when {
                  ny < -0.52f -> 0.56f
                  ny < -0.10f -> 0.54f - ((ny + 0.52f) / 0.42f) * 0.14f
                  else -> 0.40f - ((ny + 0.10f) / 0.28f) * 0.26f
                }
                val inBowl = ax <= bowlHalfW && ny >= -0.95f
                // Side handles (ny in -0.82 .. -0.12)
                val inOuterHandle = ny in -0.82f..-0.12f && ax in 0.56f..0.96f
                val inHandleHole = ny in -0.68f..-0.28f && ax in 0.62f..0.80f
                val inHandleBridge = (ny in -0.82f..-0.66f || ny in -0.30f..-0.12f) && ax in 0.50f..0.88f
                inBowl || (inOuterHandle && !inHandleHole) || inHandleBridge
              }
              // Narrow stem (ny in 0.18 .. 0.56)
              ny < 0.56f -> ax <= 0.14f
              // Stepped pedestal base (ny in 0.56 .. 0.98)
              ny < 0.74f -> ax <= 0.44f
              ny < 0.86f -> ax <= 0.64f
              else -> ax <= 0.82f
            }
          }

          BoardShape.DIAMOND -> {
            abs(nx) * 0.98f + abs(ny) * 0.98f <= 1.04f
          }

          BoardShape.STAR -> {
            // 5-pointed star polygon distance test
            val angle = atan2(ny.toDouble(), nx.toDouble()) + Math.PI / 2.0
            val r = hypot(nx.toDouble(), ny.toDouble())
            val sector = ((angle % (2.0 * Math.PI / 5.0)) + (2.0 * Math.PI / 5.0)) % (2.0 * Math.PI / 5.0)
            val halfSector = Math.PI / 5.0
            val distFromSpike = abs(sector - halfSector)
            val maxR = 0.44 + 0.54 * (1.0 - (distFromSpike / halfSector)).pow(1.45)
            r <= maxR
          }

          BoardShape.CROWN -> {
            val ax = abs(nx)
            when {
              ny > 0.45f -> ax <= 0.86f
              ny > -0.10f -> ax <= 0.88f
              else -> {
                // 3 peaks: center peak at x=0, side peaks at |x|=0.72
                val centerPeak = ax <= ((-ny + 0.10f) * -0.5f + 0.42f).coerceAtLeast(0.10f) && ax <= 0.34f
                val sidePeak = abs(ax - 0.68f) <= ((-ny + 0.10f) * -0.35f + 0.30f).coerceAtLeast(0.08f)
                centerPeak || sidePeak
              }
            }
          }

          BoardShape.SHIELD -> {
            val ax = abs(nx)
            if (ny < 0.10f) {
              ax <= 0.88f && ny >= -0.92f
            } else {
              val t = (ny - 0.10f) / 0.88f
              ax <= 0.88f * (1f - t * t * 0.95f) && ny <= 0.96f
            }
          }

          BoardShape.HOURGLASS -> {
            val waist = 0.22f + abs(ny).pow(1.25f) * 0.72f
            abs(nx) <= waist && abs(ny) <= 0.94f
          }

          BoardShape.RECTANGLE -> true
        }
      }
    }

    // Prune isolated 1-cell islands so every active cell can belong to a >= 2-cell arrow
    var changed = true
    while (changed) {
      changed = false
      for (x in 0 until cols) {
        for (y in 0 until rows) {
          if (!raw[x][y]) continue
          var deg = 0
          for (d in Direction.entries) {
            val nx = x + d.dx
            val ny = y + d.dy
            if (nx in 0 until cols && ny in 0 until rows && raw[nx][ny]) deg++
          }
          if (deg == 0) {
            raw[x][y] = false
            changed = true
          }
        }
      }
    }

    val result = HashSet<GridPoint>()
    for (x in 0 until cols) {
      for (y in 0 until rows) {
        if (raw[x][y]) result.add(GridPoint(x, y))
      }
    }
    return result
  }

  fun findFirstObstacle(
    arrow: Arrow,
    remainingArrows: List<Arrow>,
    cols: Int,
    rows: Int,
  ): GridPoint? {
    val occupied = HashSet<GridPoint>(remainingArrows.size * 5)
    for (other in remainingArrows) {
      for (cell in other.cells) {
        if (other.id != arrow.id || cell != arrow.head) {
          occupied.add(cell)
        }
      }
    }
    var cur = arrow.head + arrow.direction
    while (cur.x in 0 until cols && cur.y in 0 until rows) {
      if (cur in occupied) return cur
      cur += arrow.direction
    }
    return null
  }

  fun findSolvableArrowId(
    remainingArrows: List<Arrow>,
    cols: Int,
    rows: Int,
  ): Int? {
    return remainingArrows.firstOrNull { findFirstObstacle(it, remainingArrows, cols, rows) == null }?.id
  }

  fun canSolveAll(arrows: List<Arrow>, cols: Int, rows: Int): Boolean {
    if (arrows.isEmpty()) return false
    return analyzeComplexity(arrows, cols, rows).fullySolvable
  }

  fun isValidArrowGeometry(arrows: List<Arrow>, cols: Int, rows: Int): Boolean {
    if (arrows.isEmpty()) return false
    val seen = HashSet<GridPoint>(arrows.size * 6)
    for (arrow in arrows) {
      val cells = arrow.cells
      if (cells.size < 2) return false
      for (i in cells.indices) {
        val c = cells[i]
        if (c.x !in 0 until cols || c.y !in 0 until rows) return false
        if (!seen.add(c)) return false
        if (i > 0 && gridDistance(cells[i - 1], c) != 1) return false
      }
      val expectedDir = directionBetween(cells[cells.size - 2], cells.last())
      if (arrow.direction != expectedDir) return false
    }
    return true
  }

  private fun createLevel1(): PuzzleLevel {
    // Compact 4x4 tutorial where only 1 arrow is initially clear and every arrow matches its head direction
    val arrows = listOf(
      Arrow(1, listOf(GridPoint(1, 2), GridPoint(2, 2), GridPoint(2, 1), GridPoint(1, 1)), Direction.LEFT),
      Arrow(2, listOf(GridPoint(0, 2), GridPoint(0, 1)), Direction.UP),
      Arrow(3, listOf(GridPoint(0, 0), GridPoint(1, 0), GridPoint(2, 0)), Direction.RIGHT),
      Arrow(4, listOf(GridPoint(3, 0), GridPoint(3, 1), GridPoint(3, 2)), Direction.DOWN),
      Arrow(5, listOf(GridPoint(0, 3), GridPoint(1, 3), GridPoint(2, 3), GridPoint(3, 3)), Direction.RIGHT),
    )
    return PuzzleLevel(
      levelNumber = 1,
      cols = 4,
      rows = 4,
      arrows = arrows,
      difficulty = Difficulty.TUTORIAL,
      displayTitle = "Level 1",
    )
  }

  private fun createLevel2(): PuzzleLevel {
    val mask = buildShapeMask(BoardShape.RECTANGLE, 6, 6)
    val arrows = generateSolvableArrows(
      cols = 6,
      rows = 6,
      activeMask = mask,
      minLen = 3,
      maxLen = 10,
      bendProbability = 0.82f,
      targetFill = 0.96f,
      dependencyWeight = 95,
      hardBias = 0.50f,
      seed = 2L * 2654435761L + 1013904223L,
    )
    return PuzzleLevel(
      levelNumber = 2,
      cols = 6,
      rows = 6,
      arrows = arrows,
      difficulty = Difficulty.NORMAL,
      displayTitle = "Level 2",
    )
  }

  data class PuzzleComplexityMetrics(
    val initialFreeCount: Int,
    val waveCount: Int,
    val totalBends: Int,
    val shortStubCount: Int,
    val maxDirShare: Float,
    val fullySolvable: Boolean,
    val maxWaveSize: Int = 0,
    val wavesAbove3: Int = 0,
    val wavesAbove4: Int = 0,
    val seqMaxFree: Int = 0,
    val seqStepsAbove3: Int = 0,
  )

  fun analyzeComplexity(arrows: List<Arrow>, cols: Int, rows: Int): PuzzleComplexityMetrics {
    if (arrows.isEmpty()) return PuzzleComplexityMetrics(0, 0, 0, 0, 1f, false)
    val n = arrows.size
    val ownerGrid = Array(cols) { IntArray(rows) { -1 } }
    for (i in 0 until n) {
      for (c in arrows[i].cells) {
        if (c.x in 0 until cols && c.y in 0 until rows) {
          ownerGrid[c.x][c.y] = i
        }
      }
    }

    val dependentsOf = Array(n) { ArrayList<Int>(4) }
    val remBlockers = IntArray(n)
    val seenStamp = IntArray(n) { -1 }

    for (i in 0 until n) {
      val arrow = arrows[i]
      var cur = arrow.head + arrow.direction
      var blockerCount = 0
      while (cur.x in 0 until cols && cur.y in 0 until rows) {
        val occ = ownerGrid[cur.x][cur.y]
        if (occ != -1 && seenStamp[occ] != i) {
          seenStamp[occ] = i
          if (occ == i) {
            blockerCount++
          } else {
            dependentsOf[occ].add(i)
            blockerCount++
          }
        }
        cur += arrow.direction
      }
      remBlockers[i] = blockerCount
    }

    // 1) Batched wave analysis
    val waveRem = remBlockers.copyOf()
    var currentWave = ArrayList<Int>(8)
    for (i in 0 until n) {
      if (waveRem[i] == 0) currentWave.add(i)
    }
    val initialFreeCount = currentWave.size
    var removedCount = 0
    var waveCount = 0
    var maxWaveSize = 0
    var wavesAbove3 = 0
    var wavesAbove4 = 0

    while (currentWave.isNotEmpty()) {
      if (currentWave.size > maxWaveSize) maxWaveSize = currentWave.size
      if (currentWave.size > 3) wavesAbove3++
      if (currentWave.size > 4) wavesAbove4++
      removedCount += currentWave.size
      waveCount++
      val nextWave = ArrayList<Int>(8)
      for (u in currentWave) {
        for (dep in dependentsOf[u]) {
          waveRem[dep]--
          if (waveRem[dep] == 0) nextWave.add(dep)
        }
      }
      currentWave = nextWave
    }

    // 2) Sequential 1-by-1 worst-case simulation: when user passes one free arrow, how many ways stay free?
    val freeSeq = ArrayList<Int>(16)
    for (i in 0 until n) {
      if (remBlockers[i] == 0) freeSeq.add(i)
    }
    var seqMaxFree = freeSeq.size
    var seqStepsAbove3 = if (freeSeq.size > 3) 1 else 0

    while (freeSeq.isNotEmpty()) {
      var pickPos = 0
      if (freeSeq.size > 1) {
        var bestUnlock = -1
        for (p in freeSeq.indices) {
          val candIdx = freeSeq[p]
          var unlocks = 0
          for (dep in dependentsOf[candIdx]) {
            if (remBlockers[dep] == 1) unlocks++
          }
          if (unlocks > bestUnlock) {
            bestUnlock = unlocks
            pickPos = p
          }
        }
      }
      val chosen = freeSeq[pickPos]
      freeSeq[pickPos] = freeSeq[freeSeq.lastIndex]
      freeSeq.removeAt(freeSeq.lastIndex)
      for (dep in dependentsOf[chosen]) {
        remBlockers[dep]--
        if (remBlockers[dep] == 0) {
          freeSeq.add(dep)
        }
      }
      if (freeSeq.size > seqMaxFree) seqMaxFree = freeSeq.size
      if (freeSeq.size > 3) seqStepsAbove3++
    }

    var totalBends = 0
    var shortStubCount = 0
    val dirCounts = IntArray(Direction.entries.size)
    for (arrow in arrows) {
      dirCounts[arrow.direction.ordinal]++
      if (arrow.cells.size <= 2) shortStubCount++
      if (arrow.cells.size >= 3) {
        var prevDx = arrow.cells[1].x - arrow.cells[0].x
        var prevDy = arrow.cells[1].y - arrow.cells[0].y
        for (j in 2 until arrow.cells.size) {
          val dx = arrow.cells[j].x - arrow.cells[j - 1].x
          val dy = arrow.cells[j].y - arrow.cells[j - 1].y
          if (dx != prevDx || dy != prevDy) totalBends++
          prevDx = dx
          prevDy = dy
        }
      }
    }
    val maxDirShare = (dirCounts.maxOrNull() ?: 0).toFloat() / n.toFloat()

    return PuzzleComplexityMetrics(
      initialFreeCount = initialFreeCount,
      waveCount = waveCount,
      totalBends = totalBends,
      shortStubCount = shortStubCount,
      maxDirShare = maxDirShare,
      fullySolvable = removedCount == n,
      maxWaveSize = maxWaveSize,
      wavesAbove3 = wavesAbove3,
      wavesAbove4 = wavesAbove4,
      seqMaxFree = seqMaxFree,
      seqStepsAbove3 = seqStepsAbove3,
    )
  }

  private fun directionBetween(from: GridPoint, to: GridPoint): Direction {
    val dx = to.x - from.x
    val dy = to.y - from.y
    return when {
      dx > 0 -> Direction.RIGHT
      dx < 0 -> Direction.LEFT
      dy > 0 -> Direction.DOWN
      else -> Direction.UP
    }
  }

  private fun bottleneckCost(m: PuzzleComplexityMetrics): Long {
    val initOver3 = (m.initialFreeCount - 3).coerceAtLeast(0).toLong()
    val seqOver3 = (m.seqMaxFree - 3).coerceAtLeast(0).toLong()
    val waveOver3 = (m.maxWaveSize - 3).coerceAtLeast(0).toLong()
    val initOver2 = (m.initialFreeCount - 2).coerceAtLeast(0).toLong()
    val initOver1 = (m.initialFreeCount - 1).coerceAtLeast(0).toLong()
    return initOver3 * 2_000_000L +
      seqOver3 * 1_500_000L +
      m.seqStepsAbove3 * 120_000L +
      m.wavesAbove4 * 150_000L +
      waveOver3 * 40_000L +
      m.wavesAbove3 * 8_000L +
      initOver2 * 8_000L +
      initOver1 * 1_500L -
      m.waveCount * 40L
  }

  private fun collectBottleneckCandidateIndices(arrows: List<Arrow>, cols: Int, rows: Int): List<Int> {
    val n = arrows.size
    val ownerGrid = Array(cols) { IntArray(rows) { -1 } }
    for (i in 0 until n) {
      for (c in arrows[i].cells) {
        if (c.x in 0 until cols && c.y in 0 until rows) {
          ownerGrid[c.x][c.y] = i
        }
      }
    }
    val dependentsOf = Array(n) { ArrayList<Int>(4) }
    val remBlockers = IntArray(n)
    val seenStamp = IntArray(n) { -1 }
    for (i in 0 until n) {
      val a = arrows[i]
      var cur = a.head + a.direction
      var blockerCount = 0
      while (cur.x in 0 until cols && cur.y in 0 until rows) {
        val occ = ownerGrid[cur.x][cur.y]
        if (occ != -1 && seenStamp[occ] != i) {
          seenStamp[occ] = i
          if (occ == i) {
            blockerCount++
          } else {
            dependentsOf[occ].add(i)
            blockerCount++
          }
        }
        cur += a.direction
      }
      remBlockers[i] = blockerCount
    }

    val targets = LinkedHashSet<Int>()
    val waveRem = remBlockers.copyOf()
    // 1) Sequential 1-by-1 simulation across ENTIRE board to catch both peak spikes and earliest >3 steps
    val freeSeq = ArrayList<Int>(16)
    for (i in 0 until n) if (remBlockers[i] == 0) freeSeq.add(i)
    val initialSeqTargets = if (freeSeq.size >= 3) freeSeq.toList() else emptyList()

    var maxSeenSeq = freeSeq.size
    val peakTargets = LinkedHashSet<Int>()
    val earlyTargets = LinkedHashSet<Int>()
    var earlySteps = 0

    while (freeSeq.isNotEmpty()) {
      var pickPos = 0
      if (freeSeq.size > 1) {
        var bestUnlock = -1
        for (p in freeSeq.indices) {
          var unlocks = 0
          for (dep in dependentsOf[freeSeq[p]]) {
            if (remBlockers[dep] == 1) unlocks++
          }
          if (unlocks > bestUnlock) {
            bestUnlock = unlocks
            pickPos = p
          }
        }
      }
      val chosen = freeSeq[pickPos]
      freeSeq[pickPos] = freeSeq[freeSeq.lastIndex]
      freeSeq.removeAt(freeSeq.lastIndex)
      val unlockedHere = ArrayList<Int>(4)
      for (dep in dependentsOf[chosen]) {
        remBlockers[dep]--
        if (remBlockers[dep] == 0) {
          freeSeq.add(dep)
          unlockedHere.add(dep)
        }
      }
      if (freeSeq.size > 3) {
        if (freeSeq.size > maxSeenSeq) {
          maxSeenSeq = freeSeq.size
          peakTargets.clear()
        }
        if (freeSeq.size >= (maxSeenSeq - 1).coerceAtLeast(4) && peakTargets.size < 18) {
          for (u in unlockedHere) peakTargets.add(u)
          for (f in freeSeq) peakTargets.add(f)
          peakTargets.add(chosen)
        }
        if (earlySteps < 3 && earlyTargets.size < 14) {
          earlySteps++
          for (u in unlockedHere) earlyTargets.add(u)
          for (f in freeSeq) earlyTargets.add(f)
          earlyTargets.add(chosen)
        }
      }
    }

    targets.addAll(initialSeqTargets)
    targets.addAll(peakTargets)
    targets.addAll(earlyTargets)

    // 2) Also include wave bottlenecks if room remains
    if (targets.size < 24) {
      var currentWave = ArrayList<Int>(8)
      for (i in 0 until n) if (waveRem[i] == 0) currentWave.add(i)
      var waveIdx = 0
      while (currentWave.isNotEmpty() && targets.size < 22) {
        if ((waveIdx == 0 && currentWave.size > 2) || currentWave.size > 3) {
          for (w in currentWave) {
            targets.add(w)
            if (targets.size >= 22) break
          }
        }
        val nextWave = ArrayList<Int>(8)
        for (u in currentWave) {
          for (dep in dependentsOf[u]) {
            waveRem[dep]--
            if (waveRem[dep] == 0) nextWave.add(dep)
          }
        }
        currentWave = nextWave
        waveIdx++
      }
    }
    return targets.toList()
  }

  private fun lockExcessFreeArrows(
    arrows: List<Arrow>,
    cols: Int,
    rows: Int,
    seed: Long,
  ): List<Arrow> {
    if (arrows.size <= 4) return arrows
    val current = arrows.toMutableList()
    var metrics = analyzeComplexity(current, cols, rows)
    if (!metrics.fullySolvable || (metrics.initialFreeCount <= 2 && metrics.seqMaxFree <= 3 && metrics.wavesAbove3 == 0)) {
      return current
    }
    var currentCost = bottleneckCost(metrics)

    val rng = Random(seed xor 0x5A5A5A5AL)
    for (pass in 0 until 40) {
      if (metrics.initialFreeCount <= 2 && metrics.seqMaxFree <= 3) break
      val ownerGrid = Array(cols) { IntArray(rows) { -1 } }
      for (i in current.indices) {
        for (c in current[i].cells) ownerGrid[c.x][c.y] = i
      }
      val candidates = collectBottleneckCandidateIndices(current, cols, rows)
        .take(24)
        .toMutableList()
      if (candidates.isEmpty()) break

      var improvedPass = false
      for (idx in candidates) {
        if (metrics.initialFreeCount <= 2 && metrics.seqMaxFree <= 3) break
        val orig = current[idx]
        if (orig.cells.size < 2) continue
        val reversedCells = orig.cells.reversed()
        val newDir = directionBetween(reversedCells[reversedCells.size - 2], reversedCells.last())
        val flipped = orig.copy(cells = reversedCells, direction = newDir)

        var cur = flipped.head + flipped.direction
        val hitIndices = ArrayList<Int>(4)
        while (cur.x in 0 until cols && cur.y in 0 until rows) {
          val occ = ownerGrid[cur.x][cur.y]
          if (occ != -1 && occ != idx && occ !in hitIndices) {
            hitIndices.add(occ)
            if (hitIndices.size >= 4) break
          }
          cur += flipped.direction
        }

        var flipOrPairAccepted = false
        if (hitIndices.isNotEmpty()) {
          current[idx] = flipped
          val nextMetrics = analyzeComplexity(current, cols, rows)
          val nextCost = bottleneckCost(nextMetrics)
          if (nextMetrics.fullySolvable &&
            (nextMetrics.maxDirShare <= 0.41f || nextMetrics.maxDirShare <= metrics.maxDirShare) &&
            nextCost < currentCost
          ) {
            metrics = nextMetrics
            currentCost = nextCost
            improvedPass = true
            flipOrPairAccepted = true
          } else {
            for (bIdx in hitIndices.take(3)) {
              val origB = current[bIdx]
              if (origB.cells.size < 2) continue
              val revB = origB.cells.reversed()
              val dirB = directionBetween(revB[revB.size - 2], revB.last())
              current[bIdx] = origB.copy(cells = revB, direction = dirB)
              val pairMetrics = analyzeComplexity(current, cols, rows)
              val pairCost = bottleneckCost(pairMetrics)
              if (pairMetrics.fullySolvable &&
                (pairMetrics.maxDirShare <= 0.41f || pairMetrics.maxDirShare <= metrics.maxDirShare) &&
                pairCost < currentCost
              ) {
                metrics = pairMetrics
                currentCost = pairCost
                improvedPass = true
                flipOrPairAccepted = true
                break
              } else {
                current[bIdx] = origB
              }
            }
            if (!flipOrPairAccepted) {
              current[idx] = orig
            }
          }
        }

        if (!flipOrPairAccepted && (metrics.initialFreeCount > 3 || metrics.seqMaxFree > 3) && orig.cells.size in 3..10) {
          var repathAccepted = false
          val repaths = findLockingFootprintPaths(orig.cells, ownerGrid, idx, cols, rows, maxPaths = 8)
          for (rpCells in repaths) {
            if (rpCells == orig.cells || rpCells == reversedCells) continue
            val rpDir = directionBetween(rpCells[rpCells.size - 2], rpCells.last())
            current[idx] = orig.copy(cells = rpCells, direction = rpDir)
            val rpMetrics = analyzeComplexity(current, cols, rows)
            val rpCost = bottleneckCost(rpMetrics)
            if (rpMetrics.fullySolvable &&
              (rpMetrics.maxDirShare <= 0.41f || rpMetrics.maxDirShare <= metrics.maxDirShare) &&
              rpCost < currentCost
            ) {
              metrics = rpMetrics
              currentCost = rpCost
              improvedPass = true
              repathAccepted = true
              break
            }
          }
          if (!repathAccepted) {
            current[idx] = orig
          }
        }
        if (improvedPass) break
      }
      if (!improvedPass) break
    }

    // If initial > 3 or sequential > 3 remains, fold offending arrows into adjacent arrows
    var mergePass = 0
    while ((metrics.initialFreeCount > 3 || metrics.seqMaxFree > 3) && mergePass < 14) {
      mergePass++
      val ownerGrid = Array(cols) { IntArray(rows) { -1 } }
      for (i in current.indices) {
        for (c in current[i].cells) ownerGrid[c.x][c.y] = i
      }
      val candidates = collectBottleneckCandidateIndices(current, cols, rows)
        .sortedBy { current[it].cells.size }
        .take(16)
      var mergedAny = false
      for (idx in candidates) {
        if (metrics.initialFreeCount <= 3 && metrics.seqMaxFree <= 3) break
        val orig = current[idx]
        if (orig.cells.size > 14) continue

        val neighborIndices = LinkedHashSet<Int>()
        for (c in orig.cells) {
          for (d in Direction.entries) {
            val n = c + d
            if (n.x in 0 until cols && n.y in 0 until rows) {
              val occ = ownerGrid[n.x][n.y]
              if (occ != -1 && occ != idx) neighborIndices.add(occ)
            }
          }
        }

        for (nIdx in neighborIndices) {
          val nbr = current[nIdx]
          val mergeOptions = buildMergeOptions(orig, nbr)
          var acceptedMerge = false
          for (mergedCells in mergeOptions) {
            val mergedDir = directionBetween(mergedCells[mergedCells.size - 2], mergedCells.last())
            val mergedArrow = nbr.copy(cells = mergedCells, direction = mergedDir)
            val trial = ArrayList<Arrow>(current.size - 1)
            for (k in current.indices) {
              when (k) {
                idx -> Unit
                nIdx -> trial.add(mergedArrow)
                else -> trial.add(current[k])
              }
            }
            val trialMetrics = analyzeComplexity(trial, cols, rows)
            val trialCost = bottleneckCost(trialMetrics)
            if (trialMetrics.fullySolvable &&
              (trialMetrics.maxDirShare <= 0.41f || trialMetrics.maxDirShare <= metrics.maxDirShare) &&
              trialCost < currentCost
            ) {
              current.clear()
              current.addAll(trial)
              metrics = trialMetrics
              currentCost = trialCost
              mergedAny = true
              acceptedMerge = true
              break
            }
          }
          if (acceptedMerge) break
        }
        if (mergedAny) break
      }
      if (!mergedAny) break
    }

    return current.mapIndexed { index, arrow -> arrow.copy(id = index + 1) }
  }

  private fun findLockingFootprintPaths(
    cells: List<GridPoint>,
    ownerGrid: Array<IntArray>,
    selfIdx: Int,
    cols: Int,
    rows: Int,
    maxPaths: Int,
  ): List<List<GridPoint>> {
    val n = cells.size
    if (n < 2) return emptyList()
    val pointSet = cells.toHashSet()
    val results = ArrayList<List<GridPoint>>(maxPaths)
    val used = HashSet<GridPoint>(n * 2)
    val revPath = ArrayList<GridPoint>(n)
    var steps = 0

    fun dfsBack(cur: GridPoint) {
      if (results.size >= maxPaths || steps >= 240) return
      steps++
      if (revPath.size == n) {
        results.add(revPath.reversed())
        return
      }
      for (d in Direction.entries) {
        val nxt = cur + d
        if (nxt in pointSet && nxt !in used) {
          used.add(nxt)
          revPath.add(nxt)
          dfsBack(nxt)
          revPath.removeAt(revPath.lastIndex)
          used.remove(nxt)
          if (results.size >= maxPaths || steps >= 240) return
        }
      }
    }

    for (endCell in cells) {
      for (d in Direction.entries) {
        val neck = endCell + d.opposite()
        if (neck !in pointSet) continue
        // Only explore (endCell, d) whose forward ray actually hits another arrow on the board
        var rayCur = endCell + d
        var hitsOther = false
        while (rayCur.x in 0 until cols && rayCur.y in 0 until rows) {
          val occ = ownerGrid[rayCur.x][rayCur.y]
          if (occ != -1 && occ != selfIdx) {
            hitsOther = true
            break
          }
          rayCur += d
        }
        if (!hitsOther) continue

        used.clear()
        revPath.clear()
        used.add(endCell)
        used.add(neck)
        revPath.add(endCell)
        revPath.add(neck)
        dfsBack(neck)
        if (results.size >= maxPaths) break
      }
      if (results.size >= maxPaths) break
    }
    return results
  }

  private fun buildMergeOptions(orig: Arrow, nbr: Arrow): List<List<GridPoint>> {
    val options = ArrayList<List<GridPoint>>(8)
    // Option 1: Attach orig onto nbr.tail or nbr.head
    if (gridDistance(orig.head, nbr.tail) == 1) {
      options.add(orig.cells + nbr.cells)
    }
    if (gridDistance(orig.tail, nbr.tail) == 1) {
      options.add(orig.cells.reversed() + nbr.cells)
    }
    if (gridDistance(orig.tail, nbr.head) == 1) {
      options.add(nbr.cells + orig.cells)
    }
    if (gridDistance(orig.head, nbr.head) == 1) {
      options.add(nbr.cells + orig.cells.reversed())
    }
    // Option 2: Splice ANY-length orig into a consecutive segment (c1, c2) of nbr (preserving nbr.head & direction)
    if (nbr.cells.size >= 2 && orig.cells.size >= 2) {
      val first = orig.cells.first()
      val last = orig.cells.last()
      for (i in 0 until (nbr.cells.size - 2).coerceAtLeast(0)) {
        val c1 = nbr.cells[i]
        val c2 = nbr.cells[i + 1]
        if (gridDistance(c1, first) == 1 && gridDistance(last, c2) == 1) {
          options.add(nbr.cells.subList(0, i + 1) + orig.cells + nbr.cells.subList(i + 1, nbr.cells.size))
          break
        }
        if (gridDistance(c1, last) == 1 && gridDistance(first, c2) == 1) {
          options.add(nbr.cells.subList(0, i + 1) + orig.cells.reversed() + nbr.cells.subList(i + 1, nbr.cells.size))
          break
        }
      }
    }
    // Option 3: Small footprint Hamiltonian merge preserving nbr.head
    val combined = orig.cells + nbr.cells
    if (options.isEmpty() && combined.size <= 14) {
      val pointSet = combined.toHashSet()
      val used = HashSet<GridPoint>(combined.size * 2)
      val path = ArrayList<GridPoint>(combined.size)
      var steps = 0
      fun dfsFromHead(cur: GridPoint) {
        if (options.size >= 4 || steps >= 300) return
        steps++
        if (path.size == combined.size) {
          options.add(path.reversed())
          return
        }
        for (d in Direction.entries) {
          val nxt = cur + d
          if (nxt in pointSet && nxt !in used) {
            used.add(nxt)
            path.add(nxt)
            dfsFromHead(nxt)
            path.removeAt(path.lastIndex)
            used.remove(nxt)
            if (options.size >= 4 || steps >= 300) return
          }
        }
      }
      // Walk backward from nbr.head -> nbr.neck -> rest of cells so head & direction stay unchanged
      val neck = nbr.cells[nbr.cells.size - 2]
      used.add(nbr.head)
      used.add(neck)
      path.add(nbr.head)
      path.add(neck)
      dfsFromHead(neck)
    }
    return options
  }

  private fun generateSolvableArrows(
    cols: Int,
    rows: Int,
    activeMask: Set<GridPoint>,
    minLen: Int,
    maxLen: Int,
    bendProbability: Float,
    targetFill: Float,
    dependencyWeight: Int,
    hardBias: Float,
    seed: Long,
  ): List<Arrow> {
    val totalActive = activeMask.size.coerceAtLeast(1)
    val isIrregularShape = totalActive < cols * rows
    val minRequiredFill = if (isIrregularShape) (totalActive * 0.855f).toInt() else (totalActive * 0.895f).toInt()
    val tournamentSize = when {
      totalActive <= 450 -> 5
      else -> 4
    }

    var bestValidArrows: List<Arrow>? = null
    var bestComplexityScore = Long.MIN_VALUE
    var bestValidIsIdeal = false
    var bestMeetsStrictBottleneck = false
    var bestFallbackArrows: List<Arrow>? = null
    var bestFallbackFill = -1

    val maxAttemptsWithSafety = tournamentSize + 2
    for (attempt in 0 until maxAttemptsWithSafety) {
      if ((attempt >= 1 || totalActive >= 400) && bestValidIsIdeal) break
      if (attempt >= 3 && bestMeetsStrictBottleneck) break
      val inExtraSafety = attempt >= tournamentSize
      val fallbackStage = !inExtraSafety && attempt == tournamentSize - 2
      val isFinalFallback = !inExtraSafety && attempt == tournamentSize - 1
      val attemptMinLen = when {
        isFinalFallback -> 2
        fallbackStage -> minOf(minLen, 3)
        else -> minLen
      }
      val attemptMaxLen = when {
        isFinalFallback -> minOf(maxLen, 14)
        fallbackStage -> minOf(maxLen, 24)
        else -> maxLen
      }
      val attemptDepWeight = when {
        isFinalFallback -> minOf(dependencyWeight, 95)
        fallbackStage -> minOf(dependencyWeight, 180)
        else -> dependencyWeight
      }
      val attemptHardBias = when {
        isFinalFallback -> 0.25f
        fallbackStage -> (hardBias * 0.80f).coerceAtLeast(0.45f)
        else -> hardBias
      }
      val rawCandidate = generateSolvableArrowsOnce(
        cols = cols,
        rows = rows,
        activeMask = activeMask,
        minLen = attemptMinLen,
        maxLen = attemptMaxLen,
        bendProbability = bendProbability,
        targetFill = targetFill,
        dependencyWeight = attemptDepWeight,
        hardBias = attemptHardBias,
        useLocalDiversity = !isFinalFallback,
        seed = seed + attempt * 13397L,
      )
      val candidate = lockExcessFreeArrows(rawCandidate, cols, rows, seed + attempt * 13397L)
      val fillCount = candidate.sumOf { it.cells.size }
      if (fillCount > bestFallbackFill) {
        bestFallbackFill = fillCount
        bestFallbackArrows = candidate
      }
      if (fillCount >= minRequiredFill) {
        val metrics = analyzeComplexity(candidate, cols, rows)
        val initPenalty = when {
          metrics.initialFreeCount <= 2 -> 0L
          metrics.initialFreeCount == 3 -> 4_000L
          metrics.initialFreeCount == 4 -> 180_000L
          else -> 400_000L + (metrics.initialFreeCount - 4).toLong() * 60_000L
        }
        val seqPenalty = when {
          metrics.seqMaxFree <= 2 -> 0L
          metrics.seqMaxFree == 3 -> 1_000L
          else -> 220_000L + metrics.seqStepsAbove3.toLong() * 35_000L +
            (metrics.seqMaxFree - 3).toLong() * 45_000L
        }
        val wavePenalty = when {
          metrics.maxWaveSize <= 3 -> 0L
          metrics.maxWaveSize == 4 -> 4_000L + metrics.wavesAbove3.toLong() * 1_500L
          else -> 90_000L + metrics.wavesAbove4.toLong() * 22_000L +
            (metrics.maxWaveSize - 4).toLong() * 20_000L + metrics.wavesAbove3.toLong() * 1_500L
        }
        val balancePenalty = when {
          metrics.maxDirShare > 0.41f -> 800_000L + ((metrics.maxDirShare - 0.41f) * 500_000f).toLong()
          metrics.maxDirShare > 0.36f -> ((metrics.maxDirShare - 0.36f) * 20_000f).toLong()
          else -> 0L
        }
        val complexityScore =
          metrics.waveCount.toLong() * 240L +
            candidate.size.toLong() * 35L +
            metrics.totalBends.toLong() * 6L -
            metrics.shortStubCount.toLong() * 30L -
            initPenalty -
            seqPenalty -
            wavePenalty -
            balancePenalty

        if (complexityScore > bestComplexityScore) {
          bestComplexityScore = complexityScore
          bestValidArrows = candidate
          bestValidIsIdeal =
            metrics.initialFreeCount <= 3 &&
              metrics.seqMaxFree <= 3 &&
              metrics.maxWaveSize <= 4 &&
              metrics.maxDirShare <= 0.415f
          bestMeetsStrictBottleneck =
            metrics.initialFreeCount <= 3 &&
              metrics.seqMaxFree <= 3 &&
              metrics.maxDirShare <= 0.415f
        }
      }
    }
    return bestValidArrows ?: bestFallbackArrows ?: createLevel2().arrows
  }

  private fun generateSolvableArrowsOnce(
    cols: Int,
    rows: Int,
    activeMask: Set<GridPoint>,
    minLen: Int,
    maxLen: Int,
    bendProbability: Float,
    targetFill: Float,
    dependencyWeight: Int,
    hardBias: Float,
    useLocalDiversity: Boolean,
    seed: Long,
  ): List<Arrow> {
    val rng = Random(seed)
    val isActive = Array(cols) { x -> BooleanArray(rows) { y -> GridPoint(x, y) in activeMask } }
    val occupiedByOrder = Array(cols) { IntArray(rows) { -1 } }
    val headDirAt = Array(cols) { IntArray(rows) { -1 } }
    val rayInfluence = Array(cols) { IntArray(rows) }
    val unblockedRayInfluence = Array(cols) { IntArray(rows) }
    val rayWaiters = Array(cols) { Array(rows) { ArrayList<Int>(4) } }
    val isBlockedByLater = ArrayList<Boolean>(128)
    val dirCounts = IntArray(Direction.entries.size)
    val reverseOrderArrows = mutableListOf<Arrow>()
    val reverseRays = mutableListOf<MutableSet<GridPoint>>()

    val totalActive = activeMask.size.coerceAtLeast(1)
    val isIrregularShape = totalActive < cols * rows
    val centerX = (cols - 1) / 2f
    val centerY = (rows - 1) / 2f
    val maxCenterDist = centerX + centerY
    val longSnakeChance = if (totalActive <= 260) {
      0.38f
    } else {
      (0.45f + hardBias * 0.37f).coerceIn(0.42f, 0.82f)
    }
    var filledCells = 0
    var unblockedCount = 0
    var currentSeqMax = 0
    val seqOwner = Array(cols) { IntArray(rows) { -1 } }
    var seqCap = 128
    var seqDeps = Array(seqCap) { ArrayList<Int>(4) }
    var seqRem = IntArray(seqCap)
    var seqStamp = IntArray(seqCap) { -1 }
    val seqFree = ArrayList<Int>(16)

    fun computeCurrentSeqMax(extraTailArrow: Arrow? = null, insertPos: Int = -1, insertArrow: Arrow? = null): Int {
      val baseN = reverseOrderArrows.size
      val n = baseN + (if (extraTailArrow != null) 1 else 0) + (if (insertArrow != null) 1 else 0)
      if (n == 0) return 0
      if (n > seqCap) {
        seqCap = maxOf(seqCap * 2, n)
        seqDeps = Array(seqCap) { ArrayList(4) }
        seqRem = IntArray(seqCap)
        seqStamp = IntArray(seqCap) { -1 }
      }
      // Forward order is reverse of reverseOrderArrows
      fun arrowAtForward(fIdx: Int): Arrow {
        if (extraTailArrow != null) {
          return if (fIdx == 0) extraTailArrow else reverseOrderArrows[baseN - fIdx]
        }
        if (insertArrow != null) {
          val revIdx = n - 1 - fIdx
          return when {
            revIdx < insertPos -> reverseOrderArrows[revIdx]
            revIdx == insertPos -> insertArrow
            else -> reverseOrderArrows[revIdx - 1]
          }
        }
        return reverseOrderArrows[baseN - 1 - fIdx]
      }

      for (i in 0 until n) {
        seqDeps[i].clear()
        seqStamp[i] = -1
        for (c in arrowAtForward(i).cells) {
          seqOwner[c.x][c.y] = i
        }
      }
      seqFree.clear()
      for (i in 0 until n) {
        val a = arrowAtForward(i)
        var cur = a.head + a.direction
        var blockerCount = 0
        while (cur.x in 0 until cols && cur.y in 0 until rows) {
          val occ = seqOwner[cur.x][cur.y]
          if (occ != -1 && seqStamp[occ] != i) {
            seqStamp[occ] = i
            if (occ != i) seqDeps[occ].add(i)
            blockerCount++
          }
          cur += a.direction
        }
        seqRem[i] = blockerCount
        if (blockerCount == 0) seqFree.add(i)
      }
      for (i in 0 until n) {
        for (c in arrowAtForward(i).cells) {
          seqOwner[c.x][c.y] = -1
        }
      }

      var maxFree = seqFree.size
      var removed = 0
      while (seqFree.isNotEmpty()) {
        var pickPos = 0
        if (seqFree.size > 1) {
          var bestUnlock = -1
          for (p in seqFree.indices) {
            var unlocks = 0
            for (dep in seqDeps[seqFree[p]]) {
              if (seqRem[dep] == 1) unlocks++
            }
            if (unlocks > bestUnlock) {
              bestUnlock = unlocks
              pickPos = p
            }
          }
        }
        val chosen = seqFree[pickPos]
        seqFree[pickPos] = seqFree[seqFree.lastIndex]
        seqFree.removeAt(seqFree.lastIndex)
        removed++
        for (dep in seqDeps[chosen]) {
          seqRem[dep]--
          if (seqRem[dep] == 0) seqFree.add(dep)
        }
        if (seqFree.size > maxFree) maxFree = seqFree.size
      }
      return if (removed == n) maxFree else 999
    }

    fun markWaitersBlockedAt(cell: GridPoint) {
      for (waiterIdx in rayWaiters[cell.x][cell.y]) {
        if (!isBlockedByLater[waiterIdx]) {
          isBlockedByLater[waiterIdx] = true
          unblockedCount--
          for (rc in reverseRays[waiterIdx]) {
            unblockedRayInfluence[rc.x][rc.y] = (unblockedRayInfluence[rc.x][rc.y] - 1).coerceAtLeast(0)
          }
        }
      }
    }

    fun rebuildOrderTracking() {
      for (x in 0 until cols) {
        occupiedByOrder[x].fill(-1)
        rayInfluence[x].fill(0)
        unblockedRayInfluence[x].fill(0)
        headDirAt[x].fill(-1)
        for (y in 0 until rows) {
          rayWaiters[x][y].clear()
        }
      }
      isBlockedByLater.clear()
      dirCounts.fill(0)
      filledCells = 0
      unblockedCount = 0

      for (idx in reverseOrderArrows.indices) {
        val arrow = reverseOrderArrows[idx]
        for (c in arrow.cells) {
          occupiedByOrder[c.x][c.y] = idx
          markWaitersBlockedAt(c)
        }
        isBlockedByLater.add(false)
        unblockedCount++
        for (rc in reverseRays[idx]) {
          rayInfluence[rc.x][rc.y]++
          unblockedRayInfluence[rc.x][rc.y]++
          rayWaiters[rc.x][rc.y].add(idx)
        }
        dirCounts[arrow.direction.ordinal]++
        headDirAt[arrow.head.x][arrow.head.y] = arrow.direction.ordinal
        filledCells += arrow.cells.size
      }
    }

    fun isRayClear(head: GridPoint, dir: Direction): Boolean {
      var cur = head + dir
      while (cur.x in 0 until cols && cur.y in 0 until rows) {
        if (occupiedByOrder[cur.x][cur.y] != -1) return false
        cur += dir
      }
      return true
    }

    fun rayCells(head: GridPoint, dir: Direction): MutableSet<GridPoint> {
      val set = HashSet<GridPoint>()
      var cur = head + dir
      while (cur.x in 0 until cols && cur.y in 0 until rows) {
        set.add(cur)
        cur += dir
      }
      return set
    }

    fun countEmptyActiveOnRay(head: GridPoint, dir: Direction): Int {
      var emptyActive = 0
      var cur = head + dir
      while (cur.x in 0 until cols && cur.y in 0 until rows) {
        if (isActive[cur.x][cur.y] && occupiedByOrder[cur.x][cur.y] == -1) {
          emptyActive++
        }
        cur += dir
      }
      return emptyActive
    }

    fun canCellSafelyBelongToArrow(cell: GridPoint, ownerIdx: Int): Boolean {
      for (w in rayWaiters[cell.x][cell.y]) {
        if (w > ownerIdx) return false
      }
      return true
    }

    fun runGapAbsorptionSweep() {
      var absorbedAny = true
      var passes = 0
      while (absorbedAny && passes < 14) {
        absorbedAny = false
        passes++

        // 1) Tail & Head extension into adjacent pockets
        for (x in 0 until cols) {
          for (y in 0 until rows) {
            if (!isActive[x][y] || occupiedByOrder[x][y] != -1) continue
            val gap = GridPoint(x, y)

            var bestIdx = -1
            var bestIsHeadExt = false
            var bestScore = Int.MIN_VALUE
            for (dir in Direction.entries) {
              val neighbor = gap + dir
              if (neighbor.x !in 0 until cols || neighbor.y !in 0 until rows) continue
              val ownerIdx = occupiedByOrder[neighbor.x][neighbor.y]
              if (ownerIdx == -1) continue
              val arrow = reverseOrderArrows[ownerIdx]
              val isTailExt = arrow.tail == neighbor && gap !in reverseRays[ownerIdx]
              val isHeadExt = arrow.head == neighbor && (arrow.head + arrow.direction) == gap
              if (!isTailExt && !isHeadExt) continue
              if (!canCellSafelyBelongToArrow(gap, ownerIdx)) continue

              val lockGain = unblockedRayInfluence[x][y] * 2500 + rayInfluence[x][y] * 30 +
                if (isTailExt) 10 else 0
              if (lockGain > bestScore) {
                bestScore = lockGain
                bestIdx = ownerIdx
                bestIsHeadExt = isHeadExt
              }
            }

            if (bestIdx != -1) {
              val oldArrow = reverseOrderArrows[bestIdx]
              val newArrow = if (bestIsHeadExt) {
                oldArrow.copy(cells = oldArrow.cells + gap)
              } else {
                oldArrow.copy(cells = listOf(gap) + oldArrow.cells)
              }
              reverseOrderArrows[bestIdx] = newArrow
              val nextSeq = if (hardBias >= 0.20f) computeCurrentSeqMax() else 0
              if (hardBias >= 0.20f && nextSeq > maxOf(3, currentSeqMax)) {
                reverseOrderArrows[bestIdx] = oldArrow
              } else {
                if (hardBias >= 0.20f) currentSeqMax = nextSeq
                if (bestIsHeadExt) {
                  reverseRays[bestIdx].remove(gap)
                  rayInfluence[gap.x][gap.y] = (rayInfluence[gap.x][gap.y] - 1).coerceAtLeast(0)
                  if (!isBlockedByLater[bestIdx]) {
                    unblockedRayInfluence[gap.x][gap.y] = (unblockedRayInfluence[gap.x][gap.y] - 1).coerceAtLeast(0)
                  }
                  rayWaiters[gap.x][gap.y].remove(bestIdx)
                  headDirAt[oldArrow.head.x][oldArrow.head.y] = -1
                  headDirAt[gap.x][gap.y] = oldArrow.direction.ordinal
                }
                occupiedByOrder[x][y] = bestIdx
                markWaitersBlockedAt(gap)
                filledCells++
                absorbedAny = true
              }
            }
          }
        }

        // 2) 2-cell belly detour: splice adjacent empty pair (g1, g2) into consecutive cells (c_i, c_{i+1})
        for (i in reverseOrderArrows.indices) {
          val arrow = reverseOrderArrows[i]
          val cells = arrow.cells
          if (cells.size < 2) continue
          val ray = reverseRays[i]
          var spliced = false
          var segIdx = 0
          while (segIdx < cells.size - 2 && !spliced) {
            val a = cells[segIdx]
            val b = cells[segIdx + 1]
            for (d in Direction.entries) {
              val g1 = a + d
              val g2 = b + d
              if (g1.x !in 0 until cols || g1.y !in 0 until rows) continue
              if (g2.x !in 0 until cols || g2.y !in 0 until rows) continue
              if (!isActive[g1.x][g1.y] || !isActive[g2.x][g2.y]) continue
              if (occupiedByOrder[g1.x][g1.y] != -1 || occupiedByOrder[g2.x][g2.y] != -1) continue
              if (g1 in ray || g2 in ray) continue
              if (!canCellSafelyBelongToArrow(g1, i) || !canCellSafelyBelongToArrow(g2, i)) continue

              val newCells = ArrayList<GridPoint>(cells.size + 2)
              for (k in 0..segIdx) newCells.add(cells[k])
              newCells.add(g1)
              newCells.add(g2)
              for (k in (segIdx + 1) until cells.size) newCells.add(cells[k])
              reverseOrderArrows[i] = arrow.copy(cells = newCells)
              val nextSeq = if (hardBias >= 0.20f) computeCurrentSeqMax() else 0
              if (hardBias >= 0.20f && nextSeq > maxOf(3, currentSeqMax)) {
                reverseOrderArrows[i] = arrow
                continue
              }
              if (hardBias >= 0.20f) currentSeqMax = nextSeq
              occupiedByOrder[g1.x][g1.y] = i
              occupiedByOrder[g2.x][g2.y] = i
              markWaitersBlockedAt(g1)
              markWaitersBlockedAt(g2)
              filledCells += 2
              absorbedAny = true
              spliced = true
              break
            }
            segIdx++
          }
        }
      }
    }

    fun tryPlaceOne(
      targetMinLen: Int,
      targetMaxLen: Int,
      allowBoundaryExits: Boolean = false,
      requireLock: Boolean = false,
      allowSeqBump: Boolean = false,
    ): Boolean {
      data class HeadCandidate(val head: GridPoint, val dir: Direction, val emptyOnRay: Int, val score: Int)
      val candidates = ArrayList<HeadCandidate>(256)
      val orderIdx = reverseOrderArrows.size
      val maxDirCount = dirCounts.maxOrNull() ?: 0
      val shuffledDirs = Direction.entries.shuffled(rng)
      val earlyPhase = filledCells < (totalActive * 0.88f).toInt()
      val excessUnblocked = (unblockedCount - 1).coerceAtLeast(0)

      for (x in 0 until cols) {
        for (y in 0 until rows) {
          if (!isActive[x][y] || occupiedByOrder[x][y] != -1) continue
          val head = GridPoint(x, y)
          val distToCenter = abs(x - centerX) + abs(y - centerY)
          val centerBonus = ((maxCenterDist - distToCenter) * (2.4f + hardBias * 1.4f)).toInt()

          for (dir in shuffledDirs) {
            val neck = head + dir.opposite()
            if (neck.x !in 0 until cols || neck.y !in 0 until rows) continue
            if (!isActive[neck.x][neck.y] || occupiedByOrder[neck.x][neck.y] != -1) continue
            if (!isRayClear(head, dir)) continue

            // Count distinct unblocked arrows hit by head + neck
            var distinctUnblockedHits = 0
            var firstHit = -1
            for (w in rayWaiters[head.x][head.y]) {
              if (!isBlockedByLater[w] && w != firstHit) {
                distinctUnblockedHits++
                if (firstHit == -1) firstHit = w else if (distinctUnblockedHits >= 3) break
              }
            }
            if (distinctUnblockedHits < 3) {
              var secondHit = -1
              for (w in rayWaiters[neck.x][neck.y]) {
                if (!isBlockedByLater[w] && w != firstHit && w != secondHit) {
                  distinctUnblockedHits++
                  if (firstHit == -1) firstHit = w else secondHit = w
                  if (distinctUnblockedHits >= 3) break
                }
              }
            }

            val emptyOnRay = countEmptyActiveOnRay(head, dir)
            val emptyRayScore = when {
              allowBoundaryExits || targetMinLen <= 2 || hardBias < 0.30f ->
                when {
                  emptyOnRay > 0 -> minOf(emptyOnRay, 6) * 100
                  unblockedCount >= 2 -> -3500
                  hardBias >= 0.60f -> -1500
                  else -> 0
                }
              emptyOnRay == 0 -> if (earlyPhase || unblockedCount >= 2) -6500 else -2500
              emptyOnRay == 1 -> if (unblockedCount >= 3) -400 else if (earlyPhase) 80 else 180
              else -> minOf(emptyOnRay, 10) * (60 + (hardBias * 60).toInt())
            }

            val toCenterDot = (centerX - x) * dir.dx + (centerY - y) * dir.dy
            val inwardDotScore = if (toCenterDot > 0f) {
              (56 * hardBias).toInt()
            } else {
              -(38 * hardBias).toInt()
            }

            val lockMult = 2200f + excessUnblocked * 1200f
            val unblockedLockScore = if (distinctUnblockedHits > 0) {
              (distinctUnblockedHits.coerceAtMost(2) * lockMult * hardBias).toInt()
            } else if (unblockedCount >= 2 && hardBias >= 0.45f) {
              -(3500 + excessUnblocked * 2400)
            } else if (unblockedCount >= 1 && hardBias >= 0.65f) {
              -1600
            } else {
              0
            }

            val headInfluence = rayInfluence[head.x][head.y].coerceAtMost(5)
            val neckInfluence = rayInfluence[neck.x][neck.y].coerceAtMost(5)
            val blockBonus = headInfluence * (24 + (hardBias * 24).toInt()) +
              neckInfluence * (18 + (hardBias * 20).toInt())

            val totalPlaced = reverseOrderArrows.size.coerceAtLeast(1)
            val dirRatio = dirCounts[dir.ordinal].toFloat() / totalPlaced.toFloat()
            val dirOverusePenalty = if (totalPlaced >= 8 && dirRatio > 0.34f) {
              ((dirRatio - 0.34f) * 6500f).toInt()
            } else {
              0
            }
            val dirBalanceBonus = (if (targetMinLen <= 2) 40 else 140) * (maxDirCount - dirCounts[dir.ordinal]) -
              dirOverusePenalty

            var localDiversity = 0
            if (useLocalDiversity && targetMinLen > 2) {
              val minNx = (x - 1).coerceAtLeast(0)
              val maxNx = (x + 1).coerceAtMost(cols - 1)
              val minNy = (y - 1).coerceAtLeast(0)
              val maxNy = (y + 1).coerceAtMost(rows - 1)
              for (nx in minNx..maxNx) {
                for (ny in minNy..maxNy) {
                  val nDir = headDirAt[nx][ny]
                  if (nDir != -1) {
                    localDiversity += when {
                      nDir == dir.ordinal -> -20
                      nDir == dir.opposite().ordinal -> 18
                      else -> 10
                    }
                  }
                }
              }
            }

            val score = centerBonus + emptyRayScore + inwardDotScore + unblockedLockScore +
              blockBonus + dirBalanceBonus + localDiversity + rng.nextInt(22)
            candidates.add(HeadCandidate(head, dir, emptyOnRay, score))
          }
        }
      }
      if (candidates.isEmpty()) return false
      candidates.sortByDescending { it.score }

      var bestFallbackSeq = Int.MAX_VALUE
      var bestFallbackCells: List<GridPoint>? = null
      var bestFallbackDir: Direction = Direction.RIGHT
      var bestFallbackHead = GridPoint(0, 0)
      var bestFallbackForbidden: MutableSet<GridPoint>? = null
      var validSnakesTested = 0

      val topPool = minOf(candidates.size, if (targetMinLen <= 2) 5 else 4)
      val maxScan = minOf(candidates.size, if (requireLock) 34 else 44)
      val attemptOrder = (0 until topPool).shuffled(rng) +
        (topPool until maxScan)
      for (idx in attemptOrder) {
        val cand = candidates[idx]
        val forbidden = rayCells(cand.head, cand.dir)
        val neck = cand.head + cand.dir.opposite()
        if (neck in forbidden) continue

        val effectiveMin = minOf(targetMinLen, targetMaxLen)
        val shortCap = minOf(targetMaxLen, effectiveMin + 4)
        val targetLen = if (rng.nextFloat() < longSnakeChance) {
          rng.nextInt(effectiveMin + (targetMaxLen - effectiveMin) / 2, targetMaxLen + 1)
        } else {
          rng.nextInt(effectiveMin, shortCap + 1)
        }

        val body = ArrayList<GridPoint>(targetLen)
        body.add(cand.head)
        body.add(neck)

        val localVisited = HashSet<GridPoint>(targetLen * 2)
        localVisited.add(cand.head)
        localVisited.add(neck)

        val blockedByBody = HashSet<Int>(8)
        for (w in rayWaiters[cand.head.x][cand.head.y]) {
          if (!isBlockedByLater[w]) blockedByBody.add(w)
        }
        for (w in rayWaiters[neck.x][neck.y]) {
          if (!isBlockedByLater[w]) blockedByBody.add(w)
        }

        var prevStepDir = cand.dir.opposite()
        while (body.size < targetLen) {
          val tip = body.last()
          var bestNext: GridPoint? = null
          var bestDir = prevStepDir
          var bestWeight = Int.MIN_VALUE

          for (stepDir in DIR_PERMS[rng.nextInt(24)]) {
            val next = tip + stepDir
            if (next.x !in 0 until cols || next.y !in 0 until rows) continue
            if (!isActive[next.x][next.y] || occupiedByOrder[next.x][next.y] != -1 || next in localVisited || next in forbidden) continue

            val distNextCenter = abs(next.x - centerX) + abs(next.y - centerY)
            var weight = ((maxCenterDist - distNextCenter) * 1.5f).toInt()

            var newUnblockedHits = 0
            for (w in rayWaiters[next.x][next.y]) {
              if (!isBlockedByLater[w] && w !in blockedByBody) {
                newUnblockedHits++
              }
            }
            if (newUnblockedHits > 0) {
              weight += when {
                blockedByBody.size >= 3 -> -4000 * newUnblockedHits
                blockedByBody.size == 2 && unblockedCount < 3 -> -3500 * newUnblockedHits
                blockedByBody.size == 2 && unblockedCount >= 3 -> (1800 * hardBias).toInt()
                blockedByBody.size == 1 && unblockedCount >= 2 -> (2400 * hardBias).toInt()
                blockedByBody.size == 1 -> -1200 * newUnblockedHits
                else -> (2400 * hardBias).toInt()
              }
            }
            if (rayInfluence[next.x][next.y] > 0) {
              weight += dependencyWeight * rayInfluence[next.x][next.y].coerceAtMost(5)
            }

            val isTurn = stepDir != prevStepDir
            if (isTurn && rng.nextFloat() < bendProbability) {
              weight += 28 + (hardBias * 24).toInt()
            } else if (!isTurn && rng.nextFloat() >= bendProbability) {
              weight += 8
            }

            var selfCoilBonus = 0
            if (body.size >= 3) {
              for (bIdx in 0 until body.size - 2) {
                val earlier = body[bIdx]
                if (abs(earlier.x - next.x) + abs(earlier.y - next.y) == 1) {
                  selfCoilBonus += (26 * hardBias).toInt()
                  break
                }
              }
            }

            var adjacentOccupied = 0
            var activeNeighbors = 0
            for (d in Direction.entries) {
              val adj = next + d
              if (adj.x in 0 until cols && adj.y in 0 until rows && isActive[adj.x][adj.y]) {
                activeNeighbors++
                if (occupiedByOrder[adj.x][adj.y] != -1) {
                  adjacentOccupied++
                }
              } else {
                adjacentOccupied++
              }
            }
            val boundaryCornerBonus = if (isIrregularShape) {
              when {
                activeNeighbors <= 2 -> maxOf(140, dependencyWeight * 2)
                activeNeighbors == 3 -> maxOf(40, dependencyWeight / 2)
                else -> 0
              }
            } else {
              if (activeNeighbors <= 2) 44 else 0
            }
            weight += selfCoilBonus + adjacentOccupied * 12 + boundaryCornerBonus + rng.nextInt(10)
            if (weight > bestWeight) {
              bestWeight = weight
              bestNext = next
              bestDir = stepDir
            }
          }
          if (bestNext == null) break
          body.add(bestNext)
          localVisited.add(bestNext)
          for (w in rayWaiters[bestNext.x][bestNext.y]) {
            if (!isBlockedByLater[w]) blockedByBody.add(w)
          }
          prevStepDir = bestDir
        }

        if (body.size >= effectiveMin && (!requireLock || blockedByBody.isNotEmpty())) {
          val cells = body.reversed()
          val trialArrow = Arrow(id = orderIdx + 1, cells = cells, direction = cand.dir)
          val trialSeq = if (hardBias >= 0.20f && reverseOrderArrows.size >= 3) {
            computeCurrentSeqMax(extraTailArrow = trialArrow)
          } else {
            1
          }
          val seqLimit = maxOf(3, currentSeqMax)
          if (trialSeq <= seqLimit) {
            currentSeqMax = maxOf(currentSeqMax, trialSeq)
            for (c in cells) {
              occupiedByOrder[c.x][c.y] = orderIdx
              markWaitersBlockedAt(c)
            }
            isBlockedByLater.add(false)
            unblockedCount++
            for (rCell in forbidden) {
              rayInfluence[rCell.x][rCell.y]++
              unblockedRayInfluence[rCell.x][rCell.y]++
              rayWaiters[rCell.x][rCell.y].add(orderIdx)
            }
            dirCounts[cand.dir.ordinal]++
            headDirAt[cand.head.x][cand.head.y] = cand.dir.ordinal
            reverseOrderArrows.add(trialArrow)
            reverseRays.add(forbidden)
            filledCells += cells.size
            return true
          } else {
            validSnakesTested++
            if (trialSeq < bestFallbackSeq) {
              bestFallbackSeq = trialSeq
              bestFallbackCells = cells
              bestFallbackDir = cand.dir
              bestFallbackHead = cand.head
              bestFallbackForbidden = forbidden
            }
            if (validSnakesTested >= 18) break
          }
        }
      }
      val allowFallbackSeqViolation = allowSeqBump &&
        !allowBoundaryExits &&
        filledCells < (totalActive * 0.85f).toInt() &&
        bestFallbackSeq <= 4
      if (allowFallbackSeqViolation && bestFallbackCells != null) {
        currentSeqMax = maxOf(currentSeqMax, bestFallbackSeq)
        val cells = bestFallbackCells
        val forbidden = bestFallbackForbidden!!
        for (c in cells) {
          occupiedByOrder[c.x][c.y] = orderIdx
          markWaitersBlockedAt(c)
        }
        isBlockedByLater.add(false)
        unblockedCount++
        for (rCell in forbidden) {
          rayInfluence[rCell.x][rCell.y]++
          unblockedRayInfluence[rCell.x][rCell.y]++
          rayWaiters[rCell.x][rCell.y].add(orderIdx)
        }
        dirCounts[bestFallbackDir.ordinal]++
        headDirAt[bestFallbackHead.x][bestFallbackHead.y] = bestFallbackDir.ordinal
        reverseOrderArrows.add(Arrow(id = orderIdx + 1, cells = cells, direction = bestFallbackDir))
        reverseRays.add(forbidden)
        filledCells += cells.size
        return true
      }
      return false
    }

    // Inserts a pocket arrow at a valid DAG index `pos` (maxWaiterIdx < pos <= minHitIdx)
    // so it is LOCKED at the start of the game and increases initialFreeCount by 0!
    fun tryInsertLockedPocketArrow(
      targetMinLen: Int,
      targetMaxLen: Int,
    ): Boolean {
      if (reverseOrderArrows.isEmpty()) return false
      data class LockedHeadCandidate(
        val head: GridPoint,
        val dir: Direction,
        val minHitIdx: Int,
        val maxWaiterIdx: Int,
        val score: Int,
      )

      val candidates = ArrayList<LockedHeadCandidate>(128)
      val shuffledDirs = Direction.entries.shuffled(rng)
      val maxDirCount = dirCounts.maxOrNull() ?: 0
      // Precompute how many arrows each arrow solely unlocks (min blocker > i in reverse order)
      val unlockLoad = IntArray(reverseOrderArrows.size)
      for (i in reverseOrderArrows.indices) {
        val a = reverseOrderArrows[i]
        var cur = a.head + a.direction
        var minBlocker = Int.MAX_VALUE
        while (cur.x in 0 until cols && cur.y in 0 until rows) {
          val occ = occupiedByOrder[cur.x][cur.y]
          if (occ > i && occ < minBlocker) {
            minBlocker = occ
          }
          cur += a.direction
        }
        if (minBlocker != Int.MAX_VALUE) {
          unlockLoad[minBlocker]++
        }
      }

      for (x in 0 until cols) {
        for (y in 0 until rows) {
          if (!isActive[x][y] || occupiedByOrder[x][y] != -1) continue
          val head = GridPoint(x, y)

          for (dir in shuffledDirs) {
            val neck = head + dir.opposite()
            if (neck.x !in 0 until cols || neck.y !in 0 until rows) continue
            if (!isActive[neck.x][neck.y] || occupiedByOrder[neck.x][neck.y] != -1) continue

            var minHitIdx = Int.MAX_VALUE
            var cur = head + dir
            while (cur.x in 0 until cols && cur.y in 0 until rows) {
              val occ = occupiedByOrder[cur.x][cur.y]
              if (occ != -1 && occ < minHitIdx) {
                minHitIdx = occ
              }
              cur += dir
            }
            if (minHitIdx == Int.MAX_VALUE) continue

            var maxWaiter = -1
            for (w in rayWaiters[head.x][head.y]) if (w > maxWaiter) maxWaiter = w
            for (w in rayWaiters[neck.x][neck.y]) if (w > maxWaiter) maxWaiter = w
            if (maxWaiter >= minHitIdx) continue

            var unblockedBeforeMin = 0
            for (w in rayWaiters[head.x][head.y]) {
              if (w <= minHitIdx && !isBlockedByLater[w]) unblockedBeforeMin++
            }
            for (w in rayWaiters[neck.x][neck.y]) {
              if (w <= minHitIdx && !isBlockedByLater[w]) unblockedBeforeMin++
            }

            val existingUnlockLoad = unlockLoad[minHitIdx]
            val dirBonus = (maxDirCount - dirCounts[dir.ordinal]) * 80
            val score = unblockedBeforeMin * 1600 + dirBonus + (minHitIdx - maxWaiter) * 8 -
              existingUnlockLoad * 4500 + rng.nextInt(15)
            candidates.add(LockedHeadCandidate(head, dir, minHitIdx, maxWaiter, score))
          }
        }
      }

      if (candidates.isEmpty()) return false
      candidates.sortByDescending { it.score }

      for (cand in candidates.take(28)) {
        val forbidden = rayCells(cand.head, cand.dir)
        val neck = cand.head + cand.dir.opposite()
        if (neck in forbidden) continue

        val effectiveMin = minOf(targetMinLen, targetMaxLen)
        val body = ArrayList<GridPoint>(targetMaxLen)
        body.add(cand.head)
        body.add(neck)
        val localVisited = HashSet<GridPoint>(targetMaxLen * 2)
        localVisited.add(cand.head)
        localVisited.add(neck)

        var prevStepDir = cand.dir.opposite()
        while (body.size < targetMaxLen) {
          val tip = body.last()
          var bestNext: GridPoint? = null
          var bestDir = prevStepDir
          var bestWeight = Int.MIN_VALUE

          for (stepDir in DIR_PERMS[rng.nextInt(24)]) {
            val next = tip + stepDir
            if (next.x !in 0 until cols || next.y !in 0 until rows) continue
            if (!isActive[next.x][next.y] || occupiedByOrder[next.x][next.y] != -1 || next in localVisited || next in forbidden) continue

            var stepMaxWaiter = -1
            for (w in rayWaiters[next.x][next.y]) if (w > stepMaxWaiter) stepMaxWaiter = w
            if (stepMaxWaiter >= cand.minHitIdx) continue

            var weight = 0
            for (w in rayWaiters[next.x][next.y]) {
              if (w < cand.minHitIdx && !isBlockedByLater[w]) weight += 900
            }
            if (stepDir != prevStepDir) weight += 24
            for (d in Direction.entries) {
              val adj = next + d
              if (adj.x !in 0 until cols || adj.y !in 0 until rows || !isActive[adj.x][adj.y] || occupiedByOrder[adj.x][adj.y] != -1) {
                weight += 14
              }
            }
            weight += rng.nextInt(10)
            if (weight > bestWeight) {
              bestWeight = weight
              bestNext = next
              bestDir = stepDir
            }
          }
          if (bestNext == null) break
          body.add(bestNext)
          localVisited.add(bestNext)
          prevStepDir = bestDir
        }

        if (body.size >= effectiveMin) {
          val insertPos = cand.minHitIdx
          val cells = body.reversed()
          val trialArrow = Arrow(
            id = reverseOrderArrows.size + 1,
            cells = cells,
            direction = cand.dir,
          )
          val trialSeq = if (hardBias >= 0.20f) {
            computeCurrentSeqMax(insertPos = insertPos, insertArrow = trialArrow)
          } else {
            1
          }
          if (hardBias >= 0.20f && trialSeq > maxOf(3, currentSeqMax)) {
            continue
          }
          currentSeqMax = maxOf(currentSeqMax, trialSeq)
          reverseOrderArrows.add(insertPos, trialArrow)
          reverseRays.add(insertPos, forbidden)
          rebuildOrderTracking()
          return true
        }
      }
      return false
    }

    var pocketFailedMinLen = Int.MAX_VALUE
    fun tryPocketCached(tMin: Int, tMax: Int): Boolean {
      if (tMin >= pocketFailedMinLen) return false
      val ok = tryInsertLockedPocketArrow(tMin, tMax)
      if (ok) {
        pocketFailedMinLen = Int.MAX_VALUE
      } else {
        pocketFailedMinLen = minOf(pocketFailedMinLen, tMin)
      }
      return ok
    }

    var stalls = 0
    while (filledCells < (totalActive * targetFill).toInt() && stalls < 16) {
      val effectiveMinStep = if (stalls >= 6) minOf(minLen, 3) else minLen
      val preferSingleChain = unblockedCount >= 1 && stalls < 5 && hardBias >= 0.45f
      val mustLock = preferSingleChain || (unblockedCount >= 2 && stalls < 10 && hardBias >= 0.45f)
      if (tryPlaceOne(effectiveMinStep, maxLen, requireLock = mustLock, allowSeqBump = stalls >= 8)) {
        pocketFailedMinLen = Int.MAX_VALUE
        stalls = 0
      } else if (unblockedCount >= 2 && mustLock && tryPocketCached(minOf(effectiveMinStep, 4), maxLen)) {
        stalls = 0
      } else {
        stalls++
      }
    }

    // Absorb leftover pockets into existing snakes FIRST to create longer, twistier puzzles
    runGapAbsorptionSweep()
    pocketFailedMinLen = Int.MAX_VALUE

    // Medium fill: keep unblockedCount <= 2 via locked DAG-insertions before allowing normal placement
    var medStalls = 0
    while (filledCells < totalActive && medStalls < 14) {
      val placedLocked = if (unblockedCount >= 2 || rng.nextFloat() < 0.78f) {
        tryPocketCached(minOf(3, maxLen), minOf(10, maxLen))
      } else {
        false
      }
      if (placedLocked) {
        medStalls = 0
      } else {
        val canPlaceNormal = unblockedCount < 2 || (medStalls >= 12 && unblockedCount < 3)
        if (canPlaceNormal && tryPlaceOne(minOf(3, maxLen), minOf(10, maxLen))) {
          pocketFailedMinLen = Int.MAX_VALUE
          medStalls = 0
        } else {
          medStalls++
        }
      }
    }

    // Micro fill: strictly prefer DAG-locked pocket insertions; only allow boundary exit when unblockedCount < 2
    var microStalls = 0
    while (filledCells < totalActive && microStalls < 24) {
      val placedLocked = tryPocketCached(2, minOf(7, maxLen))
      if (placedLocked) {
        microStalls = 0
      } else if (unblockedCount < 2 && tryPlaceOne(2, minOf(6, maxLen), allowBoundaryExits = true)) {
        pocketFailedMinLen = Int.MAX_VALUE
        microStalls = 0
      } else {
        microStalls++
      }
    }

    runGapAbsorptionSweep()

    val finalArrows = reverseOrderArrows.reversed().mapIndexed { index, arrow ->
      arrow.copy(id = index + 1)
    }

    return if (finalArrows.isNotEmpty() &&
      isValidArrowGeometry(finalArrows, cols, rows) &&
      canSolveAll(finalArrows, cols, rows)
    ) {
      finalArrows
    } else {
      createLevel2().arrows
    }
  }

  private data class LevelSpec(
    val cols: Int,
    val rows: Int,
    val shape: BoardShape,
    val difficulty: Difficulty,
    val minLen: Int,
    val maxLen: Int,
    val bendProb: Float,
    val targetFill: Float,
    val dependencyWeight: Int,
    val hardBias: Float,
    val precomputedMask: Set<GridPoint>? = null,
  )

  fun distancePointToSegmentSquared(
    px: Float,
    py: Float,
    ax: Float,
    ay: Float,
    bx: Float,
    by: Float,
  ): Float {
    val abx = bx - ax
    val aby = by - ay
    val apx = px - ax
    val apy = py - ay
    val lenSq = abx * abx + aby * aby
    if (lenSq <= 0.0001f) return apx * apx + apy * apy
    val t = ((apx * abx + apy * aby) / lenSq).coerceIn(0f, 1f)
    val cx = ax + t * abx
    val cy = ay + t * aby
    val dx = px - cx
    val dy = py - cy
    return dx * dx + dy * dy
  }

  fun gridDistance(a: GridPoint, b: GridPoint): Int = abs(a.x - b.x) + abs(a.y - b.y)
}
