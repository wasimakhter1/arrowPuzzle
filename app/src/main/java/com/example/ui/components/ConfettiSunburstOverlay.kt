package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AchievementSpec
import com.example.model.PuzzleLevel
import com.example.ui.theme.GoldStar
import com.example.ui.theme.LocalArrowBoardColors
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiPiece(
  val xFraction: Float,
  val startYFraction: Float,
  val speed: Float,
  val swayAmp: Float,
  val swayFreq: Float,
  val widthDp: Float,
  val heightDp: Float,
  val color: Color,
  val initialAngle: Float,
  val spinSpeed: Float,
)

@Composable
fun ConfettiSunburstOverlay(
  level: PuzzleLevel,
  heartsRemaining: Int,
  elapsedSeconds: Int,
  newlyUnlockedAchievements: List<AchievementSpec>,
  onNextClick: () -> Unit,
  onMainClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val boardColors = LocalArrowBoardColors.current
  val transition = rememberInfiniteTransition(label = "sunburst_spin")
  val rayAngle by transition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(22_000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "ray_angle",
  )

  val startTime = remember { System.currentTimeMillis() }
  var nowMillis by remember { mutableLongStateOf(startTime) }
  LaunchedEffect(Unit) {
    while (true) {
      withFrameMillis {
        nowMillis = System.currentTimeMillis()
      }
    }
  }

  val confetti = remember {
    val palette = listOf(
      Color(0xFFFDE047),
      Color(0xFFFB7185),
      Color(0xFF34D399),
      Color(0xFF60A5FA),
      Color(0xFFC084FC),
      Color(0xFFFB923C),
    )
    val rng = Random(42)
    List(42) {
      ConfettiPiece(
        xFraction = rng.nextFloat(),
        startYFraction = rng.nextFloat() * -0.6f,
        speed = 0.25f + rng.nextFloat() * 0.28f,
        swayAmp = 10f + rng.nextFloat() * 20f,
        swayFreq = 1.6f + rng.nextFloat() * 2.4f,
        widthDp = 6f + rng.nextFloat() * 5f,
        heightDp = 9f + rng.nextFloat() * 8f,
        color = palette[it % palette.size],
        initialAngle = rng.nextFloat() * 360f,
        spinSpeed = 70f + rng.nextFloat() * 140f,
      )
    }
  }

  val elapsedSec = ((nowMillis - startTime) / 1000f).coerceAtLeast(0f)

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            boardColors.heroGradientEnd,
            boardColors.heroGradientStart,
            Color(0xFF1352D4),
          )
        )
      ),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val center = Offset(size.width / 2f, size.height * 0.44f)
      val radius = maxOf(size.width, size.height) * 1.15f
      val numRays = 16
      val stepDeg = 360f / numRays

      rotate(degrees = rayAngle, pivot = center) {
        for (i in 0 until numRays step 2) {
          val a1 = Math.toRadians((i * stepDeg).toDouble())
          val a2 = Math.toRadians(((i + 0.55f) * stepDeg).toDouble())
          val rayPath = Path().apply {
            moveTo(center.x, center.y)
            lineTo(
              center.x + (cos(a1) * radius).toFloat(),
              center.y + (sin(a1) * radius).toFloat(),
            )
            lineTo(
              center.x + (cos(a2) * radius).toFloat(),
              center.y + (sin(a2) * radius).toFloat(),
            )
            close()
          }
          drawPath(path = rayPath, color = Color.White.copy(alpha = 0.085f))
        }
      }

      for (piece in confetti) {
        val cycle = piece.startYFraction + elapsedSec * piece.speed
        val wrappedY = ((cycle % 1.3f) + 1.3f) % 1.3f - 0.15f
        val py = wrappedY * size.height
        val px = piece.xFraction * size.width + sin(elapsedSec * piece.swayFreq) * piece.swayAmp
        val w = piece.widthDp.dp.toPx()
        val h = piece.heightDp.dp.toPx()
        rotate(
          degrees = piece.initialAngle + elapsedSec * piece.spinSpeed,
          pivot = Offset(px, py),
        ) {
          drawRect(
            color = piece.color,
            topLeft = Offset(px - w / 2f, py - h / 2f),
            size = Size(w, h),
          )
        }
      }
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Spacer(modifier = Modifier.weight(0.75f))

      Text(
        text = if (level.isDailyChallenge) "Challenge Completed!" else "Level Completed!",
        style = MaterialTheme.typography.headlineLarge,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(26.dp))

      // Clean white rounded square preview card matching the video
      Surface(
        modifier = Modifier.size(214.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        shadowElevation = 18.dp,
      ) {
        MiniPuzzlePreview(
          level = level,
          arrowColor = Color(0xFF101D3D),
          dotColor = Color(0xFFCBD5E1),
          modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        )
      }

      if (newlyUnlockedAchievements.isNotEmpty()) {
        Spacer(modifier = Modifier.height(18.dp))
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = GoldStar.copy(alpha = 0.24f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = "Achievement unlocked",
              tint = GoldStar,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Unlocked: ${newlyUnlockedAchievements.joinToString { it.title }}",
              color = Color.White,
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }

      Spacer(modifier = Modifier.weight(1f))

      Button(
        onClick = onNextClick,
        shape = RoundedCornerShape(30.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = Color.White,
          contentColor = boardColors.heroGradientStart,
        ),
        modifier = Modifier
          .widthIn(max = 320.dp)
          .fillMaxWidth()
          .height(58.dp)
          .testTag("next_game_button"),
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = if (level.isDailyChallenge) "Daily Calendar" else "Next Game",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          if (!level.isDailyChallenge) {
            Text(
              text = "Level ${level.levelNumber + 1}",
              style = MaterialTheme.typography.labelMedium,
              color = boardColors.heroGradientStart.copy(alpha = 0.78f),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      TextButton(
        onClick = onMainClick,
        modifier = Modifier.testTag("victory_main_button"),
      ) {
        Text(
          text = "Main",
          color = Color.White,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}
