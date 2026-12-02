package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.PlayerProgressEntity
import com.example.ui.components.TrophyIllustration
import com.example.ui.theme.GoldStar

private data class AwardMilestone(
  val title: String,
  val requirement: String,
  val unlocked: Boolean,
)

@Composable
fun AwardsScreen(
  progress: PlayerProgressEntity,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val awards = listOf(
    AwardMilestone(
      title = "First Spark",
      requirement = "Complete 1 Daily Challenge",
      unlocked = progress.dailyChallengesCompleted >= 1,
    ),
    AwardMilestone(
      title = "Campaign Explorer",
      requirement = "Reach Level 10",
      unlocked = progress.highestLevelCompleted >= 10,
    ),
    AwardMilestone(
      title = "Zero-Mistake Ace",
      requirement = "5 Flawless Clears",
      unlocked = progress.perfectLevelsCount >= 5,
    ),
    AwardMilestone(
      title = "Daily Crown",
      requirement = "Complete 10 Daily Challenges",
      unlocked = progress.dailyChallengesCompleted >= 10,
    ),
    AwardMilestone(
      title = "Streak Champion",
      requirement = "5-Day Daily Streak",
      unlocked = progress.bestDailyStreak >= 5,
    ),
    AwardMilestone(
      title = "Arrow Legend",
      requirement = "Clear 500 Arrows",
      unlocked = progress.totalArrowsCleared >= 500,
    ),
  )

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.safeDrawing),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.testTag("awards_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
          contentDescription = "Back",
          tint = MaterialTheme.colorScheme.primary,
        )
      }
      Text(
        text = "Awards",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f),
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.size(48.dp))
    }

    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 156.dp),
      contentPadding = PaddingValues(20.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .widthIn(max = 620.dp)
        .fillMaxSize(),
    ) {
      items(awards) { award ->
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
          shadowElevation = 2.dp,
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            TrophyIllustration(
              isGold = award.unlocked,
              modifier = Modifier.size(84.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = award.title,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              color = if (award.unlocked) GoldStar else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = award.requirement,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }
  }
}
