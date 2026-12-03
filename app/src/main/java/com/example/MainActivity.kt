package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ALL_ACHIEVEMENTS
import com.example.model.ThemePalette
import com.example.ui.screens.AchievementsScreen
import com.example.ui.screens.AwardsScreen
import com.example.ui.screens.DailyTabScreen
import com.example.ui.screens.GameScreen
import com.example.ui.screens.HowToPlayScreen
import com.example.ui.screens.MainTabScreen
import com.example.ui.screens.MeTabScreen
import com.example.ui.theme.ArrowPuzzleTheme
import com.example.ui.viewmodel.ArrowPuzzleViewModel

private object Routes {
  const val MAIN = "main"
  const val DAILY = "daily"
  const val ME = "me"
  const val GAME = "game"
  const val AWARDS = "awards"
  const val ACHIEVEMENTS = "achievements"
  const val HOW_TO_PLAY = "how_to_play"
}

private data class TopTab(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val TOP_TABS = listOf(
  TopTab(Routes.MAIN, "Main", Icons.Rounded.Home, Icons.Outlined.Home, "nav_main"),
  TopTab(Routes.DAILY, "Daily", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_daily"),
  TopTab(Routes.ME, "Me", Icons.Rounded.Person, Icons.Outlined.Person, "nav_me"),
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: ArrowPuzzleViewModel = viewModel()
      val progress by viewModel.progress.collectAsStateWithLifecycle()
      val dailyChallenges by viewModel.dailyChallenges.collectAsStateWithLifecycle()
      val achievements by viewModel.achievements.collectAsStateWithLifecycle()
      val gameState by viewModel.gameState.collectAsStateWithLifecycle()
      val shouldAutoLaunchTutorial by viewModel.shouldAutoLaunchTutorial.collectAsStateWithLifecycle()

      val selectedPalette = ThemePalette.entries.firstOrNull {
        it.id == progress.selectedPaletteId
      } ?: ThemePalette.CLASSIC_BLUE

      LaunchedEffect(selectedPalette.isDark) {
        enableEdgeToEdge(
          statusBarStyle = if (selectedPalette.isDark) {
            SystemBarStyle.dark(Color.Transparent.toArgb())
          } else {
            SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
          },
          navigationBarStyle = if (selectedPalette.isDark) {
            SystemBarStyle.dark(Color.Transparent.toArgb())
          } else {
            SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
          },
        )
      }

      ArrowPuzzleTheme(palette = selectedPalette) {
        ArrowPuzzleApp(
          viewModel = viewModel,
          progress = progress,
          dailyChallenges = dailyChallenges,
          achievements = achievements,
          gameState = gameState,
          shouldAutoLaunchTutorial = shouldAutoLaunchTutorial,
        )
      }
    }
  }
}

@Composable
private fun ArrowPuzzleApp(
  viewModel: ArrowPuzzleViewModel,
  progress: com.example.data.PlayerProgressEntity,
  dailyChallenges: Map<String, com.example.data.DailyChallengeEntity>,
  achievements: Map<String, com.example.data.AchievementEntity>,
  gameState: com.example.ui.viewmodel.GameUiState,
  shouldAutoLaunchTutorial: Boolean,
) {
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: Routes.MAIN

  LaunchedEffect(shouldAutoLaunchTutorial) {
    if (shouldAutoLaunchTutorial) {
      viewModel.consumeAutoLaunchTutorial()
      viewModel.startCampaignLevel(1)
      navController.navigate(Routes.GAME) {
        launchSingleTop = true
      }
    }
  }

  val isTopLevelRoute = currentRoute in setOf(Routes.MAIN, Routes.DAILY, Routes.ME)

  val unlockedCount = ALL_ACHIEVEMENTS.count { spec ->
    achievements[spec.id]?.unlocked == true ||
      spec.progressSelector(progress) >= spec.targetValue
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = if (isTopLevelRoute) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
      bottomBar = {
        if (isTopLevelRoute && !useNavRail) {
          NavigationBar(
            windowInsets = WindowInsets.navigationBars,
            containerColor = MaterialTheme.colorScheme.background,
            tonalElevation = 2.dp,
          ) {
            TOP_TABS.forEach { tab ->
              val selected = currentRoute == tab.route
              NavigationBarItem(
                selected = selected,
                onClick = {
                  navController.navigate(tab.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                      saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (isTopLevelRoute && useNavRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
          ) {
            Spacer(modifier = Modifier.weight(1f))
            TOP_TABS.forEach { tab ->
              val selected = currentRoute == tab.route
              NavigationRailItem(
                selected = selected,
                onClick = {
                  navController.navigate(tab.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                      saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
            Spacer(modifier = Modifier.weight(1f))
          }
        }

        NavHost(
          navController = navController,
          startDestination = Routes.MAIN,
          modifier = Modifier.weight(1f),
        ) {
          composable(Routes.MAIN) {
            MainTabScreen(
              progress = progress,
              dailyChallenges = dailyChallenges,
              onPlayCampaignLevel = { levelNum ->
                viewModel.startCampaignLevel(levelNum)
                navController.navigate(Routes.GAME)
              },
              onPlayTodayDaily = { dateKey, title ->
                viewModel.startDailyChallenge(dateKey, title)
                navController.navigate(Routes.GAME)
              },
            )
          }

          composable(Routes.DAILY) {
            DailyTabScreen(
              dailyChallenges = dailyChallenges,
              onPlayDaily = { dateKey, title ->
                viewModel.startDailyChallenge(dateKey, title)
                navController.navigate(Routes.GAME)
              },
              onPrewarmDaily = viewModel::prewarmDailyChallenge,
            )
          }

          composable(Routes.ME) {
            MeTabScreen(
              progress = progress,
              unlockedAchievementsCount = unlockedCount,
              totalAchievementsCount = ALL_ACHIEVEMENTS.size,
              onNavigateAwards = { navController.navigate(Routes.AWARDS) },
              onNavigateAchievements = { navController.navigate(Routes.ACHIEVEMENTS) },
              onNavigateHowToPlay = { navController.navigate(Routes.HOW_TO_PLAY) },
              onToggleSound = viewModel::setSoundEnabled,
              onToggleHaptics = viewModel::setHapticsEnabled,
              onSelectPalette = viewModel::setSelectedPalette,
            )
          }

          composable(Routes.GAME) {
            GameScreen(
              gameState = gameState,
              progress = progress,
              onArrowTap = viewModel::onArrowTapped,
              onRequestHint = viewModel::requestHint,
              onRestartLevel = viewModel::restartCurrentLevel,
              onNextLevel = {
                val lvl = gameState.level
                if (lvl != null && lvl.isDailyChallenge) {
                  viewModel.pauseTimer()
                  navController.popBackStack()
                } else {
                  val nextNum = (lvl?.levelNumber ?: progress.currentLevel) + 1
                  viewModel.startCampaignLevel(nextNum)
                }
              },
              onToggleSound = viewModel::setSoundEnabled,
              onToggleHaptics = viewModel::setHapticsEnabled,
              onPauseTimer = viewModel::pauseTimer,
              onResumeTimer = viewModel::resumeTimerIfActive,
              onBack = {
                viewModel.pauseTimer()
                navController.popBackStack()
              },
            )
          }

          composable(Routes.AWARDS) {
            AwardsScreen(
              progress = progress,
              onBack = { navController.popBackStack() },
            )
          }

          composable(Routes.ACHIEVEMENTS) {
            AchievementsScreen(
              progress = progress,
              achievementEntities = achievements,
              onBack = { navController.popBackStack() },
            )
          }

          composable(Routes.HOW_TO_PLAY) {
            HowToPlayScreen(
              onBack = { navController.popBackStack() },
            )
          }
        }
      }
    }
  }
}
