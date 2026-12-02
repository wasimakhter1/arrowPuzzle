package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.ThemePalette

@Immutable
data class ArrowBoardColors(
  val arrowInk: Color,
  val arrowFly: Color,
  val arrowBlocked: Color,
  val arrowHint: Color,
  val gridDot: Color,
  val boardSurface: Color,
  val heroGradientStart: Color,
  val heroGradientEnd: Color,
  val subtleText: Color,
)

val LocalArrowBoardColors = staticCompositionLocalOf {
  ArrowBoardColors(
    arrowInk = SkyInk,
    arrowFly = SkyPrimary,
    arrowBlocked = BlockedCrimson,
    arrowHint = GoldStar,
    gridDot = SkyGridDot,
    boardSurface = SkyBackground,
    heroGradientStart = SkyPrimary,
    heroGradientEnd = SkySecondary,
    subtleText = Color(0xFF64748B),
  )
}

@Composable
fun ArrowPuzzleTheme(
  palette: ThemePalette = ThemePalette.CLASSIC_BLUE,
  content: @Composable () -> Unit,
) {
  val colorScheme = when (palette) {
    ThemePalette.CLASSIC_BLUE -> lightColorScheme(
      primary = SkyPrimary,
      onPrimary = Color.White,
      primaryContainer = SkySurfaceVariant,
      onPrimaryContainer = SkyInk,
      secondary = SkySecondary,
      onSecondary = Color.White,
      background = SkyBackground,
      onBackground = SkyInk,
      surface = SkySurface,
      onSurface = SkyInk,
      surfaceVariant = SkySurfaceVariant,
      onSurfaceVariant = Color(0xFF475569),
      error = BlockedCrimson,
      outline = Color(0xFFE2E8F0),
    )

    ThemePalette.EMERALD_ZEN -> lightColorScheme(
      primary = EmeraldPrimary,
      onPrimary = Color.White,
      primaryContainer = EmeraldSurfaceVariant,
      onPrimaryContainer = EmeraldInk,
      secondary = EmeraldSecondary,
      onSecondary = Color.White,
      background = EmeraldBackground,
      onBackground = EmeraldInk,
      surface = EmeraldSurface,
      onSurface = EmeraldInk,
      surfaceVariant = EmeraldSurfaceVariant,
      onSurfaceVariant = Color(0xFF3F6258),
      error = BlockedCrimson,
      outline = Color(0xFFD1EAE0),
    )

    ThemePalette.ROYAL_VIOLET -> lightColorScheme(
      primary = VioletPrimary,
      onPrimary = Color.White,
      primaryContainer = VioletSurfaceVariant,
      onPrimaryContainer = VioletInk,
      secondary = VioletSecondary,
      onSecondary = Color.White,
      background = VioletBackground,
      onBackground = VioletInk,
      surface = VioletSurface,
      onSurface = VioletInk,
      surfaceVariant = VioletSurfaceVariant,
      onSurfaceVariant = Color(0xFF5B4D7A),
      error = BlockedCrimson,
      outline = Color(0xFFE5DBFC),
    )

    ThemePalette.MIDNIGHT_DARK -> darkColorScheme(
      primary = MidnightPrimary,
      onPrimary = Color.White,
      primaryContainer = MidnightSurfaceVariant,
      onPrimaryContainer = MidnightInk,
      secondary = MidnightSecondary,
      onSecondary = Color(0xFF0B1220),
      background = MidnightBackground,
      onBackground = MidnightInk,
      surface = MidnightSurface,
      onSurface = MidnightInk,
      surfaceVariant = MidnightSurfaceVariant,
      onSurfaceVariant = Color(0xFF94A3B8),
      error = BlockedCrimson,
      outline = Color(0xFF263554),
    )
  }

  val boardColors = when (palette) {
    ThemePalette.CLASSIC_BLUE -> ArrowBoardColors(
      arrowInk = SkyInk,
      arrowFly = SkyPrimary,
      arrowBlocked = BlockedCrimson,
      arrowHint = GoldStar,
      gridDot = SkyGridDot,
      boardSurface = SkyBackground,
      heroGradientStart = Color(0xFF1D74FF),
      heroGradientEnd = Color(0xFF0EA5E9),
      subtleText = Color(0xFF64748B),
    )

    ThemePalette.EMERALD_ZEN -> ArrowBoardColors(
      arrowInk = EmeraldInk,
      arrowFly = EmeraldPrimary,
      arrowBlocked = BlockedCrimson,
      arrowHint = GoldStar,
      gridDot = EmeraldGridDot,
      boardSurface = EmeraldBackground,
      heroGradientStart = Color(0xFF059669),
      heroGradientEnd = Color(0xFF14B8A6),
      subtleText = Color(0xFF476A5F),
    )

    ThemePalette.ROYAL_VIOLET -> ArrowBoardColors(
      arrowInk = VioletInk,
      arrowFly = VioletPrimary,
      arrowBlocked = BlockedCrimson,
      arrowHint = GoldStar,
      gridDot = VioletGridDot,
      boardSurface = VioletBackground,
      heroGradientStart = Color(0xFF7C3AED),
      heroGradientEnd = Color(0xFF4F46E5),
      subtleText = Color(0xFF5E507D),
    )

    ThemePalette.MIDNIGHT_DARK -> ArrowBoardColors(
      arrowInk = MidnightInk,
      arrowFly = MidnightSecondary,
      arrowBlocked = BlockedCrimson,
      arrowHint = GoldStarLight,
      gridDot = MidnightGridDot,
      boardSurface = MidnightBackground,
      heroGradientStart = Color(0xFF2563EB),
      heroGradientEnd = Color(0xFF0284C7),
      subtleText = Color(0xFF94A3B8),
    )
  }

  CompositionLocalProvider(LocalArrowBoardColors provides boardColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = ArrowTypography,
      content = content,
    )
  }
}
