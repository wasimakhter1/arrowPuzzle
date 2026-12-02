package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.PlayerProgressEntity
import com.example.model.Difficulty
import com.example.ui.components.ConfettiSunburstOverlay
import com.example.ui.components.PuzzleBoardCanvas
import com.example.ui.theme.BlockedCrimson
import com.example.ui.theme.GoldStar
import com.example.ui.theme.HeartRose
import com.example.ui.theme.SuccessMint
import com.example.ui.viewmodel.GameUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
  gameState: GameUiState,
  progress: PlayerProgressEntity,
  onArrowTap: (Int) -> Boolean,
  onRequestHint: () -> Unit,
  onRestartLevel: () -> Unit,
  onNextLevel: () -> Unit,
  onToggleSound: (Boolean) -> Unit,
  onToggleHaptics: (Boolean) -> Unit,
  onPauseTimer: () -> Unit,
  onResumeTimer: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showSettingsSheet by remember { mutableStateOf(false) }
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentPauseTimer by rememberUpdatedState(onPauseTimer)
  val currentResumeTimer by rememberUpdatedState(onResumeTimer)

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_STOP -> currentPauseTimer()
        Lifecycle.Event.ON_START -> currentResumeTimer()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      currentPauseTimer()
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
      // Top Navigation Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("game_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
            contentDescription = "Back",
            tint = MaterialTheme.colorScheme.primary,
          )
        }

        Text(
          text = gameState.level?.displayTitle ?: "Loading...",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
          textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )

        IconButton(
          onClick = { showSettingsSheet = true },
          modifier = Modifier.testTag("game_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = "Game settings",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }

      val level = gameState.level
      if (level != null && level.difficulty != Difficulty.TUTORIAL) {
        // HUD Row: Remaining Arrows | Hearts | Difficulty Badge
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Arrow count pill
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 2.dp,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.NorthEast,
                contentDescription = "Arrows remaining",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text = "${gameState.remainingArrows.size}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          // 3 Hearts
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            for (index in 1..3) {
              val isAlive = index <= gameState.heartsRemaining
              val heartColor by animateColorAsState(
                targetValue = if (isAlive) HeartRose else HeartRose.copy(alpha = 0.28f),
                label = "heart_color_$index",
              )
              val heartScale by animateFloatAsState(
                targetValue = if (isAlive) 1f else 0.85f,
                animationSpec = spring(),
                label = "heart_scale_$index",
              )
              Icon(
                imageVector = if (isAlive) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isAlive) "Heart intact" else "Heart lost",
                tint = heartColor,
                modifier = Modifier
                  .size(26.dp)
                  .scale(heartScale),
              )
            }
          }

          // Difficulty Pill
          val diffColor = when (level.difficulty) {
            Difficulty.TUTORIAL -> MaterialTheme.colorScheme.primary
            Difficulty.EASY -> SuccessMint
            Difficulty.NORMAL -> MaterialTheme.colorScheme.primary
            Difficulty.HARD -> GoldStar
            Difficulty.EXPERT -> BlockedCrimson
          }
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 2.dp,
          ) {
            Text(
              text = level.difficulty.label,
              style = MaterialTheme.typography.labelLarge,
              color = diffColor,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
          }
        }
      }

      // Main Puzzle Canvas Area
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        if (gameState.isLoading || level == null) {
          CircularProgressIndicator()
        } else {
          PuzzleBoardCanvas(
            level = level,
            remainingArrows = gameState.remainingArrows,
            exitingArrows = gameState.exitingArrows,
            blockedState = gameState.blockedState,
            hintedArrowId = gameState.hintedArrowId,
            praiseMessage = gameState.praiseMessage,
            showTutorialHand = gameState.showTutorialHand,
            hapticsEnabled = progress.hapticsEnabled,
            onArrowTap = onArrowTap,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }

      if (level != null && !gameState.isCompleted) {
        if (level.difficulty == Difficulty.HARD || level.difficulty == Difficulty.EXPERT) {
          Text(
            text = "Pinch to zoom • Drag to pan",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
              .align(Alignment.CenterHorizontally)
              .padding(bottom = 4.dp),
          )
        }

        if (level.difficulty != Difficulty.TUTORIAL) {
          Surface(
            onClick = onRequestHint,
            enabled = !gameState.isLoading && gameState.remainingArrows.isNotEmpty(),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            tonalElevation = 3.dp,
            modifier = Modifier
              .align(Alignment.CenterHorizontally)
              .padding(bottom = 14.dp)
              .size(54.dp)
              .testTag("game_hint_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Lightbulb,
                contentDescription = "Show hint",
                tint = GoldStar,
                modifier = Modifier.size(28.dp),
              )
            }
          }
        }
      }
    }

    // Victory Sunburst & Confetti Overlay
    if (gameState.isCompleted && gameState.level != null) {
      ConfettiSunburstOverlay(
        level = gameState.level,
        heartsRemaining = gameState.heartsRemaining,
        elapsedSeconds = gameState.elapsedSeconds,
        newlyUnlockedAchievements = gameState.newlyUnlockedAchievements,
        onNextClick = onNextLevel,
        onMainClick = onBack,
      )
    }
  }

  // Out of Hearts Dialog
  if (gameState.isOutOfHearts) {
    AlertDialog(
      onDismissRequest = {},
      title = {
        Text(
          text = "Out of Hearts",
          style = MaterialTheme.typography.headlineMedium,
        )
      },
      text = {
        Text(
          text = "Too many blocked taps! Take a closer look at which arrow has a clear exit path and try again.",
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = onRestartLevel,
          modifier = Modifier.testTag("retry_level_button"),
        ) {
          Text("Try Again")
        }
      },
      dismissButton = {
        TextButton(onClick = onBack) {
          Text("Main Menu")
        }
      },
    )
  }

  // In-game Quick Settings Sheet
  if (showSettingsSheet) {
    ModalBottomSheet(
      onDismissRequest = { showSettingsSheet = false },
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = "Puzzle Options",
          style = MaterialTheme.typography.headlineMedium,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Sound Effects",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
          )
          Switch(
            checked = progress.soundEnabled,
            onCheckedChange = onToggleSound,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Haptic Feedback",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
          )
          Switch(
            checked = progress.hapticsEnabled,
            onCheckedChange = onToggleHaptics,
          )
        }

        OutlinedButton(
          onClick = {
            showSettingsSheet = false
            onRestartLevel()
          },
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("restart_level_button"),
        ) {
          Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Restart Puzzle")
        }

        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}
