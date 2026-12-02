package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_progress")
data class PlayerProgressEntity(
  @PrimaryKey val id: Int = 1,
  val currentLevel: Int = 1,
  val highestLevelCompleted: Int = 0,
  val totalArrowsCleared: Int = 0,
  val totalLevelsCompleted: Int = 0,
  val perfectLevelsCount: Int = 0,
  val dailyChallengesCompleted: Int = 0,
  val currentDailyStreak: Int = 0,
  val bestDailyStreak: Int = 0,
  val lastDailyDateCompleted: String = "",
  val soundEnabled: Boolean = true,
  val hapticsEnabled: Boolean = true,
  val selectedPaletteId: String = "classic_blue",
  val tutorialSeen: Boolean = false,
)

@Entity(tableName = "daily_challenges")
data class DailyChallengeEntity(
  @PrimaryKey val dateKey: String, // YYYY-MM-DD
  val completed: Boolean = false,
  val starsEarned: Int = 0,
  val mistakesMade: Int = 0,
  val elapsedSeconds: Int = 0,
  val completedAtMillis: Long = 0L,
)

@Entity(tableName = "achievements")
data class AchievementEntity(
  @PrimaryKey val id: String,
  val unlocked: Boolean = false,
  val unlockedAtMillis: Long = 0L,
)
