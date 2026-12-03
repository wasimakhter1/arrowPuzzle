package com.example

import com.example.engine.PuzzleGenerator
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleGeneratorTest {

  @Test
  fun campaignLevels_1_to_60_and_unlimited_areSolvableAndProgressivelyHarder() {
    var prevRectArea = 0
    val lastShapeSize = mutableMapOf<String, Int>()
    var level21Size = 0
    var level40Size = 0
    var level60Size = 0

    for (levelNum in 1..60) {
      val level = PuzzleGenerator.generateLevel(levelNum)
      assertTrue("Level $levelNum has no arrows", level.arrows.isNotEmpty())

      val allCells = level.arrows.flatMap { it.cells }
      assertTrue(
        "Level $levelNum has overlapping arrow cells",
        allCells.size == allCells.toSet().size,
      )

      assertTrue(
        "Level $levelNum has invalid arrow geometry or head direction!",
        PuzzleGenerator.isValidArrowGeometry(level.arrows, level.cols, level.rows),
      )

      assertTrue(
        "Level $levelNum is not solvable!",
        PuzzleGenerator.canSolveAll(level.arrows, level.cols, level.rows),
      )

      // All arrow cells must lie inside active shape mask
      for (cell in allCells) {
        assertTrue(
          "Level $levelNum cell $cell outside shape mask",
          level.isCellActive(cell.x, cell.y),
        )
      }

      val activeCount = level.activeCells?.size ?: (level.cols * level.rows)

      if (levelNum in 3..20) {
        assertTrue(
          "Level $levelNum active cells ($activeCount) did not grow from $prevRectArea",
          activeCount > prevRectArea,
        )
        prevRectArea = activeCount
        val fillRatio = allCells.size.toFloat() / activeCount.toFloat()
        assertTrue("Level $levelNum has too many gaps (fill=$fillRatio)", fillRatio >= 0.88f)
      }

      if (levelNum >= 21) {
        val shapeKey = level.shapeName ?: ""
        assertTrue("Level $levelNum should have a custom shape", level.activeCells != null)
        assertTrue("Level $levelNum ($shapeKey) should be larger than Level 20 ($activeCount <= $prevRectArea)", activeCount > prevRectArea)
        val prevSameShape = lastShapeSize[shapeKey] ?: 0
        assertTrue("Level $levelNum ($shapeKey) did not grow from previous $shapeKey ($activeCount <= $prevSameShape)", activeCount > prevSameShape)
        lastShapeSize[shapeKey] = activeCount
        if (levelNum == 21) level21Size = activeCount
        if (levelNum == 40) level40Size = activeCount
        if (levelNum == 60) level60Size = activeCount
        val fillRatio = allCells.size.toFloat() / activeCount.toFloat()
        assertTrue("Shaped Level $levelNum ($shapeKey) fill=$fillRatio too low", fillRatio >= 0.84f)
      }
    }

    assertTrue("Difficulty scale check failed: L21=$level21Size, L40=$level40Size, L60=$level60Size",
      level40Size > level21Size && level60Size > level40Size)

    for (highLevel in listOf(100, 250)) {
      val level = PuzzleGenerator.generateLevel(highLevel)
      assertTrue("Level $highLevel has no arrows", level.arrows.isNotEmpty())
      assertTrue(
        "Level $highLevel has invalid arrow geometry or head direction",
        PuzzleGenerator.isValidArrowGeometry(level.arrows, level.cols, level.rows),
      )
      assertTrue("Level $highLevel not solvable", PuzzleGenerator.canSolveAll(level.arrows, level.cols, level.rows))
      val activeCount = level.activeCells?.size ?: (level.cols * level.rows)
      assertTrue("Level $highLevel should be larger than Level 60 ($activeCount <= $level60Size)", activeCount > level60Size)
    }

    val l1 = PuzzleGenerator.generateLevel(1)
    val m1 = PuzzleGenerator.analyzeComplexity(l1.arrows, l1.cols, l1.rows)
    assertTrue("Level 1 should have only 1 initially free arrow (was ${m1.initialFreeCount})", m1.initialFreeCount == 1)
    assertTrue("Level 1 should require multiple waves (was ${m1.waveCount})", m1.waveCount >= 3)

    val l5 = PuzzleGenerator.generateLevel(5)
    val m5 = PuzzleGenerator.analyzeComplexity(l5.arrows, l5.cols, l5.rows)
    assertTrue("Level 5 should have at least 26 arrows (was ${l5.arrows.size})", l5.arrows.size >= 26)
    assertTrue(
      "Level 5 should have 1-3 ways at every move (free=${m5.initialFreeCount}, seqMax=${m5.seqMaxFree}, maxWave=${m5.maxWaveSize})",
      m5.initialFreeCount in 1..3 && m5.seqMaxFree <= 3,
    )
    assertTrue("Level 5 wave depth too shallow (${m5.waveCount})", m5.waveCount >= 5)

    for (checkLvl in listOf(1, 2, 3, 5, 10, 20, 30, 50)) {
      val lvl = PuzzleGenerator.generateLevel(checkLvl)
      val metrics = PuzzleGenerator.analyzeComplexity(lvl.arrows, lvl.cols, lvl.rows)
      val dirGroups = lvl.arrows.groupingBy { it.direction }.eachCount()
      assertTrue("Level $checkLvl missing directions: $dirGroups", dirGroups.size == 4)
      val maxShare = (dirGroups.values.maxOrNull() ?: 0).toFloat() / lvl.arrows.size.toFloat()
      assertTrue("Level $checkLvl skewed to one direction ($maxShare): $dirGroups", maxShare <= 0.42f)
      val lockedPct = (lvl.arrows.size - metrics.initialFreeCount).toFloat() / lvl.arrows.size.toFloat()
      println("BENCHMARK L$checkLvl: ${lvl.cols}x${lvl.rows}, arrows=${lvl.arrows.size}, free=${metrics.initialFreeCount}, seqMax=${metrics.seqMaxFree}, seq>3=${metrics.seqStepsAbove3}, maxWave=${metrics.maxWaveSize}, waves=${metrics.waveCount}, bends=${metrics.totalBends}")
      assertTrue(
        "Level $checkLvl too many ways at start (free=${metrics.initialFreeCount}/${lvl.arrows.size})",
        metrics.initialFreeCount in 1..3,
      )
      assertTrue(
        "Level $checkLvl exceeds 1-3 possible ways during play (seqMax=${metrics.seqMaxFree}, seq>3=${metrics.seqStepsAbove3}, maxWave=${metrics.maxWaveSize})",
        metrics.seqMaxFree <= 3,
      )
      if (checkLvl >= 5) {
        assertTrue("Level $checkLvl waves too shallow (${metrics.waveCount})", metrics.waveCount >= 6)
      }
    }
  }

  @Test
  fun dailyChallenges_areSolvableVeryHardAndFast() {
    PuzzleGenerator.clearCaches()
    var maxDailyMs = 0L
    var totalDailyMs = 0L
    for (day in 1..31) {
      val dateKey = "2026-12-%02d".format(day)
      val t0 = System.nanoTime()
      val level = PuzzleGenerator.generateDailyChallenge(dateKey, "December $day")
      val ms = (System.nanoTime() - t0) / 1_000_000L
      totalDailyMs += ms
      if (ms > maxDailyMs) maxDailyMs = ms

      assertTrue("Daily $dateKey has no arrows", level.arrows.isNotEmpty())
      assertTrue("Daily $dateKey should be Expert", level.difficulty.label == "Expert")

      val allCells = level.arrows.flatMap { it.cells }
      assertTrue(
        "Daily $dateKey has overlapping arrow cells",
        allCells.size == allCells.toSet().size,
      )
      for (cell in allCells) {
        assertTrue("Daily $dateKey cell $cell outside shape mask", level.isCellActive(cell.x, cell.y))
      }

      assertTrue(
        "Daily $dateKey has invalid arrow geometry or head direction!",
        PuzzleGenerator.isValidArrowGeometry(level.arrows, level.cols, level.rows),
      )

      assertTrue(
        "Daily $dateKey is not solvable!",
        PuzzleGenerator.canSolveAll(level.arrows, level.cols, level.rows),
      )

      val metrics = PuzzleGenerator.analyzeComplexity(level.arrows, level.cols, level.rows)
      val lockedPct = (level.arrows.size - metrics.initialFreeCount).toFloat() / level.arrows.size.toFloat()
      if (day <= 6) {
        println("BENCHMARK DAILY $dateKey (${level.shapeName ?: "Classic"}): ${ms}ms, arrows=${level.arrows.size}, free=${metrics.initialFreeCount}, seqMax=${metrics.seqMaxFree}, seq>3=${metrics.seqStepsAbove3}, maxWave=${metrics.maxWaveSize}, waves=${metrics.waveCount}")
      }
      assertTrue(
        "Daily $dateKey not tight enough (free=${metrics.initialFreeCount}/${level.arrows.size}, seqMax=${metrics.seqMaxFree}, seq>3=${metrics.seqStepsAbove3}, maxWave=${metrics.maxWaveSize}, locked=$lockedPct, waves=${metrics.waveCount})",
        metrics.initialFreeCount in 1..3 && metrics.seqMaxFree <= 3 && metrics.waveCount >= 10,
      )
    }
    println("DAILY TIMING SUMMARY: total=${totalDailyMs}ms across 31 days (avg=${totalDailyMs / 31}ms, max=${maxDailyMs}ms)")
  }
}
