package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AchievementSpec(
  val id: String,
  val title: String,
  val description: String,
  val targetValue: Int,
  val progressSelector: (PlayerProgressEntity) -> Int,
)

val ALL_ACHIEVEMENTS = listOf(
  AchievementSpec(
    id = "first_escape",
    title = "First Escape",
    description = "Clear your very first Arrow Puzzle level.",
    targetValue = 1,
    progressSelector = { it.totalLevelsCompleted },
  ),
  AchievementSpec(
    id = "sharp_mind",
    title = "Flawless Run",
    description = "Finish a level with all 3 hearts remaining.",
    targetValue = 1,
    progressSelector = { it.perfectLevelsCount },
  ),
  AchievementSpec(
    id = "rising_star",
    title = "Rising Tactician",
    description = "Complete Level 5 in the main campaign.",
    targetValue = 5,
    progressSelector = { it.highestLevelCompleted },
  ),
  AchievementSpec(
    id = "daily_pioneer",
    title = "Daily Challenger",
    description = "Earn your first Daily Challenge star.",
    targetValue = 1,
    progressSelector = { it.dailyChallengesCompleted },
  ),
  AchievementSpec(
    id = "arrow_sweeper",
    title = "Arrow Sweeper",
    description = "Clear 100 arrows across all puzzles.",
    targetValue = 100,
    progressSelector = { it.totalArrowsCleared },
  ),
  AchievementSpec(
    id = "perfectionist",
    title = "Perfectionist",
    description = "Complete 5 levels without losing a heart.",
    targetValue = 5,
    progressSelector = { it.perfectLevelsCount },
  ),
  AchievementSpec(
    id = "streak_keeper",
    title = "Daily Devotee",
    description = "Complete 5 Daily Challenges.",
    targetValue = 5,
    progressSelector = { it.dailyChallengesCompleted },
  ),
  AchievementSpec(
    id = "master_tactician",
    title = "Grand Strategist",
    description = "Complete 20 campaign levels.",
    targetValue = 20,
    progressSelector = { it.totalLevelsCompleted },
  ),
)

class GameRepository(private val dao: GameDao) {

  val progressFlow: Flow<PlayerProgressEntity> = dao.observeProgress().map {
    it ?: PlayerProgressEntity()
  }

  val dailyChallengesFlow: Flow<Map<String, DailyChallengeEntity>> =
    dao.observeDailyChallenges().map { list -> list.associateBy { it.dateKey } }

  val achievementsFlow: Flow<Map<String, AchievementEntity>> =
    dao.observeAchievements().map { list -> list.associateBy { it.id } }

  suspend fun ensureInitialized() {
    if (dao.getProgressOnce() == null) {
      dao.upsertProgress(PlayerProgressEntity())
    }
  }

  suspend fun markTutorialSeen() {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    if (!cur.tutorialSeen) {
      dao.upsertProgress(cur.copy(tutorialSeen = true))
    }
  }

  suspend fun setSoundEnabled(enabled: Boolean) {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    dao.upsertProgress(cur.copy(soundEnabled = enabled))
  }

  suspend fun setHapticsEnabled(enabled: Boolean) {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    dao.upsertProgress(cur.copy(hapticsEnabled = enabled))
  }

  suspend fun setSelectedPalette(paletteId: String) {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    dao.upsertProgress(cur.copy(selectedPaletteId = paletteId))
  }

  suspend fun recordLevelCompleted(
    levelNumber: Int,
    arrowsCleared: Int,
    mistakesMade: Int,
  ): List<AchievementSpec> {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    val nextLevel = if (levelNumber >= cur.currentLevel) levelNumber + 1 else cur.currentLevel
    val updated = cur.copy(
      currentLevel = nextLevel,
      highestLevelCompleted = maxOf(cur.highestLevelCompleted, levelNumber),
      totalArrowsCleared = cur.totalArrowsCleared + arrowsCleared,
      totalLevelsCompleted = cur.totalLevelsCompleted + 1,
      perfectLevelsCount = cur.perfectLevelsCount + (if (mistakesMade == 0) 1 else 0),
      tutorialSeen = true,
    )
    dao.upsertProgress(updated)
    return evaluateAndUnlockAchievements(updated)
  }

  suspend fun recordDailyCompleted(
    dateKey: String,
    arrowsCleared: Int,
    mistakesMade: Int,
    elapsedSeconds: Int,
  ): List<AchievementSpec> {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    val existingDaily = dao.getDailyChallenge(dateKey)
    val isFirstCompletionForDay = existingDaily == null || !existingDaily.completed
    val stars = when (mistakesMade) {
      0 -> 3
      1 -> 2
      else -> 1
    }
    dao.upsertDailyChallenge(
      DailyChallengeEntity(
        dateKey = dateKey,
        completed = true,
        starsEarned = maxOf(existingDaily?.starsEarned ?: 0, stars),
        mistakesMade = if (existingDaily?.completed == true) minOf(existingDaily.mistakesMade, mistakesMade) else mistakesMade,
        elapsedSeconds = if (existingDaily?.completed == true) minOf(existingDaily.elapsedSeconds, elapsedSeconds) else elapsedSeconds,
        completedAtMillis = System.currentTimeMillis(),
      )
    )
    val newDailyCount = cur.dailyChallengesCompleted + (if (isFirstCompletionForDay) 1 else 0)
    val newStreak = if (isFirstCompletionForDay) cur.currentDailyStreak + 1 else cur.currentDailyStreak
    val updated = cur.copy(
      totalArrowsCleared = cur.totalArrowsCleared + arrowsCleared,
      perfectLevelsCount = cur.perfectLevelsCount + (if (mistakesMade == 0) 1 else 0),
      dailyChallengesCompleted = newDailyCount,
      currentDailyStreak = newStreak,
      bestDailyStreak = maxOf(cur.bestDailyStreak, newStreak),
      lastDailyDateCompleted = dateKey,
    )
    dao.upsertProgress(updated)
    return evaluateAndUnlockAchievements(updated)
  }

  private suspend fun evaluateAndUnlockAchievements(progress: PlayerProgressEntity): List<AchievementSpec> {
    val existing = dao.getAchievementsOnce().associateBy { it.id }
    val newlyUnlocked = mutableListOf<AchievementSpec>()
    val now = System.currentTimeMillis()
    for (spec in ALL_ACHIEVEMENTS) {
      val wasUnlocked = existing[spec.id]?.unlocked == true
      if (!wasUnlocked && spec.progressSelector(progress) >= spec.targetValue) {
        dao.upsertAchievement(
          AchievementEntity(
            id = spec.id,
            unlocked = true,
            unlockedAtMillis = now,
          )
        )
        newlyUnlocked.add(spec)
      }
    }
    return newlyUnlocked
  }
}
