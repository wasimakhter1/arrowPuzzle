package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PlayerProgressEntity
import com.example.model.ThemePalette
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldStar
import com.example.ui.theme.MidnightPrimary
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.VioletPrimary

@Composable
fun MeTabScreen(
  progress: PlayerProgressEntity,
  unlockedAchievementsCount: Int,
  totalAchievementsCount: Int,
  onNavigateAwards: () -> Unit,
  onNavigateAchievements: () -> Unit,
  onNavigateHowToPlay: () -> Unit,
  onToggleSound: (Boolean) -> Unit,
  onToggleHaptics: (Boolean) -> Unit,
  onSelectPalette: (ThemePalette) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAboutDialog by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 20.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = "Me",
        style = MaterialTheme.typography.headlineLarge,
        modifier = Modifier.padding(horizontal = 4.dp),
      )

      // Player Stats Summary Card
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp, horizontal = 12.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          StatItem(value = "${progress.totalLevelsCompleted}", label = "Cleared")
          StatItem(value = "${progress.totalArrowsCleared}", label = "Arrows")
          StatItem(value = "${progress.perfectLevelsCount}", label = "Flawless")
          StatItem(value = "${progress.dailyChallengesCompleted}", label = "Daily")
        }
      }

      // Awards & Achievements Card
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          MenuActionRow(
            icon = Icons.Rounded.EmojiEvents,
            iconBg = GoldStar.copy(alpha = 0.16f),
            iconTint = GoldStar,
            title = "Awards",
            subtitle = "${progress.dailyChallengesCompleted} daily trophies & badges",
            onClick = onNavigateAwards,
            modifier = Modifier.testTag("me_awards_row"),
          )
          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
          )
          MenuActionRow(
            icon = Icons.Rounded.SportsEsports,
            iconBg = SuccessMint.copy(alpha = 0.16f),
            iconTint = SuccessMint,
            title = "Achievements",
            subtitle = "$unlockedAchievementsCount of $totalAchievementsCount unlocked",
            onClick = onNavigateAchievements,
            modifier = Modifier.testTag("me_achievements_row"),
          )
        }
      }

      // Theme Palette Selector Card
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Palette,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = "Board Theme",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Spacer(modifier = Modifier.height(14.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ThemePalette.entries.forEach { palette ->
              val isSelected = progress.selectedPaletteId == palette.id
              val swatch = when (palette) {
                ThemePalette.CLASSIC_BLUE -> SkyPrimary
                ThemePalette.EMERALD_ZEN -> EmeraldPrimary
                ThemePalette.ROYAL_VIOLET -> VioletPrimary
                ThemePalette.MIDNIGHT_DARK -> MidnightPrimary
              }
              Surface(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(14.dp))
                  .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(14.dp),
                  )
                  .clickable { onSelectPalette(palette) }
                  .testTag("palette_${palette.id}"),
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) {
                  MaterialTheme.colorScheme.primaryContainer
                } else {
                  MaterialTheme.colorScheme.background
                },
              ) {
                Column(
                  modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Box(
                    modifier = Modifier
                      .size(22.dp)
                      .clip(CircleShape)
                      .background(if (palette.isDark) Color(0xFF0B1220) else swatch)
                      .border(2.dp, swatch, CircleShape),
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = palette.displayName.substringBefore(" "),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  )
                }
              }
            }
          }
        }
      }

      // Preferences & Help Card
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
              text = "Sound Effects",
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = progress.soundEnabled,
              onCheckedChange = onToggleSound,
              modifier = Modifier.testTag("sound_switch"),
            )
          }

          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
          )

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.Vibration,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
              text = "Haptic Feedback",
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = progress.hapticsEnabled,
              onCheckedChange = onToggleHaptics,
              modifier = Modifier.testTag("haptics_switch"),
            )
          }

          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
          )

          MenuActionRow(
            icon = Icons.AutoMirrored.Rounded.HelpOutline,
            iconBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            iconTint = MaterialTheme.colorScheme.primary,
            title = "How to Play",
            subtitle = "Rules, hints, and zoom tips",
            onClick = onNavigateHowToPlay,
            modifier = Modifier.testTag("me_help_row"),
          )

          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
          )

          MenuActionRow(
            icon = Icons.Rounded.Info,
            iconBg = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "About Arrow Puzzle",
            subtitle = "Version 1.0 • Pure logic puzzles",
            onClick = { showAboutDialog = true },
            modifier = Modifier.testTag("me_about_row"),
          )
        }
      }
    }
  }

  if (showAboutDialog) {
    AlertDialog(
      onDismissRequest = { showAboutDialog = false },
      title = { Text("Arrow Puzzle", style = MaterialTheme.typography.headlineMedium) },
      text = {
        Text(
          text = "Untangle interlocking directional arrows one move at a time. Every campaign level and daily challenge is generated with a guaranteed solvable path.",
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        TextButton(onClick = { showAboutDialog = false }) {
          Text("Got it")
        }
      },
    )
  }
}

@Composable
private fun StatItem(value: String, label: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.headlineMedium,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.Bold,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun MenuActionRow(
  icon: ImageVector,
  iconBg: Color,
  iconTint: Color,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 18.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Surface(
      shape = CircleShape,
      color = iconBg,
      modifier = Modifier.size(40.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(22.dp),
        )
      }
    }
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
