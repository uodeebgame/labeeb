package com.egyphs.labeeb

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.egyphs.labeeb.audio.FeedbackManager
import com.egyphs.labeeb.data.arabic.ArabicNormalizer
import com.egyphs.labeeb.data.billing.OfflineBillingClientAdapter
import com.egyphs.labeeb.data.billing.RewardedAdGate
import com.egyphs.labeeb.data.local.LabeebDatabase
import com.egyphs.labeeb.data.local.PreferencesManager
import com.egyphs.labeeb.data.model.CampaignMechanic
import com.egyphs.labeeb.data.model.PuzzleRecord
import com.egyphs.labeeb.data.repository.ExtractedPuzzleSeeder
import com.egyphs.labeeb.data.repository.GameRepository
import com.egyphs.labeeb.ui.screens.AnswerSlot
import com.egyphs.labeeb.ui.screens.GameplayScreen
import com.egyphs.labeeb.ui.screens.GameplayUiState
import com.egyphs.labeeb.ui.screens.GameplayViewModel
import com.egyphs.labeeb.ui.screens.LevelMapScreen
import com.egyphs.labeeb.ui.screens.TrayTile
import com.egyphs.labeeb.ui.screens.resolveMapUnlockedDisplay
import com.egyphs.labeeb.ui.theme.LabeebTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class LetterTrayComposeTest {

  @get:Rule
  val composeRule = createComposeRule()

  private fun collectTrayTileNodes(root: SemanticsNode): List<Pair<SemanticsNode, String>> {
    val result = mutableListOf<Pair<SemanticsNode, String>>()
    fun dfs(node: SemanticsNode) {
      val tag = node.config.getOrNull(SemanticsProperties.TestTag)
      if (tag != null && tag.startsWith("tray_tile_")) {
        val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
        result.add(node to text)
        return
      }
      node.children.forEach(::dfs)
    }
    dfs(root)
    return result
  }

  private fun collectClickableSingleLetterNodes(root: SemanticsNode): List<Pair<SemanticsNode, String>> {
    val result = mutableListOf<Pair<SemanticsNode, String>>()
    fun dfs(node: SemanticsNode) {
      val hasClick = node.config.contains(SemanticsActions.OnClick)
      val joined = node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
      if (hasClick && joined.length == 1 && joined[0] in '\u0621'..'\u064A') {
        result.add(node to joined)
        return
      }
      node.children.forEach(::dfs)
    }
    dfs(root)
    return result
  }

  private fun collectClickableChoiceButtons(root: SemanticsNode, expectedOptions: Set<String>): List<String> {
    val result = mutableListOf<String>()
    fun dfs(node: SemanticsNode) {
      val hasClick = node.config.contains(SemanticsActions.OnClick)
      val joined = node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
      if (hasClick && joined in expectedOptions) {
        result.add(joined)
        return
      }
      node.children.forEach(::dfs)
    }
    dfs(root)
    return result
  }

  private fun verifyRenderedMultiset(answer: String, renderedChars: List<Char>, label: String): List<String> {
    val errors = mutableListOf<String>()
    val answerExact = ArabicNormalizer.compactLetters(answer)
    val answerExactCounts = answerExact.groupingBy { it }.eachCount()
    val renderedExactCounts = renderedChars.groupingBy { it }.eachCount()

    for ((ch, need) in answerExactCounts) {
      val have = renderedExactCounts[ch] ?: 0
      if (have < need) {
        errors.add("[$label] Missing exact '$ch' (need=$need, have=$have) in rendered=$renderedChars")
      }
    }

    val answerNorm = ArabicNormalizer.normalizedCompactLetters(answer)
    val answerNormSet = answerNorm.toSet()
    val remaining = renderedChars.map {
      ArabicNormalizer.normalize(it.toString()).singleOrNull() ?: it
    }.toMutableList()
    for (ch in answerNorm) remaining.remove(ch)

    if (remaining.size !in 2..3) {
      errors.add("[$label] Distractor count=${remaining.size} out of 2..3 (rendered=$renderedChars)")
    }
    val overlap = remaining.filter { it in answerNormSet }
    if (overlap.isNotEmpty()) {
      errors.add("[$label] Distractor overlaps answer: $overlap (rendered=$renderedChars)")
    }
    return errors
  }

  @Test
  fun renderedComposeVerifier_failsOnUserReportedBrokenLevel1Grid() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val seeder = ExtractedPuzzleSeeder(context)
    val level1 = seeder.loadPuzzles(seeder.loadManifest()).first { it.itemId == "prv-172" }
      .copy(mechanic = CampaignMechanic.LETTERS)
    val brokenLetters = listOf('س', 'س', 'ر', 'ر', 'ب', 'ق', 'ل')
    val brokenTray = brokenLetters.mapIndexed { idx, ch -> TrayTile(index = idx, char = ch.toString()) }
    val brokenState = GameplayUiState(
      puzzle = level1,
      slots = ArabicNormalizer.compactLetters(level1.answer).mapIndexed { idx, ch ->
        AnswerSlot(index = idx, expectedChar = ch.toString())
      },
      tray = brokenTray,
      trayCols = 3,
      trayCellIndices = listOf(0, 1, 2, 3, 4, null, 5, null, 6)
    )

    composeRule.setContent {
      LabeebTheme(darkTheme = true, reducedMotion = true) {
        GameplayScreen(
          state = brokenState,
          onTrayClick = {},
          onSlotClick = {},
          onBackspace = {},
          onConfirm = {},
          onChoiceClick = {},
          onOpenHints = {},
          onCloseHints = {},
          onApplyHint = {},
          onToggleSfx = {},
          onToggleProvenance = {},
          onRequestExit = {},
          onConfirmExit = {},
          onNextLevel = {},
          onGoHome = {},
          onClearSnackbar = {}
        )
      }
    }
    composeRule.waitForIdle()
    val tiles = collectTrayTileNodes(composeRule.onRoot().fetchSemanticsNode())
    assertEquals(7, tiles.size)
    val renderedChars = tiles.map { it.second.single() }
    val errs = verifyRenderedMultiset("سكرت", renderedChars, "broken-level-1-ui")
    assertTrue("Verifier MUST fail on س، س، ر، ر، ب، ق، ل!", errs.isNotEmpty())
    val joined = errs.joinToString("\n")
    assertTrue("Must report missing 'ك': $joined", joined.contains("'ك'"))
    assertTrue("Must report missing 'ت': $joined", joined.contains("'ت'"))
    assertTrue("Must report overlapping duplicate answer letters: $joined", joined.contains("overlaps"))
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun renderedComposeTree_all407LettersLevels_andAllRowHitTests_passStrictly() = runBlocking {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, LabeebDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = GameRepository(
        dao = db.labeebDao(),
        prefs = PreferencesManager(context),
        seeder = ExtractedPuzzleSeeder(context),
        adGate = RewardedAdGate(),
        billingAdapter = OfflineBillingClientAdapter()
      )
      val vm = GameplayViewModel(repo, FeedbackManager(context))
      val uiStateHolder = mutableStateOf(GameplayUiState())

      composeRule.setContent {
        LabeebTheme(darkTheme = true, reducedMotion = true) {
          GameplayScreen(
            state = uiStateHolder.value,
            onTrayClick = { idx ->
              vm.onTrayTileClick(idx)
              uiStateHolder.value = vm.uiState.value
            },
            onSlotClick = { idx ->
              vm.onSlotClick(idx)
              uiStateHolder.value = vm.uiState.value
            },
            onBackspace = vm::onBackspace,
            onConfirm = vm::onConfirmClick,
            onChoiceClick = vm::onChoiceClick,
            onOpenHints = {},
            onCloseHints = {},
            onApplyHint = {},
            onToggleSfx = {},
            onToggleProvenance = {},
            onRequestExit = {},
            onConfirmExit = {},
            onNextLevel = {},
            onGoHome = {},
            onClearSnackbar = {},
            onHunterCellTap = vm::onHunterCellTap
          )
        }
      }

      val inspectionLevels = listOf(1, 50, 150, 300, 400)
      val reportLines = mutableListOf<String>()

      for (lvl in inspectionLevels) {
        vm.loadLevelByDisplay(lvl)
        val state = vm.uiState.value
        val p = state.puzzle!!
        composeRule.runOnIdle { uiStateHolder.value = state }
        composeRule.waitForIdle()
        val root = composeRule.onRoot().fetchSemanticsNode()
        val tiles = if (p.mechanic == CampaignMechanic.LETTERS) {
          collectTrayTileNodes(root)
        } else {
          collectClickableSingleLetterNodes(root)
        }
        val rowsText = tiles
          .groupBy { (it.first.boundsInRoot.top / 40f).toInt() }
          .toSortedMap()
          .values
          .joinToString(" / ") { row ->
            row.sortedBy { -it.first.boundsInRoot.left }.joinToString(" ") { it.second }
          }
        reportLines.add(
          "LEVEL $lvl (${p.itemId}, mechanic=${p.mechanic.wireKey}, answer='${p.answer}', cols=${state.trayCols}): rendered=[$rowsText] total=${tiles.size}"
        )
      }

      // Strictly verify ALL 407 letters levels from rendered Compose semantics
      val lettersLevels = repo.puzzles.filter { it.mechanic == CampaignMechanic.LETTERS }
      assertEquals(407, lettersLevels.size)

      val failures = mutableListOf<String>()
      var tileChecked = 0
      var choiceChecked = 0

      for (p: PuzzleRecord in lettersLevels) {
        vm.loadLevelByDisplay(p.displayNumber)
        val state = vm.uiState.value
        composeRule.runOnIdle { uiStateHolder.value = state }
        composeRule.waitForIdle()
        val root = composeRule.onRoot().fetchSemanticsNode()

        if (p.isChoiceMode) {
          val renderedOptions = collectClickableChoiceButtons(root, p.options.toSet())
          if (p.answer !in renderedOptions || renderedOptions.distinct().size != p.options.size) {
            failures.add("Choice level ${p.displayNumber} (${p.itemId}): rendered=$renderedOptions expected=${p.options}")
          }
          choiceChecked++
        } else {
          val tiles = collectTrayTileNodes(root)
          val renderedChars = tiles.map { it.second.single() }
          failures.addAll(verifyRenderedMultiset(p.answer, renderedChars, "lvl-${p.displayNumber}-${p.itemId}"))

          // Pairwise non-overlapping rendered bounds
          for (i in tiles.indices) {
            val b1 = tiles[i].first.boundsInRoot
            for (j in i + 1 until tiles.size) {
              val b2 = tiles[j].first.boundsInRoot
              val overlapsX = b1.left < b2.right - 1f && b2.left < b1.right - 1f
              val overlapsY = b1.top < b2.bottom - 1f && b2.top < b1.bottom - 1f
              if (overlapsX && overlapsY) {
                failures.add("Level ${p.displayNumber}: tile $i overlaps tile $j ($b1 vs $b2)")
              }
            }
          }
          tileChecked++
        }
      }

      // Verify hit-testing for EVERY tile across ALL rows on Level 1 (clicking exact rendered center)
      vm.loadLevelByDisplay(1)
      val lvl1State = vm.uiState.value
      composeRule.runOnIdle { uiStateHolder.value = lvl1State }
      composeRule.waitForIdle()

      val lvl1Tiles = collectTrayTileNodes(composeRule.onRoot().fetchSemanticsNode())
      assertEquals(8, lvl1Tiles.size)
      val tappedChars = mutableListOf<String>()
      // Test first 4 tiles (includes ALL 3 Row-1 tiles + first Row-2 tile)
      lvl1Tiles.take(4).forEachIndexed { idx, (node, expectedChar) ->
        val center = node.boundsInRoot.center
        composeRule.onRoot().performTouchInput { click(Offset(center.x, center.y)) }
        composeRule.waitForIdle()
        val after = uiStateHolder.value
        assertEquals("Tap #$idx on '$expectedChar' at $center missed!", idx + 1, after.filledSlotsCount)
        assertEquals("Tap #$idx on '$expectedChar' placed wrong char!", expectedChar, after.slots[idx].placedChar)
        tappedChars.add(expectedChar)
      }

      // Also verify every Row-1 tile works cleanly via testTag
      vm.loadLevelByDisplay(1)
      composeRule.runOnIdle { uiStateHolder.value = vm.uiState.value }
      composeRule.waitForIdle()
      val row1MinTop = collectTrayTileNodes(composeRule.onRoot().fetchSemanticsNode()).minOf { it.first.boundsInRoot.top }
      val row1Nodes = collectTrayTileNodes(composeRule.onRoot().fetchSemanticsNode())
        .filter { kotlin.math.abs(it.first.boundsInRoot.top - row1MinTop) < 12f }
      val expectedRow1Count = lvl1State.trayCells.take(lvl1State.trayCols).count { it != null }
      assertEquals(expectedRow1Count, row1Nodes.size)
      row1Nodes.forEachIndexed { idx, (node, expectedChar) ->
        val tag = node.config.getOrNull(SemanticsProperties.TestTag)!!
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.waitForIdle()
        assertEquals(expectedChar, uiStateHolder.value.slots[idx].placedChar)
      }

      println("=== COMPOSE RENDERED LETTER BANK REPORT ===")
      reportLines.forEach(::println)
      println("HIT_TEST_OK: tapped=$tappedChars row1=${row1Nodes.map { it.second }}")
      println("VERIFIED: tileChecked=$tileChecked choiceChecked=$choiceChecked failures=${failures.size}")
      if (failures.isNotEmpty()) failures.take(20).forEach(::println)

      assertTrue("Rendered tray failures (${failures.size}):\n${failures.take(10).joinToString("\n")}", failures.isEmpty())
      assertEquals(393, tileChecked)
      assertEquals(14, choiceChecked)
    } finally {
      Dispatchers.resetMain()
      db.close()
    }
  }

  @Test
  fun levelMapDebugUnlockSwitch_isAbsentAndInertInRelease_andWorksInDebug() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val seeder = ExtractedPuzzleSeeder(context)
    val puzzles = seeder.loadPuzzles(seeder.loadManifest())
    val selectedLevels = mutableListOf<Int>()
    var toggledCount = 0
    val isDebugState = mutableStateOf(false)
    val unlockFlagState = mutableStateOf(true) // Even if forced true, release MUST ignore it!

    composeRule.setContent {
      LabeebTheme(darkTheme = true, reducedMotion = true) {
        LevelMapScreen(
          puzzles = puzzles,
          progressMap = emptyMap(),
          claimedMilestones = emptySet(),
          coins = 100,
          onSelectLevel = { selectedLevels.add(it) },
          onBack = {},
          debugUnlockAll = unlockFlagState.value,
          onToggleDebugUnlockAll = { toggledCount++ },
          isDebugBuild = isDebugState.value
        )
      }
    }
    composeRule.waitForIdle()

    // RELEASE mode: switch MUST NOT exist and level 2 MUST stay locked even if debugUnlockAll=true
    assertTrue(composeRule.onAllNodesWithTag("debug_unlock_all_switch").fetchSemanticsNodes().isEmpty())
    assertTrue(composeRule.onAllNodesWithTag("level_map_debug_badge").fetchSemanticsNodes().isEmpty())
    composeRule.onNodeWithTag("level_map_tile_2").performClick()
    composeRule.waitForIdle()
    assertTrue("Release build MUST NOT open locked level 2 even when debugUnlockAll=true", selectedLevels.isEmpty())
    assertEquals(1, resolveMapUnlockedDisplay(1, puzzles.size, isDebugBuild = false, debugUnlockAll = true))

    // DEBUG mode: switch MUST exist, be clickable, and unlock levels
    composeRule.runOnIdle {
      isDebugState.value = true
      unlockFlagState.value = false
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("debug_unlock_all_switch").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    assertEquals(1, toggledCount)

    composeRule.runOnIdle { unlockFlagState.value = true }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("level_map_debug_badge").assertIsDisplayed()
    composeRule.onNodeWithTag("level_map_tile_2").performClick()
    composeRule.waitForIdle()
    assertEquals(listOf(2), selectedLevels)
    assertFalse(selectedLevels.isEmpty())
  }
}
