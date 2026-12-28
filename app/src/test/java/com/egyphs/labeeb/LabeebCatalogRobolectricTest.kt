package com.egyphs.labeeb

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.egyphs.labeeb.audio.FeedbackManager
import com.egyphs.labeeb.data.arabic.ArabicArcadeBanks
import com.egyphs.labeeb.data.arabic.ArabicNormalizer
import com.egyphs.labeeb.data.arabic.CampaignMechanicBuilder
import com.egyphs.labeeb.data.arabic.LetterTrayLayout
import com.egyphs.labeeb.data.arabic.RootFamily
import com.egyphs.labeeb.data.billing.OfflineBillingClientAdapter
import com.egyphs.labeeb.data.billing.RewardedAdGate
import com.egyphs.labeeb.data.local.LabeebDatabase
import com.egyphs.labeeb.data.local.LevelProgressEntity
import com.egyphs.labeeb.data.local.PreferencesManager
import com.egyphs.labeeb.data.model.CampaignMechanic
import com.egyphs.labeeb.data.model.LevelType
import com.egyphs.labeeb.data.repository.CatalogValidator
import com.egyphs.labeeb.data.repository.ExtractedPuzzleSeeder
import com.egyphs.labeeb.data.repository.GameRepository
import com.egyphs.labeeb.ui.screens.GameplayViewModel
import com.egyphs.labeeb.ui.screens.computeMaxUnlockedDisplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LabeebCatalogRobolectricTest {

  @Test
  fun appName_matchesArabicPlayListing() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("لبيب: ألغاز وأمثال", context.getString(R.string.app_name))
  }

  @Test
  fun catalogV4_loadsAll585FiveMechanicLevelsAndPassesStrictValidator() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val seeder = ExtractedPuzzleSeeder(context)

    val libraryText = context.assets.open("library_v3.json").bufferedReader().use { it.readText() }
    val campaignText = context.assets.open("campaign_v4.json").bufferedReader().use { it.readText() }
    val legacyText = context.assets.open("labeeb_puzzles_and_answers.json").bufferedReader().use { it.readText() }
    val tashkeelText = context.assets.open("tashkeel_final.json").bufferedReader().use { it.readText() }
    val rawResult = CatalogValidator.requireValid(libraryText, campaignText, legacyText, tashkeelText)

    assertEquals(585, rawResult.totalLevels)
    assertEquals(407, rawResult.countsByMechanic["letters"])
    assertEquals(70, rawResult.countsByMechanic["hunter"])
    assertEquals(70, rawResult.countsByMechanic["rain"])
    assertEquals(25, rawResult.countsByMechanic["caravan"])
    assertEquals(13, rawResult.countsByMechanic["snake"])

    // library_v3.json stays untouched at 737 items
    val libJson = org.json.JSONObject(libraryText)
    assertEquals(737, libJson.getJSONArray("items").length())

    val manifest = seeder.loadManifest()
    assertEquals(585, manifest.totalLevels)
    assertEquals(585, manifest.extractedCount)

    val puzzles = seeder.loadPuzzles(manifest)
    assertEquals(585, puzzles.size)
    assertEquals(emptyList<String>(), CatalogValidator.validatePuzzles(puzzles, manifest.totalLevels))

    // Exact teaching levels for all 5 mechanics in v4 (after reordering levels 1..10)
    val teachingMap = puzzles.filter { it.isTeachingLevel }.associate { it.mechanic to it.displayNumber }
    assertEquals(
      mapOf(
        CampaignMechanic.LETTERS to 1,
        CampaignMechanic.CARAVAN to 11,
        CampaignMechanic.HUNTER to 12,
        CampaignMechanic.RAIN to 13,
        CampaignMechanic.SNAKE to 24
      ),
      teachingMap
    )

    // Exact owner-approved ordering for levels 1..10 (all LETTERS)
    val expectedFirst10 = listOf(
      "prv-001", "prv-002", "prv-006", "prv-007", "prv-011",
      "prv-013", "prv-018", "prv-029", "prv-038", "prv-045"
    )
    assertEquals(expectedFirst10, puzzles.take(10).map { it.itemId })
    assertTrue(puzzles.take(10).all { it.mechanic == CampaignMechanic.LETTERS })

    // Relaxed opening levels 1..5 have no timer pressure
    assertTrue(puzzles.take(5).all { it.isRelaxedLevel && it.mechanic == CampaignMechanic.LETTERS })

    // Verify 0 arithmetic prompts, non-adjacent hunter/letters, 6-option non-overlapping rain, unique caravan sentences
    val arabicDigits = Regex("[\\u0660-\\u0669]")
    var prevRainNormSet = emptySet<String>()
    val seenCaravanSentences = mutableSetOf<String>()
    puzzles.forEachIndexed { idx, puzzle ->
      assertEquals(idx + 1, puzzle.displayNumber)
      assertTrue("Empty prompt on level ${puzzle.displayNumber}", puzzle.promptText.isNotBlank())
      assertTrue("Empty answer on level ${puzzle.displayNumber}", puzzle.answer.isNotBlank())
      assertFalse("Arithmetic item leaked into level ${puzzle.displayNumber}", arabicDigits.containsMatchIn(puzzle.promptText))
      assertTrue("Out-of-range difficulty on level ${puzzle.displayNumber}", puzzle.difficulty in 0.0..10.0)

      when (puzzle.mechanic) {
        CampaignMechanic.LETTERS -> {
          if (puzzle.type == LevelType.LOGIC) {
            assertTrue("Logic item ${puzzle.itemId} must be choice mode", puzzle.isChoiceMode)
            assertTrue(puzzle.answer in puzzle.options)
            assertEquals(puzzle.options.distinct().size, puzzle.options.size)
          } else {
            assertFalse("${puzzle.type} item ${puzzle.itemId} must use letter tiles", puzzle.isChoiceMode)
            val exactAnswer = ArabicNormalizer.compactLetters(puzzle.answer)
            val normAnswer = ArabicNormalizer.normalizedCompactLetters(puzzle.answer)
            val normLetters = ArabicNormalizer.normalizedCompactLetters(puzzle.letters)
            assertTrue(exactAnswer.isNotEmpty())
            assertTrue(
              "Distractors for ${puzzle.itemId} out of bounds (got ${normLetters.size - normAnswer.size})",
              (normLetters.size - normAnswer.size) in 0..3
            )
            val cols = puzzle.trayCols
            assertTrue("Invalid trayCols=$cols on ${puzzle.itemId}", cols > 0)
            val rows = puzzle.trayLayoutCells.size / cols
            val layout = LetterTrayLayout(cols = cols, rows = rows, cells = puzzle.trayLayoutCells)
            assertNull(
              layout.verifySolvableAndNonAdjacent(puzzle.answer, "level-${puzzle.displayNumber}-${puzzle.itemId}")
            )
          }
        }
        CampaignMechanic.RAIN -> {
          assertFalse(puzzle.isChoiceMode)
          assertEquals(6, puzzle.rainOptions.size)
          val normOpts = puzzle.rainOptions.map { ArabicNormalizer.normalize(it) }.toSet()
          assertEquals(6, normOpts.size)
          assertTrue(ArabicNormalizer.normalize(puzzle.answer) in normOpts)
          val overlap = normOpts.intersect(prevRainNormSet)
          assertTrue("Rain level ${puzzle.displayNumber} overlaps previous board: $overlap", overlap.isEmpty())
          prevRainNormSet = normOpts
        }
        CampaignMechanic.HUNTER -> {
          assertFalse(puzzle.isChoiceMode)
          assertTrue(
            "Hunter level ${puzzle.displayNumber} must be non-adjacent",
            CampaignMechanicBuilder.isHunterGridNonAdjacent(puzzle.answer, puzzle.hunterGrid)
          )
        }
        CampaignMechanic.CARAVAN -> {
          val ch = puzzle.tashkeelChallenge
          assertNotNull(ch)
          assertNull(ArabicNormalizer.validateTashkeelChallenge(ch!!, "caravan-${puzzle.displayNumber}"))
          assertTrue("Duplicate caravan sentence at level ${puzzle.displayNumber}", seenCaravanSentences.add(ch.sentence.trim()))
        }
        CampaignMechanic.SNAKE -> {
          val rf = puzzle.rootFamily
          assertNotNull(rf)
          assertTrue(rf!!.derivedWords.size >= 4)
        }
      }
    }
    assertEquals(25, seenCaravanSentences.size)

    // Verify zero raw clue images in app assets/
    val rawImages = (context.assets.list("").orEmpty().toList() +
      context.assets.list("clues").orEmpty().map { "clues/$it" })
      .filterNot { it.startsWith("images/") || it.startsWith("webkit/") }
      .filter {
        it.endsWith(".jpg", ignoreCase = true) ||
          it.endsWith(".jpeg", ignoreCase = true) ||
          it.endsWith(".png", ignoreCase = true)
      }
    assertTrue("Raw clue images found in assets/: $rawImages", rawImages.isEmpty())
  }

  @Test
  fun catalogValidator_failsLoudlyAndPrintsOffendingIds() {
    val badLibrary = """
      {
        "schema": "labeeb-v3",
        "items": [
          {
            "id": "bad_item_999",
            "type": "synonym",
            "category": "مرادف",
            "prompt": "معنى الشجاعة",
            "answer": "باسل",
            "letters": "باسXYZ"
          }
        ]
      }
    """.trimIndent()
    val badCampaign = """
      {
        "schema": "labeeb-campaign-v3",
        "count": 1,
        "levels": [[1, "missing_item_123", 0.5, "letters"]]
      }
    """.trimIndent()

    val res = CatalogValidator.validateRawJson(badLibrary, badCampaign)
    assertFalse(res.isValid)
    val summary = res.errors.joinToString("\n")
    assertTrue(summary.contains("bad_item_999"))
    assertTrue(summary.contains("missing_item_123"))

    try {
      CatalogValidator.requireValid(badLibrary, badCampaign)
      fail("Expected requireValid to throw IllegalStateException on invalid catalog")
    } catch (expected: IllegalStateException) {
      assertTrue(expected.message.orEmpty().contains("bad_item_999"))
    }
  }

  @Test
  fun arcadeLibraryAndRootGrids_provideValidContentForFourActiveModes() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val seeder = ExtractedPuzzleSeeder(context)

    val library = seeder.loadArcadeLibrary()
    val validProverbs = library.proverbRain.filter { it.isValid }
    val distractorProverbs = library.proverbRain.filterNot { it.isValid }
    assertEquals(172, validProverbs.size)
    assertEquals(172, distractorProverbs.size)
    assertEquals(344, library.proverbRain.size)
    assertTrue(library.proverbRain.all { it.register == "فصحى" && it.templateKey.isNotBlank() })

    val allRainNorms = library.proverbRain.map { ArabicNormalizer.normalize(it.text) }
    assertEquals("Expected zero duplicate normalized proverbs", allRainNorms.size, allRainNorms.toSet().size)
    val validRainNorms = validProverbs.map { ArabicNormalizer.normalize(it.text) }.toSet()
    distractorProverbs.forEach { d ->
      val dNorm = ArabicNormalizer.normalize(d.text)
      assertFalse("Distractor '${d.text}' collided with a valid proverb", dNorm in validRainNorms)
    }

    val round = com.egyphs.labeeb.data.model.buildNonRepeatingProverbRainRound(
      items = library.proverbRain,
      normalize = ArabicNormalizer::normalize,
      rng = kotlin.random.Random(42)
    )
    assertEquals(344, round.size)
    assertEquals(344, round.map { ArabicNormalizer.normalize(it.text) }.toSet().size)
    for (i in 1 until round.size) {
      assertTrue(
        "Consecutive items share templateKey at $i: '${round[i - 1].text}' / '${round[i].text}'",
        round[i].templateKey != round[i - 1].templateKey
      )
    }

    assertTrue(library.rootFamilies.size >= 12)
    assertTrue(library.rootFamilies.all { it.derivedWords.size >= 4 && it.decoys.isNotEmpty() })
    assertEquals(25, library.tashkeelChallenges.size)
    library.tashkeelChallenges.forEachIndexed { idx, ch ->
      assertNull("Tashkeel #$idx failed validation", ArabicNormalizer.validateTashkeelChallenge(ch, "arcade-tashkeel-$idx"))
    }

    assertTrue(ArabicArcadeBanks.ROOT_GRID_PUZZLES.size >= 4)
    ArabicArcadeBanks.ROOT_GRID_PUZZLES.forEach { grid ->
      assertEquals(16, grid.gridLetters.size)
      assertEquals(5, grid.targetRoots.size)
    }
  }

  @Test
  fun migration1To2To3_preservesAllPlayerDataAndMaps180PositionsNonDestructively() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "migration_test_labeeb_v3.db"
    context.deleteDatabase(dbName)

    val helperFactory = FrameworkSQLiteOpenHelperFactory()
    val v1Config = SupportSQLiteOpenHelper.Configuration.builder(context)
      .name(dbName)
      .callback(object : SupportSQLiteOpenHelper.Callback(1) {
        override fun onCreate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS level_progress (
              levelId INTEGER NOT NULL PRIMARY KEY,
              solved INTEGER NOT NULL,
              stars INTEGER NOT NULL,
              bestHintCount INTEGER NOT NULL,
              attempts INTEGER NOT NULL,
              solvedAt INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS daily_completions (
              dateKey TEXT NOT NULL PRIMARY KEY,
              levelId INTEGER NOT NULL,
              rewardEarned INTEGER NOT NULL,
              completedAt INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS milestone_claims (
              milestoneNumber INTEGER NOT NULL PRIMARY KEY,
              bonusCoins INTEGER NOT NULL,
              claimedAt INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS arcade_scores (
              modeId TEXT NOT NULL PRIMARY KEY,
              highScore INTEGER NOT NULL,
              bestStreak INTEGER NOT NULL,
              gamesPlayed INTEGER NOT NULL,
              lastPlayedAt INTEGER NOT NULL
            )
            """.trimIndent()
          )
          // Level 5 (v2 id == v2 display 5)
          db.execSQL("INSERT INTO level_progress (levelId, solved, stars, bestHintCount, attempts, solvedAt) VALUES (5, 1, 3, 0, 1, 123456)")
          // Level with v2 id = 32 -> v2 display = 50, id = 33 -> v2 display = 32
          db.execSQL("INSERT INTO level_progress (levelId, solved, stars, bestHintCount, attempts, solvedAt) VALUES (32, 1, 2, 1, 3, 223456)")
          db.execSQL("INSERT INTO level_progress (levelId, solved, stars, bestHintCount, attempts, solvedAt) VALUES (33, 1, 3, 0, 1, 323456)")

          db.execSQL("INSERT INTO daily_completions (dateKey, levelId, rewardEarned, completedAt) VALUES ('2026-12-25', 50, 30, 555000)")
          db.execSQL("INSERT INTO milestone_claims (milestoneNumber, bonusCoins, claimedAt) VALUES (10, 50, 666000)")
          db.execSQL("INSERT INTO arcade_scores (modeId, highScore, bestStreak, gamesPlayed, lastPlayedAt) VALUES ('proverb_rain', 420, 9, 4, 777000)")
          // Hidden mode scores MUST remain preserved in DB
          db.execSQL("INSERT INTO arcade_scores (modeId, highScore, bestStreak, gamesPlayed, lastPlayedAt) VALUES ('blended_train', 310, 6, 3, 888000)")
          db.execSQL("INSERT INTO arcade_scores (modeId, highScore, bestStreak, gamesPlayed, lastPlayedAt) VALUES ('letter_collapse', 250, 5, 2, 999000)")
        }

        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
      })
      .build()

    val openHelper = helperFactory.create(v1Config)
    val db = openHelper.writableDatabase
    LabeebDatabase.MIGRATION_1_2.migrate(db)
    db.execSQL("UPDATE level_progress SET inProgressJson = '{\"slots\":[\"ب\"]}' WHERE levelId = 32")

    // Apply v2 -> v3 non-destructive positional migration
    LabeebDatabase.MIGRATION_2_3.migrate(db)

    // Level 5 stayed at position 5
    db.query("SELECT levelId, solved, stars, attempts, solvedByLabeeb FROM level_progress WHERE levelId = 5").use { cursor ->
      assertTrue(cursor.moveToFirst())
      assertEquals(5, cursor.getInt(0))
      assertEquals(1, cursor.getInt(1))
      assertEquals(3, cursor.getInt(2))
      assertEquals(1, cursor.getInt(3))
      assertEquals(0, cursor.getInt(4))
    }

    // Old id=32 (which was v2 display 50) migrated accurately to position 50 with saved state
    db.query("SELECT levelId, solved, stars, attempts, solvedAt, inProgressJson FROM level_progress WHERE levelId = 50").use { cursor ->
      assertTrue(cursor.moveToFirst())
      assertEquals(50, cursor.getInt(0))
      assertEquals(1, cursor.getInt(1))
      assertEquals(2, cursor.getInt(2))
      assertEquals(3, cursor.getInt(3))
      assertEquals(223456L, cursor.getLong(4))
      assertEquals("{\"slots\":[\"ب\"]}", cursor.getString(5))
    }

    // Old id=33 (which was v2 display 32) migrated accurately to position 32 without colliding with old id=32
    db.query("SELECT levelId, solved, stars, solvedAt FROM level_progress WHERE levelId = 32").use { cursor ->
      assertTrue(cursor.moveToFirst())
      assertEquals(32, cursor.getInt(0))
      assertEquals(1, cursor.getInt(1))
      assertEquals(3, cursor.getInt(2))
      assertEquals(323456L, cursor.getLong(3))
    }

    // Daily completions mapped (50 -> 73)
    db.query("SELECT levelId, rewardEarned FROM daily_completions WHERE dateKey = '2026-12-25'").use { cursor ->
      assertTrue(cursor.moveToFirst())
      assertEquals(73, cursor.getInt(0))
      assertEquals(30, cursor.getInt(1))
    }

    // Milestone claim preserved
    db.query("SELECT bonusCoins FROM milestone_claims WHERE milestoneNumber = 10").use { cursor ->
      assertTrue(cursor.moveToFirst())
      assertEquals(50, cursor.getInt(0))
    }

    // All arcade scores preserved (including hidden modes)
    db.query("SELECT modeId, highScore FROM arcade_scores ORDER BY modeId ASC").use { cursor ->
      val scores = mutableMapOf<String, Int>()
      while (cursor.moveToNext()) {
        scores[cursor.getString(0)] = cursor.getInt(1)
      }
      assertEquals(3, scores.size)
      assertEquals(420, scores["proverb_rain"])
      assertEquals(310, scores["blended_train"])
      assertEquals(250, scores["letter_collapse"])
    }

    openHelper.close()
    context.deleteDatabase(dbName)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun recordLevelSolvedByLabeeb_doesNotCountAsSelfSolvedOrAwardStarsCoins() = runBlocking {
    // DataStore edit() resumes on Dispatchers.Main; runBlocking on Robolectric's main
    // thread deadlocks unless Main is backed by an UnconfinedTestDispatcher.
    // We use a local dispatcher to prevent interference with the global Main dispatcher.
    val testDispatcher = UnconfinedTestDispatcher()
    Dispatchers.setMain(testDispatcher)
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(
      context,
      LabeebDatabase::class.java
    ).allowMainThreadQueries().build()
    try {
      val prefs = PreferencesManager(context)
      val seeder = ExtractedPuzzleSeeder(context)
      val repo = GameRepository(
        dao = db.labeebDao(),
        prefs = prefs,
        seeder = seeder,
        adGate = RewardedAdGate(),
        billingAdapter = OfflineBillingClientAdapter()
      )

      val level2 = repo.getPuzzleByDisplay(2)!!
      val outcome = repo.recordLevelSolvedByLabeeb(level2)
      assertTrue(outcome.solvedByLabeeb)
      assertEquals(0, outcome.stars)
      assertEquals(0, outcome.baseCoins)
      assertEquals(0, outcome.xpEarned)

      val saved = db.labeebDao().getProgress(level2.id)!!
      assertFalse(saved.solved)
      assertTrue(saved.solvedByLabeeb)
      assertEquals(0, saved.stars)
    } finally {
      db.close()
      Dispatchers.resetMain()
    }
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun gameplayViewModel_choiceLevelsShowChoiceInstructionAndRequireConfirmButton() = runBlocking {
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
      val choiceDisplay = repo.puzzles.first { it.isChoiceMode }.displayNumber

      vm.loadLevelByDisplay(choiceDisplay)

      // UI Fix 1: Option levels show choice instruction instead of letter-slot instruction
      val loaded = vm.uiState.value
      val choicePuzzle = loaded.puzzle!!
      assertEquals("اختار الإجابة الصحيحة من الأربعة", loaded.bubbleMessage)
      assertFalse(loaded.bubbleMessage.orEmpty().contains("الحرف المناسب"))
      assertNull(loaded.selectedChoice)

      // UI Fix 2: Confirm with nothing selected prompts user without solving
      vm.onConfirmClick()
      assertNull(vm.uiState.value.winOutcome)
      assertNotNull(vm.uiState.value.snackbarMessage)

      // Tapping an option ONLY selects it without submitting
      val wrongOption = loaded.choiceOptions.first { it != choicePuzzle.answer }
      vm.onChoiceClick(wrongOption)
      assertEquals(wrongOption, vm.uiState.value.selectedChoice)
      assertEquals(0, vm.uiState.value.wrongShakeTick)
      assertNull(vm.uiState.value.winOutcome)

      // Confirming wrong choice marks it wrong
      vm.onConfirmClick()
      withTimeout(5_000L) { vm.uiState.first { it.wrongShakeTick == 1 } }
      assertEquals(wrongOption, vm.uiState.value.selectedWrongChoice)
      assertNull(vm.uiState.value.selectedChoice)

      // Selecting right option still waits for Confirm, then wins on Confirm
      vm.onChoiceClick(choicePuzzle.answer)
      assertEquals(choicePuzzle.answer, vm.uiState.value.selectedChoice)
      assertNull(vm.uiState.value.winOutcome)

      vm.onConfirmClick()
      val solvedState = withTimeout(5_000L) { vm.uiState.first { it.winOutcome != null } }
      assertFalse(solvedState.winOutcome!!.solvedByLabeeb)
    } finally {
      Dispatchers.resetMain()
      db.close()
    }
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun gameplayViewModel_allEmbeddedCampaignMechanicsSolveCleanly() = runBlocking {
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

      // 12 = HUNTER (non-adjacent)
      vm.loadLevelByDisplay(12)
      val hunterPuzzle = vm.uiState.value.puzzle!!
      assertEquals(CampaignMechanic.HUNTER, hunterPuzzle.mechanic)
      assertTrue(hunterPuzzle.isTeachingLevel)
      val hunterPath = CampaignMechanicBuilder.findNonAdjacentPath(hunterPuzzle.answer, hunterPuzzle.hunterGrid)
      assertTrue(hunterPath.isNotEmpty())
      hunterPath.forEach { cell -> vm.onHunterCellTap(cell) }
      withTimeout(5_000L) { vm.uiState.first { it.winOutcome != null } }

      // 13 = RAIN
      vm.loadLevelByDisplay(13)
      val rainPuzzle = vm.uiState.value.puzzle!!
      assertEquals(CampaignMechanic.RAIN, rainPuzzle.mechanic)
      assertTrue(rainPuzzle.isTeachingLevel)
      vm.onRainWordTapped(rainPuzzle.answer)
      withTimeout(5_000L) { vm.uiState.first { it.winOutcome != null } }

      // 11 = CARAVAN
      vm.loadLevelByDisplay(11)
      val caravanPuzzle = vm.uiState.value.puzzle!!
      assertEquals(CampaignMechanic.CARAVAN, caravanPuzzle.mechanic)
      assertTrue(caravanPuzzle.isTeachingLevel)
      vm.onCaravanPick(caravanPuzzle.tashkeelChallenge!!.vocalizedAnswer)
      withTimeout(5_000L) { vm.uiState.first { it.winOutcome != null } }

      // 24 = SNAKE
      vm.loadLevelByDisplay(24)
      val snakePuzzle = vm.uiState.value.puzzle!!
      assertEquals(CampaignMechanic.SNAKE, snakePuzzle.mechanic)
      assertTrue(snakePuzzle.isTeachingLevel)
      snakePuzzle.rootFamily!!.derivedWords.forEach { w -> vm.onSnakeWordTap(w) }
      withTimeout(5_000L) { vm.uiState.first { it.winOutcome != null } }
      Unit
    } finally {
      Dispatchers.resetMain()
      db.close()
    }
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun levelMap_tracks585LevelsUnlocksStarsAndOpensExactMechanic() = runBlocking {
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
      val puzzles = repo.puzzles
      assertEquals(585, puzzles.size)

      // Fresh player starts at level 1 unlocked
      assertEquals(1, computeMaxUnlockedDisplay(puzzles, emptyMap()))

      // Solving level 1 (player) + level 23 (Labeeb) unlocks up to level 24
      val progressMap = mapOf(
        puzzles[0].id to LevelProgressEntity(levelId = puzzles[0].id, solved = true, stars = 3),
        puzzles[22].id to LevelProgressEntity(levelId = puzzles[22].id, solved = false, solvedByLabeeb = true, stars = 0)
      )
      assertEquals(24, computeMaxUnlockedDisplay(puzzles, progressMap))

      // Opening representative unlocked levels launches each level in its exact campaign mechanic
      val vm = GameplayViewModel(repo, FeedbackManager(context))
      val expectedByDisplay = mapOf(
        1 to CampaignMechanic.LETTERS,
        11 to CampaignMechanic.CARAVAN,
        12 to CampaignMechanic.HUNTER,
        13 to CampaignMechanic.RAIN,
        24 to CampaignMechanic.SNAKE
      )
      expectedByDisplay.forEach { (display, expectedMechanic) ->
        vm.loadLevelByDisplay(display)
        val loaded = withTimeout(5_000L) { vm.uiState.first { it.puzzle?.displayNumber == display } }
        assertEquals(expectedMechanic, loaded.puzzle!!.mechanic)
      }
      Unit
    } finally {
      Dispatchers.resetMain()
      db.close()
    }
  }

  @Test
  fun rootSnake_all13CampaignLevelsAndArcadeFamiliesMatchRootsAndFailOnMismatch() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val seeder = ExtractedPuzzleSeeder(context)
    val manifest = seeder.loadManifest()
    val puzzles = seeder.loadPuzzles(manifest)

    val snakeLevels = puzzles.filter { it.mechanic == CampaignMechanic.SNAKE }
    assertEquals(13, snakeLevels.size)

    // Level 24 specifically must display root ك-ت-ب matching كاتب/مكتب/كتاب/مكتبة
    val level24 = snakeLevels.first { it.displayNumber == 24 }
    val f24 = level24.rootFamily!!
    assertEquals(listOf("ك", "ت", "ب"), f24.letters)
    assertTrue(f24.derivedWords.containsAll(listOf("كاتب", "مكتب", "كتاب", "مكتبة")))
    assertNull(ArabicNormalizer.validateRootFamily(f24, "level-24"))

    // Every Snake campaign level and every fallback arcade root family must strictly validate
    snakeLevels.forEach { puzzle ->
      val family = puzzle.rootFamily!!
      assertNull(ArabicNormalizer.validateRootFamily(family, "snake-display-${puzzle.displayNumber}"))
    }
    ArabicArcadeBanks.ROOT_FAMILIES.forEach { family ->
      assertNull(ArabicNormalizer.validateRootFamily(family, "arcade-${family.root}"))
    }

    // Mismatched root vs derived word OR decoy matching root must fail loudly
    val badDerivedFamily = RootFamily(
      root = "ل-ع-ب",
      letters = listOf("ل", "ع", "ب"),
      derivedWords = listOf("كاتب", "مكتب", "كتاب"),
      decoys = listOf("مسجد", "قمر")
    )
    val errDerived = ArabicNormalizer.validateRootFamily(badDerivedFamily, "bad-derived")
    assertNotNull(errDerived)
    assertTrue(errDerived!!.contains("derivedWords"))

    val badDecoyFamily = RootFamily(
      root = "ل-ع-ب",
      letters = listOf("ل", "ع", "ب"),
      derivedWords = listOf("لاعب", "ملعب", "لعب"),
      decoys = listOf("ملعوب", "قمر")
    )
    val errDecoy = ArabicNormalizer.validateRootFamily(badDecoyFamily, "bad-decoy")
    assertNotNull(errDecoy)
    assertTrue(errDecoy!!.contains("decoy"))
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun gameplayViewModel_rainCaravanSnakeWrongAndPartialTapsEmitToastAndRetainAllDerivedWords() = runBlocking {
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

      // Rain Level 13 wrong tap emits toast
      vm.loadLevelByDisplay(13)
      val rainPuzzle = vm.uiState.value.puzzle!!
      val wrongRain = rainPuzzle.rainOptions.first {
        ArabicNormalizer.normalize(it) != ArabicNormalizer.normalize(rainPuzzle.answer)
      }
      vm.onRainWordTapped(wrongRain)
      val afterRainWrong = vm.uiState.value
      assertNotNull(afterRainWrong.snackbarMessage)
      assertTrue(afterRainWrong.toastId > 0)
      assertEquals(1, afterRainWrong.wrongShakeTick)

      // Caravan Level 11 wrong pick emits toast + marks wrong vocalized form
      vm.loadLevelByDisplay(11)
      val caravanPuzzle = vm.uiState.value.puzzle!!
      vm.onCaravanPick(caravanPuzzle.tashkeelChallenge!!.decoyVocalized)
      val afterCaravanWrong = vm.uiState.value
      assertNotNull(afterCaravanWrong.snackbarMessage)
      assertTrue(afterCaravanWrong.toastId > 0)
      assertEquals(caravanPuzzle.tashkeelChallenge.decoyVocalized, afterCaravanWrong.caravanWrongVocalized)

      // Snake Level 24 keeps ALL derivedWords in snakeGridWords and emits toasts on wrong + partial right tap
      vm.loadLevelByDisplay(24)
      val snakeState = vm.uiState.value
      val snakeFamily = snakeState.puzzle!!.rootFamily!!
      assertTrue(snakeState.snakeGridWords.containsAll(snakeFamily.derivedWords))

      val wrongDecoy = snakeState.snakeGridWords.first { it !in snakeFamily.derivedWords }
      vm.onSnakeWordTap(wrongDecoy)
      val afterSnakeWrong = vm.uiState.value
      assertNotNull(afterSnakeWrong.snackbarMessage)
      assertEquals(wrongDecoy, afterSnakeWrong.snakeWrongWord)

      val firstDerived = snakeFamily.derivedWords.first()
      vm.onSnakeWordTap(firstDerived)
      val afterSnakePartial = vm.uiState.value
      assertTrue(firstDerived in afterSnakePartial.snakeCollectedWords)
      assertNotNull(afterSnakePartial.snackbarMessage)
      assertTrue(afterSnakePartial.snackbarMessage!!.contains(firstDerived))
      Unit
    } finally {
      Dispatchers.resetMain()
      db.close()
    }
  }

  @Test
  fun level1_brokenGridWithLamInsteadOfKafAndAdjacentSK_failStrictVerifier() {
    // 1. Old broken Level 1 grid reported by user: س ل ر ت / ق ب ز ('ك' replaced by 'ل')
    val brokenLamGrid = LetterTrayLayout(
      cols = 4,
      rows = 2,
      cells = listOf('س', 'ل', 'ر', 'ت', 'ق', 'ب', 'ز', null)
    )
    val lamErr = brokenLamGrid.verifySolvableAndNonAdjacent("سكرت", "broken-level-1-lam")
    assertNotNull("Verifier MUST fail when 'ك' is replaced by 'ل'", lamErr)
    assertTrue("Error must name missing 'ك': $lamErr", lamErr!!.contains("ك"))

    // 2. Valid letters but 'س' and 'ك' horizontally adjacent
    val adjHoriz = LetterTrayLayout(
      cols = 4,
      rows = 2,
      cells = listOf('س', 'ك', 'ق', 'ر', 'ب', 'ز', null, 'ت')
    )
    assertNotNull(
      "Verifier MUST fail when 'س' and 'ك' touch horizontally",
      adjHoriz.verifySolvableAndNonAdjacent("سكرت", "adj-horiz")
    )

    // 3. Valid letters but 'س' and 'ك' vertically adjacent
    val adjVert = LetterTrayLayout(
      cols = 3,
      rows = 3,
      cells = listOf(
        'س', 'ق', 'ر',
        'ك', 'ب', 'ز',
        null, null, 'ت'
      )
    )
    assertNotNull(
      "Verifier MUST fail when 'س' and 'ك' touch vertically",
      adjVert.verifySolvableAndNonAdjacent("سكرت", "adj-vert")
    )

    // 4. Valid letters but 'س' and 'ك' diagonally adjacent
    val adjDiag = LetterTrayLayout(
      cols = 3,
      rows = 3,
      cells = listOf(
        'س', 'ق', 'ر',
        'ب', 'ك', 'ز',
        'ت', null, null
      )
    )
    assertNotNull(
      "Verifier MUST fail when 'س' and 'ك' touch diagonally",
      adjDiag.verifySolvableAndNonAdjacent("سكرت", "adj-diag")
    )

    // 5. Too many distractors (4 > 3)
    val tooManyDistractors = LetterTrayLayout(
      cols = 3,
      rows = 3,
      cells = listOf(
        'س', 'ق', 'ك',
        'ب', 'ز', 'م',
        'ر', 'و', 'ت'
      )
    )
    assertNotNull(
      "Verifier MUST fail when distractors > 3",
      tooManyDistractors.verifySolvableAndNonAdjacent("سكرت", "too-many-distractors")
    )

    // 6. Distractor overlaps answer letter ('س')
    val overlappingDistractor = LetterTrayLayout(
      cols = 3,
      rows = 3,
      cells = listOf(
        'س', 'ق', 'ك',
        'ب', 'س', 'ز',
        'ر', null, 'ت'
      )
    )
    assertNotNull(
      "Verifier MUST fail when a distractor duplicates an answer letter",
      overlappingDistractor.verifySolvableAndNonAdjacent("سكرت", "overlap-distractor")
    )

    // 7. Shape substitution ('ة' replaced with 'ه')
    val shapeSub = LetterTrayLayout(
      cols = 3,
      rows = 3,
      cells = listOf(
        'ق', 'ب', 'ل',
        'ز', 'م', 'د',
        'ه', null, 'ن'
      )
    )
    assertNotNull(
      "Verifier MUST fail when 'ة' is substituted with 'ه'",
      shapeSub.verifySolvableAndNonAdjacent("قلة", "shape-sub")
    )
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun all407LettersLevels_actualRenderedTrayCellsAreExactSolvableAndPairwiseNonAdjacent() = runBlocking {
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
      val lettersLevels = repo.puzzles.filter { it.mechanic == CampaignMechanic.LETTERS }
      assertEquals(407, lettersLevels.size)

      var tileLevelsVerified = 0
      var choiceLevelsVerified = 0

      for (p in lettersLevels) {
        vm.loadLevelByDisplay(p.displayNumber)
        val state = withTimeout(5_000L) { vm.uiState.first { it.puzzle?.displayNumber == p.displayNumber } }

        if (p.isChoiceMode) {
          assertTrue("Logic level ${p.displayNumber} (${p.itemId}) missing answer in choiceOptions", p.answer in state.choiceOptions)
          assertEquals("Duplicate options on level ${p.displayNumber}", state.choiceOptions.distinct().size, state.choiceOptions.size)
          vm.onChoiceClick(p.answer)
          vm.onConfirmClick()
          withTimeout(5_000L) { vm.uiState.first { it.puzzle?.displayNumber == p.displayNumber && it.winOutcome != null } }
          choiceLevelsVerified++
        } else {
          val cols = state.trayCols
          val cells = state.trayCells.map { it?.char?.singleOrNull() }
          assertTrue("Level ${p.displayNumber} invalid trayCols=$cols", cols > 0)
          assertEquals("Level ${p.displayNumber} trayCells must fill rows*cols", 0, cells.size % cols)
          val layout = LetterTrayLayout(cols = cols, rows = cells.size / cols, cells = cells)

          // Verify exact original letters, 0..3 non-overlapping distractors, and pairwise Chebyshev >= 2
          val err = layout.verifySolvableAndNonAdjacent(p.answer, "lvl-${p.displayNumber}-${p.itemId}")
          assertNull("Rendered grid failed for level ${p.displayNumber}: $err", err)

          val distractorCount = cells.count { it != null } - ArabicNormalizer.compactLetters(p.answer).size
          assertTrue("Level ${p.displayNumber} distractorCount=$distractorCount must be in 2..3", distractorCount in 2..3)

          // Level 1 (prv-001 "الجار") explicit regression check: exact letters + 3 distractors
          if (p.displayNumber == 1) {
            assertEquals("prv-001", p.itemId)
            assertEquals("الجار", p.answer)
            val nonNullChars = cells.filterNotNull()
            assertEquals(8, nonNullChars.size)
            assertNull(layout.verifySolvableAndNonAdjacent("الجار", "level-1-prv-001"))
          }
          // Explicit prv-172 ("سكرت") regression check on LetterBankBuilder regardless of level order
          if (p.displayNumber == 1) {
            val sLayout = com.egyphs.labeeb.data.arabic.LetterBankBuilder.buildNonAdjacentTrayLayout(
              answer = "سكرت",
              rawLetters = "سكرتقبز",
              seed = 1
            )
            assertEquals(3, sLayout.cols)
            assertEquals(3, sLayout.rows)
            val sChars = sLayout.cells.filterNotNull()
            assertTrue("prv-172 layout must contain exact 'ك' (U+0643)", '\u0643' in sChars)
            assertFalse("prv-172 layout must NOT contain 'ل'", 'ل' in sChars)
            assertEquals("سكرت".toSet(), sChars.filter { it in "سكرت" }.toSet())
            assertEquals("قبز".toSet(), sChars.filterNot { it in "سكرت" }.toSet())
          }

          // Actually tap rendered tiles letter-by-letter to solve the level end-to-end
          val requiredNorm = ArabicNormalizer.normalizedCompactLetters(p.answer)
          val usedIndices = mutableSetOf<Int>()
          for (needed in requiredNorm) {
            val tile = state.trayCells.filterNotNull().firstOrNull { t ->
              t.index !in usedIndices &&
                (ArabicNormalizer.normalize(t.char).singleOrNull() ?: t.char.first()) == needed
            }
            assertNotNull("Level ${p.displayNumber} (${p.itemId}) could not find rendered tile for '$needed' in ${layout.lettersString}", tile)
            usedIndices.add(tile!!.index)
            vm.onTrayTileClick(tile.index)
          }
          vm.onConfirmClick()
          withTimeout(5_000L) { vm.uiState.first { it.puzzle?.displayNumber == p.displayNumber && it.winOutcome != null } }
          tileLevelsVerified++
        }
      }

      assertEquals(393, tileLevelsVerified)
      assertEquals(14, choiceLevelsVerified)
    } finally {
      Dispatchers.resetMain()
      db.close()
    }
  }
}
