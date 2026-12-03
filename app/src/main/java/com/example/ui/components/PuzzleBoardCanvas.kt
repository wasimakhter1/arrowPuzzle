package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.engine.PuzzleGenerator
import com.example.model.Arrow
import com.example.model.PuzzleLevel
import com.example.ui.theme.LocalArrowBoardColors
import com.example.ui.viewmodel.BlockedArrowState
import com.example.ui.viewmodel.ExitingArrowState
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun PuzzleBoardCanvas(
  level: PuzzleLevel,
  remainingArrows: List<Arrow>,
  exitingArrows: List<ExitingArrowState>,
  blockedState: BlockedArrowState?,
  hintedArrowId: Int?,
  praiseMessage: String?,
  showTutorialHand: Boolean,
  hapticsEnabled: Boolean,
  onArrowTap: (Int) -> Boolean,
  modifier: Modifier = Modifier,
) {
  val boardColors = LocalArrowBoardColors.current
  val haptic = LocalHapticFeedback.current

  val currentArrows by rememberUpdatedState(remainingArrows)
  val currentOnArrowTap by rememberUpdatedState(onArrowTap)
  val currentHapticsEnabled by rememberUpdatedState(hapticsEnabled)

  var zoom by remember(level.levelNumber, level.dailyDateKey) { mutableFloatStateOf(1f) }
  var panX by remember(level.levelNumber, level.dailyDateKey) { mutableFloatStateOf(0f) }
  var panY by remember(level.levelNumber, level.dailyDateKey) { mutableFloatStateOf(0f) }

  var frameMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  val hasActiveAnimations = exitingArrows.isNotEmpty() || blockedState != null
  LaunchedEffect(hasActiveAnimations) {
    while (hasActiveAnimations) {
      withFrameMillis {
        frameMillis = System.currentTimeMillis()
      }
    }
  }

  val infiniteTransition = rememberInfiniteTransition(label = "board_pulse")
  val hintPulse by infiniteTransition.animateFloat(
    initialValue = 0.45f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(
      animation = tween(600, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "hint_pulse",
  )

  val tutorialBounce by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 9f,
    animationSpec = infiniteRepeatable(
      animation = tween(650, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "tutorial_bounce",
  )

  val blockedRecoil = remember { Animatable(0f) }
  LaunchedEffect(blockedState?.triggeredAtMillis) {
    if (blockedState != null) {
      blockedRecoil.snapTo(0f)
      blockedRecoil.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
    }
  }

  val tutorialHighlightId = remember(showTutorialHand, remainingArrows, level.levelNumber, level.cols, level.rows) {
    if (showTutorialHand && level.levelNumber == 1) {
      PuzzleGenerator.findSolvableArrowId(remainingArrows, level.cols, level.rows)
    } else {
      null
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .testTag("puzzle_board_canvas")
        .pointerInput(level.levelNumber, level.dailyDateKey) {
          val tapSlopPx = viewConfiguration.touchSlop
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val downPos = down.position
            var maxMoveDist = 0f
            var wasMultiTouch = false
            var lastUpPos = downPos

            do {
              val event = awaitPointerEvent()
              val pressed = event.changes.filter { it.pressed }
              if (pressed.size >= 2) {
                wasMultiTouch = true
              }

              if (pressed.size >= 2 || (zoom > 1.02f && !wasMultiTouch)) {
                val zoomChange = event.calculateZoom()
                val panChange = event.calculatePan()
                val panDist = panChange.getDistance()
                if (zoomChange != 1f || (pressed.size >= 2 && panDist > 0.5f) || (zoom > 1.02f && panDist > tapSlopPx * 0.4f)) {
                  val newZoom = (zoom * zoomChange).coerceIn(1f, 4.5f)
                  val centroid = event.calculateCentroid(useCurrent = false)
                  if (newZoom <= 1.02f) {
                    zoom = 1f
                    panX = 0f
                    panY = 0f
                  } else {
                    val maxOffsetX = size.width * (newZoom - 1f) * 0.6f
                    val maxOffsetY = size.height * (newZoom - 1f) * 0.6f
                    val zoomFactor = newZoom / zoom
                    val nextX = (panX - centroid.x) * zoomFactor + centroid.x + panChange.x
                    val nextY = (panY - centroid.y) * zoomFactor + centroid.y + panChange.y
                    zoom = newZoom
                    panX = nextX.coerceIn(-maxOffsetX, maxOffsetX)
                    panY = nextY.coerceIn(-maxOffsetY, maxOffsetY)
                  }
                  event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
              }

              for (change in event.changes) {
                val dist = (change.position - downPos).getDistance()
                if (dist > maxMoveDist) maxMoveDist = dist
                if (!change.pressed) {
                  lastUpPos = change.position
                }
              }
            } while (event.changes.any { it.pressed })

            // Instant tap detection without double-tap delay
            if (!wasMultiTouch && maxMoveDist <= tapSlopPx) {
              val metrics = computeBoardMetrics(
                width = size.width.toFloat(),
                height = size.height.toFloat(),
                cols = level.cols,
                rows = level.rows,
                zoom = zoom,
                panX = panX,
                panY = panY,
                maxCellPx = 42.dp.toPx(),
              )
              val hitRadiusPx = (metrics.cellSize * 0.48f).coerceAtLeast(28f)
              val hitRadiusSq = hitRadiusPx * hitRadiusPx

              var bestArrowId: Int? = null
              var bestDistSq = Float.MAX_VALUE
              for (arrow in currentArrows) {
                for (i in 0 until arrow.cells.lastIndex) {
                  val a = metrics.cellCenter(arrow.cells[i].x, arrow.cells[i].y)
                  val b = metrics.cellCenter(arrow.cells[i + 1].x, arrow.cells[i + 1].y)
                  val dSq = PuzzleGenerator.distancePointToSegmentSquared(
                    lastUpPos.x, lastUpPos.y, a.x, a.y, b.x, b.y
                  )
                  if (dSq < bestDistSq) {
                    bestDistSq = dSq
                    bestArrowId = arrow.id
                  }
                }
                val headPos = metrics.cellCenter(arrow.head.x, arrow.head.y)
                val tipOffset = Offset(
                  headPos.x + arrow.direction.dx * metrics.cellSize * 0.22f,
                  headPos.y + arrow.direction.dy * metrics.cellSize * 0.22f,
                )
                val headDistSq = PuzzleGenerator.distancePointToSegmentSquared(
                  lastUpPos.x, lastUpPos.y, headPos.x, headPos.y, tipOffset.x, tipOffset.y
                )
                if (headDistSq < bestDistSq) {
                  bestDistSq = headDistSq
                  bestArrowId = arrow.id
                }
              }

              if (bestArrowId != null && bestDistSq <= hitRadiusSq) {
                val cleared = currentOnArrowTap(bestArrowId)
                if (currentHapticsEnabled) {
                  haptic.performHapticFeedback(
                    if (cleared) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress
                  )
                }
              }
            }
          }
        },
    ) {
      val metrics = computeBoardMetrics(
        width = size.width,
        height = size.height,
        cols = level.cols,
        rows = level.rows,
        zoom = zoom,
        panX = panX,
        panY = panY,
        maxCellPx = 42.dp.toPx(),
      )

      // 1. Clean circular grid dots matching reference
      val dotRadius = (metrics.cellSize * 0.085f).coerceIn(0.65.dp.toPx(), 3.6.dp.toPx())
      val dotColor = boardColors.gridDot
      for (x in 0 until level.cols) {
        for (y in 0 until level.rows) {
          if (!level.isCellActive(x, y)) continue
          val center = metrics.cellCenter(x, y)
          if (center.x in -16f..(size.width + 16f) && center.y in -16f..(size.height + 16f)) {
            drawCircle(
              color = dotColor,
              radius = dotRadius,
              center = center,
            )
          }
        }
      }

      val strokeWidth = (metrics.cellSize * 0.135f).coerceIn(0.9.dp.toPx(), 5.5.dp.toPx())
      val exitTrackExtension = maxOf(size.width, size.height) * 1.25f

      // 2. Remaining arrows (idle, hinted, tutorial-guided, or blocked-snake recoil)
      for (arrow in remainingArrows) {
        val isBlocked = blockedState?.arrowId == arrow.id
        val isHinted = hintedArrowId == arrow.id
        val isTutorialHighlighted = !isBlocked && !isHinted && tutorialHighlightId == arrow.id

        val snakeAdvancePx = if (isBlocked) {
          sin(blockedRecoil.value * PI).toFloat() * metrics.cellSize * 0.28f
        } else {
          0f
        }

        val color = when {
          isBlocked -> boardColors.arrowBlocked
          isHinted -> boardColors.arrowHint
          isTutorialHighlighted -> boardColors.arrowFly
          else -> boardColors.arrowInk
        }

        if (isHinted) {
          drawSnakeArrow(
            arrow = arrow,
            metrics = metrics,
            color = boardColors.arrowHint.copy(alpha = 0.26f * hintPulse),
            strokeWidth = strokeWidth * 2.2f,
            advancePx = snakeAdvancePx,
            trackExtensionPx = exitTrackExtension,
          )
        } else if (isTutorialHighlighted) {
          drawSnakeArrow(
            arrow = arrow,
            metrics = metrics,
            color = boardColors.arrowFly.copy(alpha = 0.22f * hintPulse),
            strokeWidth = strokeWidth * 2.1f,
            advancePx = snakeAdvancePx,
            trackExtensionPx = exitTrackExtension,
          )
        }

        drawSnakeArrow(
          arrow = arrow,
          metrics = metrics,
          color = color,
          strokeWidth = strokeWidth,
          advancePx = snakeAdvancePx,
          trackExtensionPx = exitTrackExtension,
        )
      }

      // 3. Collision pulse ring at obstacle cell
      if (blockedState != null) {
        val obstacleCenter = metrics.cellCenter(blockedState.obstaclePoint.x, blockedState.obstaclePoint.y)
        val ringAlpha = (1f - blockedRecoil.value).coerceIn(0f, 1f)
        val ringRadius = metrics.cellSize * (0.22f + blockedRecoil.value * 0.2f)
        drawCircle(
          color = boardColors.arrowBlocked.copy(alpha = ringAlpha * 0.6f),
          radius = ringRadius,
          center = obstacleCenter,
          style = Stroke(width = 2.5.dp.toPx()),
        )
      }

      // 4. Exiting arrows slithering smoothly like snakes along their own path
      for (exiting in exitingArrows) {
        val elapsed = (frameMillis - exiting.startedAtMillis).coerceIn(0L, 300L)
        val rawT = (elapsed / 270f).coerceIn(0f, 1f)
        val easedT = FastOutLinearInEasing.transform(rawT)
        val bodyLength = (exiting.arrow.cells.size - 1) * metrics.cellSize
        val totalTravel = bodyLength + maxOf(size.width, size.height) * 0.85f
        val advancePx = easedT * totalTravel
        val alpha = if (rawT > 0.78f) (1f - (rawT - 0.78f) / 0.22f).coerceIn(0f, 1f) else 1f

        drawSnakeArrow(
          arrow = exiting.arrow,
          metrics = metrics,
          color = boardColors.arrowFly.copy(alpha = alpha),
          strokeWidth = strokeWidth,
          advancePx = advancePx,
          trackExtensionPx = exitTrackExtension,
        )
      }
    }

    // Level 1 Tutorial Callout ("Tap to remove")
    AnimatedVisibility(
      visible = showTutorialHand && remainingArrows.isNotEmpty(),
      enter = fadeIn() + scaleIn(),
      exit = fadeOut() + scaleOut(),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 52.dp)
        .offset { IntOffset(0, tutorialBounce.roundToInt()) },
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
          imageVector = Icons.Rounded.TouchApp,
          contentDescription = "Tap an arrow",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(36.dp),
        )
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primary,
          shadowElevation = 6.dp,
        ) {
          Text(
            text = "Tap to remove",
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
          )
        }
      }
    }

    // Floating Praise Badge ("Fantastic!", "Perfect!")
    AnimatedVisibility(
      visible = praiseMessage != null,
      enter = fadeIn(tween(150)) + scaleIn(tween(180)),
      exit = fadeOut(tween(180)) + scaleOut(tween(150)),
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Text(
            text = praiseMessage.orEmpty(),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }

    // Reset Zoom icon when zoomed in
    AnimatedVisibility(
      visible = zoom > 1.05f,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(16.dp),
    ) {
      FilledTonalIconButton(
        onClick = {
          zoom = 1f
          panX = 0f
          panY = 0f
        },
        modifier = Modifier.testTag("reset_zoom_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.ZoomOutMap,
          contentDescription = "Reset zoom",
        )
      }
    }
  }
}

@Composable
fun MiniPuzzlePreview(
  level: PuzzleLevel,
  arrowColor: Color,
  dotColor: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val metrics = computeBoardMetrics(
      width = size.width,
      height = size.height,
      cols = level.cols,
      rows = level.rows,
      zoom = 1f,
      panX = 0f,
      panY = 0f,
      paddingCells = 0.8f,
    )
    val dotRadius = (metrics.cellSize * 0.08f).coerceIn(1.1.dp.toPx(), 2.4.dp.toPx())
    for (x in 0 until level.cols) {
      for (y in 0 until level.rows) {
        if (!level.isCellActive(x, y)) continue
        drawCircle(
          color = dotColor,
          radius = dotRadius,
          center = metrics.cellCenter(x, y),
        )
      }
    }
    val strokeWidth = (metrics.cellSize * 0.135f).coerceIn(1.2.dp.toPx(), 3.6.dp.toPx())
    for (arrow in level.arrows) {
      drawSnakeArrow(
        arrow = arrow,
        metrics = metrics,
        color = arrowColor,
        strokeWidth = strokeWidth,
        advancePx = 0f,
        trackExtensionPx = 100f,
      )
    }
  }
}

private data class BoardMetrics(
  val cellSize: Float,
  val originX: Float,
  val originY: Float,
) {
  fun cellCenter(gx: Int, gy: Int): Offset =
    Offset(originX + gx * cellSize, originY + gy * cellSize)
}

private fun computeBoardMetrics(
  width: Float,
  height: Float,
  cols: Int,
  rows: Int,
  zoom: Float,
  panX: Float,
  panY: Float,
  paddingCells: Float = 1.6f,
  maxCellPx: Float = Float.MAX_VALUE,
): BoardMetrics {
  val fitCell = minOf(
    width / (cols - 1 + paddingCells).coerceAtLeast(2f),
    height / (rows - 1 + paddingCells).coerceAtLeast(2f),
  )
  val baseCell = minOf(fitCell, maxCellPx)
  val cellSize = baseCell * zoom
  val boardW = (cols - 1) * cellSize
  val boardH = (rows - 1) * cellSize
  val originX = (width - boardW) / 2f + panX
  val originY = (height - boardH) / 2f + panY
  return BoardMetrics(cellSize = cellSize, originX = originX, originY = originY)
}

/**
 * Draws an arrow slithering along its own polyline track extended along [arrow.direction].
 * When [advancePx] > 0, the tail slides around every corner of the arrow's original geometry
 * while the head leads out along [arrow.direction], creating authentic snake movement.
 */
private fun DrawScope.drawSnakeArrow(
  arrow: Arrow,
  metrics: BoardMetrics,
  color: Color,
  strokeWidth: Float,
  advancePx: Float,
  trackExtensionPx: Float,
) {
  if (arrow.cells.size < 2) return

  val n = arrow.cells.size
  val trackPts = ArrayList<Offset>(n + 1)
  for (cell in arrow.cells) {
    trackPts.add(metrics.cellCenter(cell.x, cell.y))
  }
  val headOrigin = trackPts.last()
  val dirX = arrow.direction.dx.toFloat()
  val dirY = arrow.direction.dy.toFloat()
  trackPts.add(Offset(headOrigin.x + dirX * trackExtensionPx, headOrigin.y + dirY * trackExtensionPx))

  // Cumulative arc lengths along trackPts
  val cumDist = FloatArray(trackPts.size)
  var bodyLength = 0f
  for (i in 1 until trackPts.size) {
    val d = hypot(trackPts[i].x - trackPts[i - 1].x, trackPts[i].y - trackPts[i - 1].y)
    cumDist[i] = cumDist[i - 1] + d
    if (i < n) {
      bodyLength = cumDist[i]
    }
  }

  val tailS = advancePx.coerceIn(0f, cumDist.last())
  val headS = (advancePx + bodyLength).coerceIn(tailS, cumDist.last())

  fun sampleAt(s: Float): Pair<Offset, Offset> {
    for (i in 1 until trackPts.size) {
      if (s <= cumDist[i] || i == trackPts.lastIndex) {
        val segStart = cumDist[i - 1]
        val segLen = (cumDist[i] - segStart).coerceAtLeast(0.0001f)
        val frac = ((s - segStart) / segLen).coerceIn(0f, 1f)
        val p0 = trackPts[i - 1]
        val p1 = trackPts[i]
        val pt = Offset(p0.x + (p1.x - p0.x) * frac, p0.y + (p1.y - p0.y) * frac)
        val tx = (p1.x - p0.x) / segLen
        val ty = (p1.y - p0.y) / segLen
        return pt to Offset(tx, ty)
      }
    }
    return trackPts.last() to Offset(dirX, dirY)
  }

  val (startPt, _) = sampleAt(tailS)
  val (headPt, headTangent) = sampleAt(headS)

  val hDirX = if (advancePx > 0.5f) dirX else headTangent.x
  val hDirY = if (advancePx > 0.5f) dirY else headTangent.y
  val perpX = -hDirY
  val perpY = hDirX

  val headLength = maxOf(metrics.cellSize * 0.34f, strokeWidth * 2.15f)
  val headHalfWidth = maxOf(metrics.cellSize * 0.21f, strokeWidth * 1.45f)

  val tip = Offset(
    headPt.x + hDirX * (headLength * 0.52f),
    headPt.y + hDirY * (headLength * 0.52f),
  )
  val baseCenter = Offset(
    tip.x - hDirX * headLength,
    tip.y - hDirY * headLength,
  )

  // End the shaft inside the arrowhead so round cap never protrudes beyond the tip
  val shaftStopS = headS - headLength * 0.22f
  if (shaftStopS > tailS + 0.01f) {
    val (shaftEndPt, _) = sampleAt(shaftStopS)

    val path = Path()
    path.moveTo(startPt.x, startPt.y)
    for (i in 1 until trackPts.size) {
      val d = cumDist[i]
      if (d > tailS && d < shaftStopS) {
        path.lineTo(trackPts[i].x, trackPts[i].y)
      }
    }
    path.lineTo(shaftEndPt.x, shaftEndPt.y)

    drawPath(
      path = path,
      color = color,
      style = Stroke(
        width = strokeWidth,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
      ),
    )
  }

  val headPath = Path().apply {
    moveTo(tip.x, tip.y)
    lineTo(baseCenter.x + perpX * headHalfWidth, baseCenter.y + perpY * headHalfWidth)
    lineTo(baseCenter.x - perpX * headHalfWidth, baseCenter.y - perpY * headHalfWidth)
    close()
  }
  drawPath(path = headPath, color = color)
}
