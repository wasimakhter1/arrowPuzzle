package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.DailyChallengeEntity
import com.example.ui.components.TrophyIllustration
import com.example.ui.theme.GoldStar
import com.example.ui.theme.LocalArrowBoardColors
import com.example.ui.viewmodel.ArrowPuzzleViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun DailyTabScreen(
  dailyChallenges: Map<String, DailyChallengeEntity>,
  onPlayDaily: (dateKey: String, displayTitle: String) -> Unit,
  onPrewarmDaily: (dateKey: String, displayTitle: String) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val boardColors = LocalArrowBoardColors.current
  val todayCal = remember { Calendar.getInstance() }
  val todayYear = todayCal.get(Calendar.YEAR)
  val todayMonth = todayCal.get(Calendar.MONTH)
  val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)

  var displayedMonthOffset by remember { mutableIntStateOf(0) }
  val cal = remember(displayedMonthOffset) {
    (todayCal.clone() as Calendar).apply {
      set(Calendar.DAY_OF_MONTH, 1)
      add(Calendar.MONTH, displayedMonthOffset)
    }
  }
  val displayYear = cal.get(Calendar.YEAR)
  val displayMonth = cal.get(Calendar.MONTH)
  val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
  val firstDayOfWeekOffset = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0 = Sun
  val monthTitle = remember(displayYear, displayMonth) {
    SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
  }
  val monthNameOnly = remember(displayYear, displayMonth) {
    SimpleDateFormat("MMMM", Locale.US).format(cal.time)
  }

  var selectedDay by remember(displayedMonthOffset) {
    mutableIntStateOf(
      if (displayYear == todayYear && displayMonth == todayMonth) todayDay else 1
    )
  }

  val monthPrefix = "%04d-%02d-".format(displayYear, displayMonth + 1)
  val completedThisMonth = (1..daysInMonth).count { day ->
    val key = "%s%02d".format(monthPrefix, day)
    dailyChallenges[key]?.completed == true
  }

  val selectedDateKey = "%s%02d".format(monthPrefix, selectedDay)
  val selectedTitle = "$monthNameOnly $selectedDay"
  val isSelectedCompleted = dailyChallenges[selectedDateKey]?.completed == true

  LaunchedEffect(selectedDateKey) {
    onPrewarmDaily(selectedDateKey, selectedTitle)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .verticalScroll(rememberScrollState()),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Vibrant Blue Trophy Header
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.verticalGradient(
            colors = listOf(boardColors.heroGradientStart, boardColors.heroGradientEnd)
          )
        )
        .padding(top = 18.dp, bottom = 22.dp, start = 20.dp, end = 20.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = "Daily Challenges",
          style = MaterialTheme.typography.titleLarge,
          color = Color.White,
          fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(10.dp))
        TrophyIllustration(
          isGold = completedThisMonth > 0,
          modifier = Modifier.size(120.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = if (completedThisMonth == 0) {
            "Solve daily mazes to earn golden stars!"
          } else {
            "$completedThisMonth of $daysInMonth challenges conquered"
          },
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White.copy(alpha = 0.88f),
        )
      }
    }

    Spacer(modifier = Modifier.height(18.dp))

    // Calendar Section
    Column(
      modifier = Modifier
        .widthIn(max = 480.dp)
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = { displayedMonthOffset-- },
            modifier = Modifier.testTag("prev_month_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
              contentDescription = "Previous month",
            )
          }
          Text(
            text = monthTitle,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
          IconButton(
            onClick = { if (displayedMonthOffset < 0) displayedMonthOffset++ },
            enabled = displayedMonthOffset < 0,
            modifier = Modifier.testTag("next_month_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
              contentDescription = "Next month",
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = "Stars earned",
            tint = GoldStar,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "$completedThisMonth/$daysInMonth",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Weekday headers
      Row(modifier = Modifier.fillMaxWidth()) {
        listOf("S", "M", "T", "W", "T", "F", "S").forEach { dayLabel ->
          Text(
            text = dayLabel,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      val totalCells = firstDayOfWeekOffset + daysInMonth
      val numWeeks = (totalCells + 6) / 7
      for (week in 0 until numWeeks) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          for (dow in 0 until 7) {
            val cellIndex = week * 7 + dow
            val dayNum = cellIndex - firstDayOfWeekOffset + 1
            if (dayNum in 1..daysInMonth) {
              val isFuture = (displayYear > todayYear) ||
                (displayYear == todayYear && displayMonth > todayMonth) ||
                (displayYear == todayYear && displayMonth == todayMonth && dayNum > todayDay)
              val key = "%s%02d".format(monthPrefix, dayNum)
              val completed = dailyChallenges[key]?.completed == true
              val isSelected = selectedDay == dayNum

              Box(
                modifier = Modifier
                  .weight(1f)
                  .aspectRatio(1f)
                  .clip(CircleShape)
                  .background(
                    when {
                      isSelected -> MaterialTheme.colorScheme.primary
                      completed -> GoldStar.copy(alpha = 0.16f)
                      else -> Color.Transparent
                    }
                  )
                  .clickable(enabled = !isFuture) { selectedDay = dayNum }
                  .testTag("daily_day_$dayNum"),
                contentAlignment = Alignment.Center,
              ) {
                if (completed && !isSelected) {
                  Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                      imageVector = Icons.Rounded.Star,
                      contentDescription = "Day $dayNum completed",
                      tint = GoldStar,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = dayNum.toString(),
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onBackground,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                } else {
                  Text(
                    text = dayNum.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                      isSelected -> Color.White
                      isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                      else -> MaterialTheme.colorScheme.onBackground
                    },
                  )
                }
              }
            } else {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      Button(
        onClick = { onPlayDaily(selectedDateKey, selectedTitle) },
        shape = RoundedCornerShape(30.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = Color.White,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .height(58.dp)
          .testTag("play_daily_button"),
      ) {
        Text(
          text = if (isSelectedCompleted) "Replay $selectedTitle" else "Play $selectedTitle",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }

      Spacer(modifier = Modifier.height(20.dp))
    }
  }
}
