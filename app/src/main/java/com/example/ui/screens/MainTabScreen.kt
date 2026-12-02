package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DailyChallengeEntity
import com.example.data.PlayerProgressEntity
import com.example.ui.theme.LocalArrowBoardColors
import com.example.ui.viewmodel.ArrowPuzzleViewModel

@Composable
fun MainTabScreen(
  progress: PlayerProgressEntity,
  dailyChallenges: Map<String, DailyChallengeEntity>,
  onPlayCampaignLevel: (Int) -> Unit,
  onPlayTodayDaily: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val boardColors = LocalArrowBoardColors.current
  val todayKey = remember { ArrowPuzzleViewModel.todayDateKey() }
  val todayLabel = remember(todayKey) { ArrowPuzzleViewModel.formatDateTitle(todayKey) }
  val isTodayCompleted = dailyChallenges[todayKey]?.completed == true

  var showLevelPicker by remember { mutableStateOf(false) }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    // Subtle large diagonal watermark arrows like the video's Main screen
    Canvas(modifier = Modifier.fillMaxSize()) {
      val wm = boardColors.gridDot.copy(alpha = 0.22f)
      val stroke = 34.dp.toPx()

      // Left-to-right diagonal arrow watermark
      drawLine(
        color = wm,
        start = Offset(-size.width * 0.05f, size.height * 0.44f),
        end = Offset(size.width * 0.56f, size.height * 0.28f),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
      )
      drawPath(
        path = Path().apply {
          moveTo(size.width * 0.70f, size.height * 0.24f)
          lineTo(size.width * 0.46f, size.height * 0.21f)
          lineTo(size.width * 0.54f, size.height * 0.37f)
          close()
        },
        color = wm,
      )

      // Bottom diagonal arrow watermark
      drawLine(
        color = wm,
        start = Offset(size.width * 0.22f, size.height * 0.72f),
        end = Offset(size.width * 0.92f, size.height * 0.53f),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
      )
      drawPath(
        path = Path().apply {
          moveTo(size.width * 1.02f, size.height * 0.50f)
          lineTo(size.width * 0.80f, size.height * 0.47f)
          lineTo(size.width * 0.88f, size.height * 0.63f)
          close()
        },
        color = wm,
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(modifier = Modifier.height(8.dp))

      // Compact centered Daily Challenge Card matching the video (0:23, 1:04)
      Surface(
        modifier = Modifier
          .width(200.dp)
          .clip(RoundedCornerShape(22.dp))
          .clickable { onPlayTodayDaily(todayKey, todayLabel) }
          .testTag("home_daily_card"),
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 10.dp,
      ) {
        Box(
          modifier = Modifier
            .background(
              Brush.verticalGradient(
                colors = listOf(boardColors.heroGradientEnd, boardColors.heroGradientStart)
              )
            )
            .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color.White.copy(alpha = 0.22f),
              modifier = Modifier.size(44.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (isTodayCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.CalendarMonth,
                  contentDescription = "Daily Challenge",
                  tint = Color.White,
                  modifier = Modifier.size(26.dp),
                )
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
              text = "DAILY CHALLENGE",
              style = MaterialTheme.typography.labelMedium,
              fontSize = 11.sp,
              letterSpacing = 0.8.sp,
              color = Color.White.copy(alpha = 0.88f),
              fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
              text = todayLabel,
              style = MaterialTheme.typography.titleLarge,
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
              shape = RoundedCornerShape(18.dp),
              color = Color.White,
              modifier = Modifier.testTag("home_daily_play_button"),
            ) {
              Text(
                text = if (isTodayCompleted) "Replay" else "Play",
                color = boardColors.heroGradientStart,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.weight(1f))

      // Clean Centered "Arrow Puzzle" Headline
      Text(
        text = "Arrow Puzzle",
        style = MaterialTheme.typography.displayLarge,
        fontSize = 38.sp,
        color = MaterialTheme.colorScheme.onBackground,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.weight(1.1f))

      // Full-Width Primary "New Game / Level X" Pill Button
      Button(
        onClick = { onPlayCampaignLevel(progress.currentLevel) },
        shape = RoundedCornerShape(30.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = Color.White,
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
        modifier = Modifier
          .widthIn(max = 360.dp)
          .fillMaxWidth()
          .height(60.dp)
          .testTag("play_main_level_button"),
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = "New Game",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Level ${progress.currentLevel}",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.85f),
          )
        }
      }

      if (progress.highestLevelCompleted >= 1) {
        Spacer(modifier = Modifier.height(6.dp))
        TextButton(
          onClick = { showLevelPicker = true },
          modifier = Modifier.testTag("choose_level_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Select Level (1–${progress.currentLevel})",
            style = MaterialTheme.typography.labelLarge,
          )
        }
      } else {
        Spacer(modifier = Modifier.height(14.dp))
      }
    }
  }

  if (showLevelPicker) {
    val maxUnlocked = progress.currentLevel.coerceAtLeast(1)
    val levels = remember(maxUnlocked) { (1..maxUnlocked).toList() }
    val gridState = rememberLazyGridState(
      initialFirstVisibleItemIndex = (maxUnlocked - 1).coerceAtLeast(0),
    )
    AlertDialog(
      onDismissRequest = { showLevelPicker = false },
      title = { Text("Select Level", style = MaterialTheme.typography.headlineMedium) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = "Tap any unlocked level (1–$maxUnlocked) to play.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            state = gridState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 260.dp),
          ) {
            items(levels, key = { it }) { lvl ->
              val isCurrent = lvl == maxUnlocked
              val isCompleted = lvl <= progress.highestLevelCompleted
              val bgColor = when {
                isCurrent -> MaterialTheme.colorScheme.primary
                isCompleted -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
              }
              val textColor = when {
                isCurrent -> Color.White
                isCompleted -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              }
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = bgColor,
                modifier = Modifier
                  .size(48.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .then(
                    if (isCurrent) {
                      Modifier
                    } else {
                      Modifier.border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                      )
                    }
                  )
                  .clickable {
                    showLevelPicker = false
                    onPlayCampaignLevel(lvl)
                  }
                  .testTag("level_pick_$lvl"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = "$lvl",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                  )
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showLevelPicker = false
            onPlayCampaignLevel(maxUnlocked)
          },
        ) {
          Text("Play Level $maxUnlocked")
        }
      },
      dismissButton = {
        TextButton(onClick = { showLevelPicker = false }) {
          Text("Cancel")
        }
      },
    )
  }
}
