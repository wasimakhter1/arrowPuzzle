package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
  @Query("SELECT * FROM player_progress WHERE id = 1")
  fun observeProgress(): Flow<PlayerProgressEntity?>

  @Query("SELECT * FROM player_progress WHERE id = 1")
  suspend fun getProgressOnce(): PlayerProgressEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProgress(progress: PlayerProgressEntity)

  @Query("SELECT * FROM daily_challenges")
  fun observeDailyChallenges(): Flow<List<DailyChallengeEntity>>

  @Query("SELECT * FROM daily_challenges WHERE dateKey = :dateKey")
  suspend fun getDailyChallenge(dateKey: String): DailyChallengeEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDailyChallenge(record: DailyChallengeEntity)

  @Query("SELECT * FROM achievements")
  fun observeAchievements(): Flow<List<AchievementEntity>>

  @Query("SELECT * FROM achievements")
  suspend fun getAchievementsOnce(): List<AchievementEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAchievement(achievement: AchievementEntity)
}
