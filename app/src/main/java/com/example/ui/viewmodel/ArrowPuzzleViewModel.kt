package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AchievementEntity
import com.example.data.AchievementSpec
import com.example.data.AppDatabase
import com.example.data.DailyChallengeEntity
import com.example.data.GameRepository
import com.example.data.PlayerProgressEntity
import com.example.engine.PuzzleGenerator
import com.example.engine.SoundEffectsManager
import com.example.model.Arrow
import com.example.model.GridPoint
import com.example.model.PuzzleLevel
import com.example.model.ThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class ExitingArrowState(
  val arrow: Arrow,
  val startedAtMillis: Long = System.currentTimeMillis(),
)

data class BlockedArrowState(
  val arrowId: Int,
  val obstaclePoint: GridPoint,
  val triggeredAtMillis: Long = System.currentTimeMillis(),
)

data class GameUiState(
  val level: PuzzleLevel? = null,
  val isLoading: Boolean = false,
  val remainingArrows: List<Arrow> = emptyList(),
  val exitingArrows: List<ExitingArrowState> = emptyList(),
  val blockedState: BlockedArrowState? = null,
  val hintedArrowId: Int? = null,
  val heartsRemaining: Int = 3,
  val mistakesMade: Int = 0,
  val comboCount: Int = 0,
  val praiseMessage: String? = null,
  val elapsedSeconds: Int = 0,
  val isCompleted: Boolean = false,
  val isOutOfHearts: Boolean = false,
  val newlyUnlockedAchievements: List<AchievementSpec> = emptyList(),
  val showTutorialHand: Boolean = false,
)

class ArrowPuzzleViewModel(
  application: Application,
) : AndroidViewModel(application) {

  private val repository = GameRepository(AppDatabase.getInstance(application).gameDao())
  private val soundManager = SoundEffectsManager()

  val progress: StateFlow<PlayerProgressEntity> = repository.progressFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = PlayerProgressEntity(),
  )

  val dailyChallenges: StateFlow<Map<String, DailyChallengeEntity>> =
    repository.dailyChallengesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyMap(),
    )

  val achievements: StateFlow<Map<String, AchievementEntity>> =
    repository.achievementsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyMap(),
    )

  private val _gameState = MutableStateFlow(GameUiState())
  val gameState: StateFlow<GameUiState> = _gameState.asStateFlow()

  private val _shouldAutoLaunchTutorial = MutableStateFlow(false)
  val shouldAutoLaunchTutorial: StateFlow<Boolean> = _shouldAutoLaunchTutorial.asStateFlow()

  private var timerJob: Job? = null
  private var praiseJob: Job? = null
  private var prewarmJob: Job? = null

  init {
    viewModelScope.launch {
      repository.ensureInitialized()
      val saved = AppDatabase.getInstance(getApplication()).gameDao().getProgressOnce()
      if (saved != null && !saved.tutorialSeen && saved.highestLevelCompleted == 0) {
        _shouldAutoLaunchTutorial.value = true
      }
      val startLvl = (saved?.currentLevel ?: 1).coerceAtLeast(1)
      val todayKey = todayDateKey()
      val todayTitle = formatDateTitle(todayKey)
      launch(Dispatchers.Default) {
        PuzzleGenerator.prewarmDailyChallenge(todayKey, todayTitle)
        PuzzleGenerator.prewarmLevel(startLvl)
      }
    }
  }

  fun prewarmDailyChallenge(dateKey: String, displayTitle: String) {
    prewarmJob?.cancel()
    prewarmJob = viewModelScope.launch(Dispatchers.Default) {
      PuzzleGenerator.prewarmDailyChallenge(dateKey, displayTitle)
    }
  }

  fun consumeAutoLaunchTutorial() {
    _shouldAutoLaunchTutorial.value = false
    viewModelScope.launch { repository.markTutorialSeen() }
  }

  fun startCampaignLevel(levelNumber: Int = progress.value.currentLevel) {
    timerJob?.cancel()
    praiseJob?.cancel()
    _gameState.value = GameUiState(isLoading = true)
    viewModelScope.launch {
      val generated = withContext(Dispatchers.Default) {
        PuzzleGenerator.generateLevel(levelNumber.coerceAtLeast(1))
      }
      _gameState.value = GameUiState(
        level = generated,
        isLoading = false,
        remainingArrows = generated.arrows,
        heartsRemaining = 3,
        showTutorialHand = generated.levelNumber == 1,
      )
      startTimer()
    }
  }

  fun startDailyChallenge(dateKey: String, displayTitle: String) {
    timerJob?.cancel()
    praiseJob?.cancel()
    _gameState.value = GameUiState(isLoading = true)
    viewModelScope.launch {
      val generated = withContext(Dispatchers.Default) {
        PuzzleGenerator.generateDailyChallenge(dateKey, displayTitle)
      }
      _gameState.value = GameUiState(
        level = generated,
        isLoading = false,
        remainingArrows = generated.arrows,
        heartsRemaining = 3,
        showTutorialHand = false,
      )
      startTimer()
    }
  }

  fun restartCurrentLevel() {
    val current = _gameState.value.level ?: return
    if (current.isDailyChallenge && current.dailyDateKey != null) {
      startDailyChallenge(current.dailyDateKey, current.displayTitle)
    } else {
      startCampaignLevel(current.levelNumber)
    }
  }

  /**
   * Handles tapping an arrow on the puzzle canvas.
   * Returns true if the arrow escaped cleanly, false if it was blocked or ignored.
   */
  fun onArrowTapped(arrowId: Int): Boolean {
    val state = _gameState.value
    val level = state.level ?: return false
    if (state.isCompleted || state.isOutOfHearts || state.isLoading) return false

    val arrow = state.remainingArrows.firstOrNull { it.id == arrowId } ?: return false
    val obstacle = PuzzleGenerator.findFirstObstacle(
      arrow = arrow,
      remainingArrows = state.remainingArrows,
      cols = level.cols,
      rows = level.rows,
    )

    if (obstacle == null) {
      val newRemaining = state.remainingArrows.filterNot { it.id == arrowId }
      val newCombo = state.comboCount + 1
      val exitEntry = ExitingArrowState(arrow = arrow)
      val isLastArrow = newRemaining.isEmpty()

      if (progress.value.soundEnabled) {
        soundManager.playClearPop(newCombo)
      }

      val praise = when {
        isLastArrow -> listOf("Fantastic!", "Perfect!", "Brilliant!", "Spotless!").random()
        newCombo >= 5 && newCombo % 5 == 0 -> "${newCombo}x Flow!"
        else -> null
      }

      _gameState.update {
        it.copy(
          remainingArrows = newRemaining,
          exitingArrows = it.exitingArrows + exitEntry,
          blockedState = null,
          hintedArrowId = if (it.hintedArrowId == arrowId) null else it.hintedArrowId,
          comboCount = newCombo,
          praiseMessage = praise ?: it.praiseMessage,
          showTutorialHand = false,
        )
      }

      if (praise != null && !isLastArrow) {
        praiseJob?.cancel()
        praiseJob = viewModelScope.launch {
          delay(1200)
          _gameState.update { it.copy(praiseMessage = null) }
        }
      }

      viewModelScope.launch {
        delay(320)
        _gameState.update { cur ->
          cur.copy(exitingArrows = cur.exitingArrows.filterNot { it.arrow.id == arrowId })
        }
      }

      if (isLastArrow) {
        handleLevelVictory(level, state.mistakesMade, state.elapsedSeconds)
      }
      return true
    } else {
      if (progress.value.soundEnabled) {
        soundManager.playBlockedBump()
      }
      val newHearts = (state.heartsRemaining - 1).coerceAtLeast(0)
      val newMistakes = state.mistakesMade + 1
      val outOfHearts = newHearts == 0
      if (outOfHearts) {
        timerJob?.cancel()
      }
      _gameState.update {
        it.copy(
          blockedState = BlockedArrowState(arrowId = arrowId, obstaclePoint = obstacle),
          heartsRemaining = newHearts,
          mistakesMade = newMistakes,
          comboCount = 0,
          isOutOfHearts = outOfHearts,
        )
      }
      viewModelScope.launch {
        delay(300)
        _gameState.update { cur ->
          if (cur.blockedState?.arrowId == arrowId) cur.copy(blockedState = null) else cur
        }
      }
      return false
    }
  }

  fun requestHint() {
    val state = _gameState.value
    val level = state.level ?: return
    if (state.isCompleted || state.isOutOfHearts) return
    val solvableId = PuzzleGenerator.findSolvableArrowId(
      remainingArrows = state.remainingArrows,
      cols = level.cols,
      rows = level.rows,
    )
    _gameState.update { it.copy(hintedArrowId = solvableId) }
  }

  fun clearHint() {
    _gameState.update { it.copy(hintedArrowId = null) }
  }

  fun setSoundEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setSoundEnabled(enabled) }
  }

  fun setHapticsEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setHapticsEnabled(enabled) }
  }

  fun setSelectedPalette(palette: ThemePalette) {
    viewModelScope.launch { repository.setSelectedPalette(palette.id) }
  }

  fun pauseTimer() {
    timerJob?.cancel()
  }

  fun resumeTimerIfActive() {
    val state = _gameState.value
    if (state.level != null && !state.isCompleted && !state.isOutOfHearts && !state.isLoading) {
      if (timerJob?.isActive != true) {
        startTimer()
      }
    }
  }

  override fun onCleared() {
    timerJob?.cancel()
    praiseJob?.cancel()
    prewarmJob?.cancel()
    soundManager.release()
    super.onCleared()
  }

  private fun handleLevelVictory(level: PuzzleLevel, mistakesMade: Int, elapsedSeconds: Int) {
    timerJob?.cancel()
    if (!level.isDailyChallenge) {
      viewModelScope.launch(Dispatchers.Default) {
        PuzzleGenerator.prewarmLevel(level.levelNumber + 1)
      }
    }
    viewModelScope.launch {
      delay(300)
      if (progress.value.soundEnabled) {
        soundManager.playLevelComplete()
      }
      val unlocked = if (level.isDailyChallenge && level.dailyDateKey != null) {
        repository.recordDailyCompleted(
          dateKey = level.dailyDateKey,
          arrowsCleared = level.arrows.size,
          mistakesMade = mistakesMade,
          elapsedSeconds = elapsedSeconds,
        )
      } else {
        repository.recordLevelCompleted(
          levelNumber = level.levelNumber,
          arrowsCleared = level.arrows.size,
          mistakesMade = mistakesMade,
        )
      }
      _gameState.update {
        it.copy(
          isCompleted = true,
          newlyUnlockedAchievements = unlocked,
        )
      }
    }
  }

  private fun startTimer() {
    timerJob?.cancel()
    timerJob = viewModelScope.launch {
      while (true) {
        delay(1_000)
        _gameState.update {
          if (!it.isCompleted && !it.isOutOfHearts && !it.isLoading) {
            it.copy(elapsedSeconds = it.elapsedSeconds + 1)
          } else {
            it
          }
        }
      }
    }
  }

  companion object {
    fun todayDateKey(): String {
      val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
      return sdf.format(Calendar.getInstance().time)
    }

    fun formatDateTitle(dateKey: String): String {
      return try {
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("MMMM d", Locale.US)
        val date = inFmt.parse(dateKey)
        if (date != null) outFmt.format(date) else dateKey
      } catch (_: Throwable) {
        dateKey
      }
    }
  }
}
