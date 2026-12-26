package com.egyphs.labeeb

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.egyphs.labeeb.data.model.ArcadeModeId
import com.egyphs.labeeb.data.model.UserPreferences
import com.egyphs.labeeb.data.repository.DailyPuzzlePicker
import com.egyphs.labeeb.ui.arcade.ArcadeHubScreen
import com.egyphs.labeeb.ui.arcade.BlendedTrainScreen
import com.egyphs.labeeb.ui.arcade.LetterCollapseScreen
import com.egyphs.labeeb.ui.arcade.ProverbRainScreen
import com.egyphs.labeeb.ui.arcade.RootHunterScreen
import com.egyphs.labeeb.ui.arcade.RootSnakeScreen
import com.egyphs.labeeb.ui.arcade.TashkeelCaravanScreen
import com.egyphs.labeeb.ui.screens.ChapterMapScreen
import com.egyphs.labeeb.ui.screens.GameplayScreen
import com.egyphs.labeeb.ui.screens.GameplayViewModel
import com.egyphs.labeeb.ui.screens.HomeScreen
import com.egyphs.labeeb.ui.screens.LevelMapScreen
import com.egyphs.labeeb.ui.screens.SettingsScreen
import com.egyphs.labeeb.ui.screens.ShopScreen
import com.egyphs.labeeb.ui.screens.SplashScreen
import com.egyphs.labeeb.ui.theme.LabeebTheme
import kotlinx.coroutines.launch

private object Routes {
  const val SPLASH = "splash"
  const val HOME = "home"
  const val LEVEL_MAP = "level_map"
  const val CHAPTERS = "chapters"
  const val PLAY = "play/{display}"
  const val ENDLESS = "endless/{packId}/{itemIndex}"
  const val DAILY = "daily"
  const val ARCADE = "arcade"
  const val ARCADE_MODE = "arcade/{modeKey}"
  const val SHOP = "shop"
  const val SETTINGS = "settings"
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val container = (application as LabeebApp).container
    val repo = container.repository
    val feedback = container.feedbackManager

    setContent {
      val prefs by repo.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
      val allProgress by repo.allProgressFlow.collectAsStateWithLifecycle(initialValue = emptyList())
      val dailyCompletions by repo.dailyCompletionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
      val milestoneClaims by repo.milestoneClaimsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
      val arcadeScores by repo.arcadeScoresFlow.collectAsStateWithLifecycle(initialValue = emptyList())

      val progressMap = remember(allProgress) { allProgress.associateBy { it.levelId } }
      val claimedSet = remember(milestoneClaims) { milestoneClaims.map { it.milestoneNumber }.toSet() }
      val arcadeScoreMap = remember(arcadeScores) { arcadeScores.associateBy { it.modeId } }
      val solvedCount = remember(allProgress) { allProgress.count { it.solved } }
      val labeebSolvedCount = remember(allProgress) { allProgress.count { !it.solved && it.solvedByLabeeb } }
      val dailySolvedToday = remember(dailyCompletions) {
        val today = DailyPuzzlePicker.todayKey()
        dailyCompletions.any { it.dateKey == today }
      }
      val dailyGiftAvailable = remember(prefs.lastLoginGiftDate) {
        prefs.lastLoginGiftDate != DailyPuzzlePicker.todayKey()
      }

      val scope = rememberCoroutineScope()
      var shopStatusMessage by remember { mutableStateOf<String?>(null) }
      var debugUnlockAllLevels by rememberSaveable { mutableStateOf(false) }

      LabeebTheme(darkTheme = prefs.isDarkTheme, reducedMotion = prefs.isReducedMotion) {
        val navController = rememberNavController()

        val navDuration = if (prefs.isReducedMotion) 0 else 280
        NavHost(
          navController = navController,
          startDestination = Routes.SPLASH,
          enterTransition = {
            fadeIn(tween(navDuration, easing = FastOutSlowInEasing)) +
              slideInHorizontally(tween(navDuration, easing = FastOutSlowInEasing)) { it / 12 }
          },
          exitTransition = {
            fadeOut(tween(navDuration / 2)) +
              slideOutHorizontally(tween(navDuration, easing = FastOutSlowInEasing)) { -it / 16 }
          },
          popEnterTransition = {
            fadeIn(tween(navDuration, easing = FastOutSlowInEasing)) +
              slideInHorizontally(tween(navDuration, easing = FastOutSlowInEasing)) { -it / 16 }
          },
          popExitTransition = {
            fadeOut(tween(navDuration / 2)) +
              slideOutHorizontally(tween(navDuration, easing = FastOutSlowInEasing)) { it / 12 }
          }
        ) {
          composable(Routes.SPLASH) {
            SplashScreen(
              totalLevels = repo.puzzles.size,
              onFinished = {
                navController.navigate(Routes.HOME) {
                  popUpTo(Routes.SPLASH) { inclusive = true }
                }
              }
            )
          }

          composable(Routes.HOME) {
            HomeScreen(
              prefs = prefs,
              solvedCount = solvedCount,
              totalLevels = repo.puzzles.size,
              dailySolvedToday = dailySolvedToday,
              dailyGiftAvailable = dailyGiftAvailable,
              onClaimDailyGift = {
                scope.launch {
                  if (repo.claimDailyLoginGift(coins = 25)) {
                    feedback.onWin(prefs.isSfxEnabled)
                  }
                }
              },
              onPlayContinue = { display -> navController.navigate("play/$display") },
              onOpenLevelMap = { navController.navigate(Routes.LEVEL_MAP) },
              onOpenChapters = { navController.navigate(Routes.CHAPTERS) },
              onOpenArcade = { navController.navigate(Routes.ARCADE) },
              onOpenDaily = { navController.navigate(Routes.DAILY) },
              onOpenShop = {
                shopStatusMessage = null
                navController.navigate(Routes.SHOP)
              },
              onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
          }

          composable(Routes.LEVEL_MAP) {
            LevelMapScreen(
              puzzles = repo.puzzles,
              progressMap = progressMap,
              claimedMilestones = claimedSet,
              coins = prefs.coins,
              onSelectLevel = { display -> navController.navigate("play/$display") },
              onBack = { navController.popBackStack() },
              debugUnlockAll = BuildConfig.DEBUG && debugUnlockAllLevels,
              isDebugBuild = BuildConfig.DEBUG,
              onToggleDebugUnlockAll = {
                if (BuildConfig.DEBUG) {
                  debugUnlockAllLevels = !debugUnlockAllLevels
                }
              }
            )
          }

          composable(Routes.CHAPTERS) {
            ChapterMapScreen(
              puzzles = repo.puzzles,
              endlessPacks = repo.endlessPacks,
              progressMap = progressMap,
              claimedMilestones = claimedSet,
              coins = prefs.coins,
              onSelectLevel = { display -> navController.navigate("play/$display") },
              onSelectEndlessPack = { packId -> navController.navigate("endless/$packId/0") },
              onBack = { navController.popBackStack() }
            )
          }

          composable(
            route = Routes.ENDLESS,
            arguments = listOf(
              navArgument("packId") { type = NavType.StringType },
              navArgument("itemIndex") { type = NavType.IntType }
            )
          ) { entry ->
            val packId = entry.arguments?.getString("packId") ?: "pack_roots"
            val itemIndex = entry.arguments?.getInt("itemIndex") ?: 0
            val vm: GameplayViewModel = viewModel(
              factory = viewModelFactory {
                initializer { GameplayViewModel(repo, feedback) }
              }
            )
            LaunchedEffect(packId, itemIndex) { vm.loadEndlessPuzzle(packId, itemIndex) }
            val state by vm.uiState.collectAsStateWithLifecycle()

            GameplayScreen(
              state = state,
              onTrayClick = vm::onTrayTileClick,
              onSlotClick = vm::onSlotClick,
              onBackspace = vm::onBackspace,
              onConfirm = vm::onConfirmClick,
              onChoiceClick = vm::onChoiceClick,
              onOpenHints = vm::openHintsSheet,
              onCloseHints = vm::closeHintsSheet,
              onApplyHint = vm::applyHint,
              onToggleSfx = vm::toggleSfx,
              onToggleProvenance = vm::toggleProvenancePreview,
              onRequestExit = vm::requestExitDialog,
              onConfirmExit = {
                vm.requestExitDialog(false)
                navController.popBackStack()
              },
              onNextLevel = { nextIdx ->
                navController.navigate("endless/$packId/$nextIdx") {
                  popUpTo(Routes.ENDLESS) { inclusive = true }
                }
              },
              onGoHome = {
                navController.navigate(Routes.HOME) {
                  popUpTo(Routes.HOME) { inclusive = true }
                }
              },
              onClearSnackbar = vm::clearSnackbar,
              onDismissTeachingBanner = vm::dismissTeachingBanner,
              onRainWordTapped = vm::onRainWordTapped,
              onRainWaveMissed = vm::onRainWaveMissed,
              onHunterCellTap = vm::onHunterCellTap,
              onHunterClear = vm::onHunterClear,
              onCaravanPick = vm::onCaravanPick,
              onCaravanTimeout = vm::onCaravanTimeout,
              onSnakeWordTap = vm::onSnakeWordTap
            )
          }

          composable(
            route = Routes.PLAY,
            arguments = listOf(navArgument("display") { type = NavType.IntType })
          ) { entry ->
            val display = entry.arguments?.getInt("display") ?: 1
            val vm: GameplayViewModel = viewModel(
              factory = viewModelFactory {
                initializer { GameplayViewModel(repo, feedback) }
              }
            )
            LaunchedEffect(display) { vm.loadLevelByDisplay(display) }
            val state by vm.uiState.collectAsStateWithLifecycle()

            GameplayScreen(
              state = state,
              onTrayClick = vm::onTrayTileClick,
              onSlotClick = vm::onSlotClick,
              onBackspace = vm::onBackspace,
              onConfirm = vm::onConfirmClick,
              onChoiceClick = vm::onChoiceClick,
              onOpenHints = vm::openHintsSheet,
              onCloseHints = vm::closeHintsSheet,
              onApplyHint = vm::applyHint,
              onToggleSfx = vm::toggleSfx,
              onToggleProvenance = vm::toggleProvenancePreview,
              onRequestExit = vm::requestExitDialog,
              onConfirmExit = {
                vm.requestExitDialog(false)
                navController.popBackStack()
              },
              onNextLevel = { nextDisplay ->
                navController.navigate("play/$nextDisplay") {
                  popUpTo(Routes.PLAY) { inclusive = true }
                }
              },
              onGoHome = {
                navController.navigate(Routes.HOME) {
                  popUpTo(Routes.HOME) { inclusive = true }
                }
              },
              onClearSnackbar = vm::clearSnackbar,
              onDismissTeachingBanner = vm::dismissTeachingBanner,
              onRainWordTapped = vm::onRainWordTapped,
              onRainWaveMissed = vm::onRainWaveMissed,
              onHunterCellTap = vm::onHunterCellTap,
              onHunterClear = vm::onHunterClear,
              onCaravanPick = vm::onCaravanPick,
              onCaravanTimeout = vm::onCaravanTimeout,
              onSnakeWordTap = vm::onSnakeWordTap
            )
          }

          composable(Routes.DAILY) {
            val vm: GameplayViewModel = viewModel(
              factory = viewModelFactory {
                initializer { GameplayViewModel(repo, feedback) }
              }
            )
            LaunchedEffect(Unit) { vm.loadDailyPuzzle() }
            val state by vm.uiState.collectAsStateWithLifecycle()

            GameplayScreen(
              state = state,
              onTrayClick = vm::onTrayTileClick,
              onSlotClick = vm::onSlotClick,
              onBackspace = vm::onBackspace,
              onConfirm = vm::onConfirmClick,
              onChoiceClick = vm::onChoiceClick,
              onOpenHints = vm::openHintsSheet,
              onCloseHints = vm::closeHintsSheet,
              onApplyHint = vm::applyHint,
              onToggleSfx = vm::toggleSfx,
              onToggleProvenance = vm::toggleProvenancePreview,
              onRequestExit = vm::requestExitDialog,
              onConfirmExit = {
                vm.requestExitDialog(false)
                navController.popBackStack()
              },
              onNextLevel = { navController.popBackStack() },
              onGoHome = {
                navController.navigate(Routes.HOME) {
                  popUpTo(Routes.HOME) { inclusive = true }
                }
              },
              onClearSnackbar = vm::clearSnackbar,
              onDismissTeachingBanner = vm::dismissTeachingBanner,
              onRainWordTapped = vm::onRainWordTapped,
              onRainWaveMissed = vm::onRainWaveMissed,
              onHunterCellTap = vm::onHunterCellTap,
              onHunterClear = vm::onHunterClear,
              onCaravanPick = vm::onCaravanPick,
              onCaravanTimeout = vm::onCaravanTimeout,
              onSnakeWordTap = vm::onSnakeWordTap
            )
          }

          composable(Routes.ARCADE) {
            ArcadeHubScreen(
              scores = arcadeScoreMap,
              coins = prefs.coins,
              onSelectMode = { mode -> navController.navigate("arcade/${mode.key}") },
              onBack = { navController.popBackStack() }
            )
          }

          composable(
            route = Routes.ARCADE_MODE,
            arguments = listOf(navArgument("modeKey") { type = NavType.StringType })
          ) { entry ->
            val modeKey = entry.arguments?.getString("modeKey")
            val mode = ArcadeModeId.entries.firstOrNull { it.key == modeKey } ?: ArcadeModeId.PROVERB_RAIN
            val spendCoins: (Int, () -> Unit) -> Unit = { cost, onSuccess ->
              scope.launch {
                if (repo.spendCoins(cost)) {
                  feedback.onHint(prefs.isSfxEnabled)
                  onSuccess()
                } else {
                  feedback.onError(prefs.isSfxEnabled)
                }
              }
            }
            val finishMode: (Int, Int, Int) -> Unit = { score, bestStreak, bonusCoins ->
              feedback.onWin(prefs.isSfxEnabled)
              scope.launch { repo.recordArcadeResult(mode, score, bestStreak, bonusCoins) }
            }
            val toggleSfx: () -> Unit = { scope.launch { repo.setSfxEnabled(!prefs.isSfxEnabled) } }
            val goBack: () -> Unit = { navController.popBackStack() }

            val onCorrectSfx: () -> Unit = { feedback.onCorrect(prefs.isSfxEnabled) }
            val onWrongSfx: () -> Unit = { feedback.onWrong(prefs.isSfxEnabled) }
            val onTickSfx: () -> Unit = { feedback.onTick(prefs.isSfxEnabled) }
            val onHeartLostSfx: () -> Unit = { feedback.onHeartLost(prefs.isSfxEnabled) }
            val onLevelLoseSfx: () -> Unit = { feedback.onLevelLose(prefs.isSfxEnabled) }

            when (mode) {
              ArcadeModeId.PROVERB_RAIN -> ProverbRainScreen(
                repo.arcadeLibrary.proverbRain, prefs.coins, prefs.isSfxEnabled,
                spendCoins, finishMode, toggleSfx, goBack,
                onCorrectSfx = onCorrectSfx, onWrongSfx = onWrongSfx,
                onTickSfx = onTickSfx,
                onHeartLostSfx = onHeartLostSfx,
                onLevelLoseSfx = onLevelLoseSfx
              )
              ArcadeModeId.ROOT_SNAKE -> RootSnakeScreen(
                repo.arcadeLibrary.rootFamilies, prefs.coins, prefs.isSfxEnabled,
                spendCoins, finishMode, toggleSfx, goBack,
                onCorrectSfx = onCorrectSfx, onWrongSfx = onWrongSfx
              )
              ArcadeModeId.LETTER_COLLAPSE -> LetterCollapseScreen(repo.arcadeLibrary.collapseTargets, prefs.coins, prefs.isSfxEnabled, spendCoins, finishMode, toggleSfx, goBack)
              ArcadeModeId.TASHKEEL_CARAVAN -> TashkeelCaravanScreen(
                repo.arcadeLibrary.tashkeelChallenges, prefs.coins, prefs.isSfxEnabled,
                spendCoins, finishMode, toggleSfx, goBack,
                onCorrectSfx = onCorrectSfx, onWrongSfx = onWrongSfx
              )
              ArcadeModeId.BLENDED_TRAIN -> BlendedTrainScreen(repo.arcadeLibrary.trainCars, prefs.coins, prefs.isSfxEnabled, spendCoins, finishMode, toggleSfx, goBack)
              ArcadeModeId.ROOT_HUNTER -> RootHunterScreen(com.egyphs.labeeb.data.arabic.ArabicArcadeBanks.ROOT_GRID_PUZZLES, prefs.coins, prefs.isSfxEnabled, spendCoins, finishMode, toggleSfx, goBack)
            }
          }

          composable(Routes.SHOP) {
            ShopScreen(
              prefs = prefs,
              isOnline = repo.isDeviceOnline(),
              dailyGiftAvailable = dailyGiftAvailable,
              onClaimDailyGift = {
                scope.launch {
                  if (repo.claimDailyLoginGift(coins = 25)) {
                    feedback.onWin(prefs.isSfxEnabled)
                    shopStatusMessage = "تم استلام +25 عملة مجاناً من هدية الدخول اليومي!"
                  }
                }
              },
              statusMessage = shopStatusMessage,
              onRestorePurchases = {
                scope.launch {
                  val snapshot = repo.restorePurchases()
                  shopStatusMessage = snapshot.messageAr
                }
              },
              onOfflineActionNotice = { msg -> shopStatusMessage = msg },
              onBack = { navController.popBackStack() }
            )
          }

          composable(Routes.SETTINGS) {
            SettingsScreen(
              prefs = prefs,
              manifestSummary = repo.manifestSummary,
              solvedCount = solvedCount,
              labeebSolvedCount = labeebSolvedCount,
              onToggleDarkTheme = { enabled -> scope.launch { repo.setDarkTheme(enabled) } },
              onToggleSfx = { enabled -> scope.launch { repo.setSfxEnabled(enabled) } },
              onToggleReducedMotion = { enabled -> scope.launch { repo.setReducedMotion(enabled) } },
              onBack = { navController.popBackStack() }
            )
          }
        }
      }
    }
  }
}
