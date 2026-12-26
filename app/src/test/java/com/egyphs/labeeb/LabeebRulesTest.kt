package com.egyphs.labeeb

import com.egyphs.labeeb.data.arabic.ArabicNormalizer
import com.egyphs.labeeb.data.arabic.CampaignMechanicBuilder
import com.egyphs.labeeb.data.arabic.JoinLetterRules
import com.egyphs.labeeb.data.arabic.LetterBankBuilder
import com.egyphs.labeeb.data.billing.AdEligibility
import com.egyphs.labeeb.data.billing.NoAdsEntitlementResolver
import com.egyphs.labeeb.data.billing.RewardedAdGate
import com.egyphs.labeeb.data.model.ArcadeModeId
import com.egyphs.labeeb.data.model.DifficultyTier
import com.egyphs.labeeb.data.model.HintTier
import com.egyphs.labeeb.data.model.LabeebMood
import com.egyphs.labeeb.data.model.PurchaseStatus
import com.egyphs.labeeb.data.model.RainArenaDefaults
import com.egyphs.labeeb.data.model.RainLanePosition
import com.egyphs.labeeb.data.model.RewardCurve
import com.egyphs.labeeb.data.model.ScholarRank
import com.egyphs.labeeb.data.model.UserPreferences
import com.egyphs.labeeb.data.model.buildInitialRainSeeds
import com.egyphs.labeeb.data.model.computeMinRainLaneGapNorm
import com.egyphs.labeeb.data.model.diwanChapters
import com.egyphs.labeeb.data.model.enforceRainLaneSeparation
import com.egyphs.labeeb.data.model.pickFreeRainLane
import com.egyphs.labeeb.data.model.pickUniqueRainWord
import com.egyphs.labeeb.data.repository.DailyPuzzlePicker
import com.egyphs.labeeb.ui.components.HarakaType
import com.egyphs.labeeb.ui.screens.AnswerSlot
import com.egyphs.labeeb.ui.screens.TrayTile
import com.egyphs.labeeb.ui.screens.applyWrongAnswerReset
import com.egyphs.labeeb.ui.screens.fastScrollTargetIndex
import com.egyphs.labeeb.ui.screens.resolveMapUnlockedDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabeebRulesTest {

  @Test
  fun normalize_foldsAlefYaaTaaMarbutaAndWawYaaHamzas() {
    assertEquals("احمد", ArabicNormalizer.normalize("أَحْمَدَ"))
    assertEquals("الي مدرسه", ArabicNormalizer.normalize("إلىٰ  مَدْرَسَة"))
    assertEquals("امل", ArabicNormalizer.normalize("آمـل"))
    assertEquals("مودب", ArabicNormalizer.normalize("مؤدب"))
    assertEquals("كييب", ArabicNormalizer.normalize("كئيب"))
    assertEquals("فوايد", ArabicNormalizer.normalize("فؤائد"))
    // Zero-width chars (ZWSP, ZWNJ, RLM, BOM) must not inflate slot counts (P0-2)
    assertEquals(listOf('ع', 'ر', 'ق', 'و', 'ب'), ArabicNormalizer.normalizedCompactLetters("عُـرْ\u200Bقُوب\u200F"))
  }

  @Test
  fun matchesWithHarakat_preservesTashkeelAndIgnoresTatweel() {
    assertTrue(ArabicNormalizer.matchesWithHarakat("عِلْم", "عِلْم"))
    assertTrue(ArabicNormalizer.matchesWithHarakat("عِـلْم", "عِلْم"))
    assertFalse(ArabicNormalizer.matchesWithHarakat("عَلَم", "عِلْم"))
    assertFalse(ArabicNormalizer.matchesWithHarakat("علم", "عِلْم"))
  }

  @Test
  fun splitIntoJoinedSegments_splitsAfterNonJoiningLetters() {
    assertEquals(listOf("كتا", "ب"), JoinLetterRules.splitIntoJoinedSegments("كتاب"))
    assertEquals(listOf("مد", "ر", "سة"), JoinLetterRules.splitIntoJoinedSegments("مدرسة"))
    assertEquals(listOf("و", "ر", "د"), JoinLetterRules.splitIntoJoinedSegments("ورد"))
    assertEquals(listOf("ذ", "ها", "ب"), JoinLetterRules.splitIntoJoinedSegments("ذهاب"))
    assertEquals(listOf("أ", "و", "ز", "ا", "ن"), JoinLetterRules.splitIntoJoinedSegments("أوزان"))
    assertTrue(JoinLetterRules.splitIntoJoinedSegments("   ").isEmpty())
  }

  @Test
  fun letterBankBuilder_handlesRepeatedLettersAndPreventsExcessDuplicates() {
    val alphabet = "ابتثجحخدذرزسشصضطظعغفقكلمنهوي"
    val tray = LetterBankBuilder.buildTray(answer = "سلسلة", alphabet = alphabet, targetSize = 12, seed = 42)
    assertNull(LetterBankBuilder.validate("سلسلة", tray))
    assertTrue(tray.count { it == 'س' } >= 2)
    assertTrue(tray.count { it == 'ل' } >= 2)
    val expected = ArabicNormalizer.normalizedCompactLetters("سلسلة").groupingBy { it }.eachCount()
    tray.groupingBy { it }.eachCount().forEach { (ch, count) ->
      assertTrue("Letter $ch repeated $count times", count <= (expected[ch] ?: 0) + 1)
    }
  }

  @Test
  fun wrongAnswerReset_freesAllNonLockedTrayTilesAndClearsSlots() {
    val slots = listOf(
      AnswerSlot(index = 0, expectedChar = "ع", placedChar = "ع", sourceTrayIndex = 0, isLockedByHint = true),
      AnswerSlot(index = 1, expectedChar = "ر", placedChar = "د", sourceTrayIndex = 1, isLockedByHint = false),
      AnswerSlot(index = 2, expectedChar = "ق", placedChar = "م", sourceTrayIndex = 2, isLockedByHint = false)
    )
    val tray = listOf(
      TrayTile(index = 0, char = "ع", isUsed = true),
      TrayTile(index = 1, char = "د", isUsed = true),
      TrayTile(index = 2, char = "م", isUsed = true),
      TrayTile(index = 3, char = "ر", isUsed = false)
    )
    val (nextSlots, nextTray) = applyWrongAnswerReset(slots, tray)
    assertEquals("ع", nextSlots[0].placedChar)
    assertNull(nextSlots[1].placedChar)
    assertNull(nextSlots[2].placedChar)
    assertTrue(nextTray[0].isUsed)
    assertFalse(nextTray[1].isUsed)
    assertFalse(nextTray[2].isUsed)
    assertFalse(nextTray[3].isUsed)
  }

  @Test
  fun retryMoodCopy_hasExactSpelledArabicText() {
    assertEquals("غلطت يا بطل، جرّب تاني!", LabeebMood.RETRY.bubbleAr)
  }

  @Test
  fun activeArcadeModes_hideBlendedTrainAndLetterCollapseFromUiOnly() {
    assertEquals(
      listOf(
        ArcadeModeId.PROVERB_RAIN,
        ArcadeModeId.ROOT_SNAKE,
        ArcadeModeId.TASHKEEL_CARAVAN,
        ArcadeModeId.ROOT_HUNTER
      ),
      ArcadeModeId.ACTIVE_MODES
    )
    assertFalse(ArcadeModeId.BLENDED_TRAIN in ArcadeModeId.ACTIVE_MODES)
    assertFalse(ArcadeModeId.LETTER_COLLAPSE in ArcadeModeId.ACTIVE_MODES)
    // DB keys for hidden modes remain defined in enum
    assertEquals("blended_train", ArcadeModeId.BLENDED_TRAIN.key)
    assertEquals("letter_collapse", ArcadeModeId.LETTER_COLLAPSE.key)
  }

  @Test
  fun dailyFreeHints_resetsToThreeOnNewDay() {
    val prefs = UserPreferences(freeDailyHintsRemaining = 0, lastFreeHintsDate = "2026-12-24")
    assertEquals(0, prefs.effectiveDailyFreeHints("2026-12-24"))
    assertEquals(3, prefs.effectiveDailyFreeHints("2026-12-25"))
  }

  @Test
  fun rewardCurveAndScholarRank_scaleSmoothlyAcrossTiers() {
    assertEquals(15, DifficultyTier.WARMUP.baseCoins)
    assertEquals(30, DifficultyTier.MASTERY.baseCoins)
    assertEquals(0, RewardCurve.streakBonusCoins(2))
    assertEquals(5, RewardCurve.streakBonusCoins(3))
    assertEquals(10, RewardCurve.streakBonusCoins(5))
    assertEquals(15, RewardCurve.streakBonusCoins(10))

    val baseXp = RewardCurve.calculateXp(DifficultyTier.WARMUP, winStreak = 1, hintsUsed = 0)
    val streakXp = RewardCurve.calculateXp(DifficultyTier.MASTERY, winStreak = 10, hintsUsed = 0)
    assertTrue(streakXp > baseXp)
    assertEquals(12, HintTier.EXPOSE_LETTER.costCoins)

    assertEquals(ScholarRank.NOVICE, ScholarRank.forXp(0))
    assertEquals(ScholarRank.SEEKER, ScholarRank.forXp(200))
    assertEquals(ScholarRank.MASTER, ScholarRank.forXp(2500))
    assertEquals("\u20663 / 585\u2069", RewardCurve.formatRatioLtr(3, 585))
  }

  @Test
  fun campaignMechanicBuilder_buildsNonAdjacentHunterGridAndSixRainOptions() {
    listOf("عرقوب", "مطر", "صبر", "سيف").forEachIndexed { idx, word ->
      val grid = CampaignMechanicBuilder.buildHunterGrid(word, seed = idx * 43 + 19)
      assertEquals(16, grid.size)
      assertTrue(
        "Hunter grid for '$word' must be solvable",
        CampaignMechanicBuilder.isConnectableOnGrid(word, grid)
      )
      assertTrue(
        "Hunter grid for '$word' must satisfy Chebyshev non-adjacency",
        CampaignMechanicBuilder.isHunterGridNonAdjacent(word, grid)
      )
    }

    val rain = CampaignMechanicBuilder.buildRainOptions(
      answer = "الصبر",
      distractorPool = listOf("الشجاعة", "الكرم", "الصدق", "الأمانة", "العدل", "الحكمة", "الوفاء"),
      count = 6,
      forbiddenNormalized = setOf(ArabicNormalizer.normalize("الوفاء")),
      seed = 99
    )
    assertEquals(6, rain.size)
    assertTrue("الصبر" in rain)
    assertFalse("الوفاء" in rain)
    assertEquals(6, rain.map { ArabicNormalizer.normalize(it) }.distinct().size)

    val chapters = diwanChapters(585)
    assertEquals(4, chapters.size)
    assertEquals(1, chapters.first().startDisplay)
    assertEquals(585, chapters.last().endDisplay)
  }

  @Test
  fun rewardedAdGate_enforcesHonestOnlineVsOfflineCapAndCooldown() {
    val gate = RewardedAdGate(maxPerSession = 5, cooldownMillis = 60_000L)
    val now = 200_000L

    assertTrue(gate.isTestMode)
    val offline = gate.checkEligibility(false, true, 0, 0L, now)
    assertTrue(offline is AdEligibility.UnavailableOffline)
    assertTrue((offline as AdEligibility.UnavailableOffline).messageAr.contains("لا يوجد اتصال"))

    val onlineUnavailable = gate.checkEligibility(true, false, 0, 0L, now)
    assertTrue(onlineUnavailable is AdEligibility.UnavailableOffline)
    assertTrue((onlineUnavailable as AdEligibility.UnavailableOffline).messageAr.contains("الإعلان مش متاح دلوقتي"))
    assertFalse(onlineUnavailable.messageAr.contains("بدون إنترنت"))

    assertEquals(
      AdEligibility.SessionCapReached,
      gate.checkEligibility(true, true, 5, 0L, now)
    )
    val cooldown = gate.checkEligibility(true, true, 1, now - 25_000L, now)
    assertTrue(cooldown is AdEligibility.CooldownActive)
    assertEquals(35L, (cooldown as AdEligibility.CooldownActive).remainingSeconds)
    assertEquals(
      AdEligibility.Available,
      gate.checkEligibility(true, true, 1, now - 60_000L, now)
    )
  }

  @Test
  fun noAdsEntitlementResolver_handlesOwnedPendingAndOffline() {
    assertEquals(PurchaseStatus.OWNED, NoAdsEntitlementResolver.resolve(true, true, false))
    assertEquals(PurchaseStatus.PENDING, NoAdsEntitlementResolver.resolve(true, false, true))
    assertEquals(PurchaseStatus.UNAVAILABLE_OFFLINE, NoAdsEntitlementResolver.resolve(false, false, false))
  }

  @Test
  fun dailyPuzzlePicker_rewardEscalatesByStreak() {
    assertEquals(20, DailyPuzzlePicker.rewardForStreak(0))
    assertEquals(20, DailyPuzzlePicker.rewardForStreak(1))
    assertEquals(30, DailyPuzzlePicker.rewardForStreak(2))
    assertEquals(50, DailyPuzzlePicker.rewardForStreak(3))
    assertEquals(50, DailyPuzzlePicker.rewardForStreak(10))
  }

  @Test
  fun fastScrollTargetIndex_clampsAndMapsAcross585Levels() {
    assertEquals(0, fastScrollTargetIndex(-0.5f, 585))
    assertEquals(0, fastScrollTargetIndex(0f, 585))
    assertEquals(292, fastScrollTargetIndex(0.5f, 585))
    assertEquals(584, fastScrollTargetIndex(1f, 585))
    assertEquals(584, fastScrollTargetIndex(1.5f, 585))
    assertEquals(0, fastScrollTargetIndex(0.5f, 0))
  }

  @Test
  fun resolveMapUnlockedDisplay_unlocksAllOnlyWhenDebugAndToggled() {
    // Release builds MUST ignore debugUnlockAll even if passed true
    assertEquals(1, resolveMapUnlockedDisplay(realMaxUnlocked = 1, totalLevels = 585, isDebugBuild = false, debugUnlockAll = true))
    assertEquals(12, resolveMapUnlockedDisplay(realMaxUnlocked = 12, totalLevels = 585, isDebugBuild = false, debugUnlockAll = false))

    // Debug builds unlock all 585 levels only when toggled on
    assertEquals(1, resolveMapUnlockedDisplay(realMaxUnlocked = 1, totalLevels = 585, isDebugBuild = true, debugUnlockAll = false))
    assertEquals(585, resolveMapUnlockedDisplay(realMaxUnlocked = 1, totalLevels = 585, isDebugBuild = true, debugUnlockAll = true))
  }

  @Test
  fun rainArenaEngine_keeps4To6WordsNonOverlappingWithGenerousTimeAndWrongHold() {
    assertEquals(100, RainArenaDefaults.ARCADE_ROUND_SECONDS)
    assertEquals(90, RainArenaDefaults.CAMPAIGN_ROUND_SECONDS)
    assertTrue(RainArenaDefaults.WRONG_REVEAL_HOLD_MS >= 1_500L)
    assertEquals(4, RainArenaDefaults.MIN_WORDS_IN_AIR)
    assertEquals(6, RainArenaDefaults.MAX_WORDS_IN_AIR)
    assertEquals(6, RainArenaDefaults.MIN_VISIBLE_WORDS)

    val minGap = computeMinRainLaneGapNorm(cardHeightPx = 180f, minVerticalGapPx = 30f, maxFallY = 700f)
    val seeds = buildInitialRainSeeds(minGap, desiredCount = 6)
    assertTrue("Expected 4..6 initial seeds, got ${seeds.size}", seeds.size in 4..6)

    // Verify no two initial seeds in the same lane overlap
    for (lane in 0..2) {
      val ys = seeds.filter { it.lane == lane }.map { it.yNorm }.sorted()
      for (i in 1 until ys.size) {
        assertTrue("Overlap in lane $lane: ${ys[i - 1]} vs ${ys[i]}", ys[i] - ys[i - 1] >= minGap - 1e-4f)
      }
    }

    // Verify enforceRainLaneSeparation separates colliding cards in the same lane
    val colliding = listOf(
      RainLanePosition(lane = 0, yNorm = 0.50f),
      RainLanePosition(lane = 0, yNorm = 0.42f),
      RainLanePosition(lane = 1, yNorm = 0.60f)
    )
    val separated = enforceRainLaneSeparation(
      items = colliding,
      minLaneGapNorm = 0.30f,
      laneOf = { it.lane },
      yNormOf = { it.yNorm },
      copyWithY = { item, y -> item.copy(yNorm = y) }
    )
    val lane0Ys = separated.filter { it.lane == 0 }.map { it.yNorm }.sorted()
    assertEquals(2, lane0Ys.size)
    assertTrue(lane0Ys[1] - lane0Ys[0] >= 0.30f - 1e-4f)

    // All 3 lanes occupied near top -> pickFreeRainLane returns null; clear lane 2 -> picks 2
    val blocked = listOf(
      RainLanePosition(0, 0.10f),
      RainLanePosition(1, 0.15f),
      RainLanePosition(2, 0.20f)
    )
    assertNull(pickFreeRainLane(blocked, 0.30f, { it.lane }, { it.yNorm }))
    val freeLane2 = listOf(
      RainLanePosition(0, 0.10f),
      RainLanePosition(1, 0.15f),
      RainLanePosition(2, 0.45f)
    )
    assertEquals(2, pickFreeRainLane(freeLane2, 0.30f, { it.lane }, { it.yNorm }))
  }

  @Test
  fun pickUniqueRainWord_neverDuplicatesAirborneWordsIncludingPinned() {
    val candidates = listOf("فرق", "نقي", "جمع", "وصل", "صبر", "علم")
    val inAir = mutableListOf("فرق", "نقي", "جمع")
    var cursor = 0
    repeat(3) {
      val picked = pickUniqueRainWord(
        candidates = candidates,
        currentDrops = inAir,
        dropWordOf = { it },
        candidateWordOf = { it },
        normalize = ArabicNormalizer::normalize,
        startCursor = cursor
      )
      assertTrue("Expected unique candidate when ${inAir.size} of ${candidates.size} airborne", picked != null)
      val (word, nextCursor) = picked!!
      assertFalse("Picked duplicate word '$word' already in $inAir", word in inAir)
      inAir.add(word)
      cursor = nextCursor
    }
    assertEquals(6, inAir.distinct().size)
    // When all 6 unique candidates are already in the air (falling or pinned), returns null instead of duplicating
    val exhausted = pickUniqueRainWord(
      candidates = candidates,
      currentDrops = inAir,
      dropWordOf = { it },
      candidateWordOf = { it },
      normalize = ArabicNormalizer::normalize,
      startCursor = cursor
    )
    assertNull(exhausted)
  }

  @Test
  fun harakaType_distinguishingColorsAreIndependentOfCorrectness() {
    val kasraType = HarakaType.distinguishingFor("عِلْم", "عَلَم", "كسرة")
    val fathaType = HarakaType.distinguishingFor("عَلَم", "عِلْم", "فتحة")
    assertEquals(HarakaType.KASRA, kasraType)
    assertEquals(HarakaType.FATHA, fathaType)
    assertTrue(kasraType!!.color != fathaType!!.color)
    // Swapping argument order must never change the haraka color for the same word
    assertEquals(HarakaType.SUKUN, HarakaType.distinguishingFor("مَدْرَسْة", "مَدْرَسَة", "سكون"))
    assertEquals(HarakaType.DAMMA, HarakaType.distinguishingFor("بُرّ", "بِرّ", "ضمة"))
    assertEquals(HarakaType.SHADDA, HarakaType.distinguishingFor("عَلَّمَ", "عَلَمَ", "شدّة"))
  }

  @Test
  fun buildProverbRainFromLibrary_andRoundOrdering_forbidCollisionsAndConsecutiveTemplates() {
    val entries = listOf(
      "أكمل المثل: «______ قبل الدار»" to "الجار",
      "أكمل المثل: «الصبر مفتاح ______»" to "الفرج",
      "أكمل المثل: «الوقت من ______»" to "ذهب",
      "أكمل المثل: «العلم ______»" to "نور"
    )
    val built = com.egyphs.labeeb.data.model.buildProverbRainFromLibrary(entries, ArabicNormalizer::normalize)
    val valid = built.filter { it.isValid }
    val invalid = built.filterNot { it.isValid }
    assertEquals(4, valid.size)
    assertEquals(4, invalid.size)
    assertTrue(built.all { it.register == "فصحى" && it.templateKey.isNotBlank() })

    val validNorms = valid.map { ArabicNormalizer.normalize(it.text) }.toSet()
    assertTrue(invalid.none { ArabicNormalizer.normalize(it.text) in validNorms })
    assertEquals(built.size, built.map { ArabicNormalizer.normalize(it.text) }.toSet().size)

    // Feed duplicates intentionally and verify round deduplicates & separates templates
    val round = com.egyphs.labeeb.data.model.buildNonRepeatingProverbRainRound(
      items = built + built.first(),
      normalize = ArabicNormalizer::normalize,
      rng = kotlin.random.Random(7)
    )
    assertEquals(8, round.size)
    assertEquals(8, round.map { ArabicNormalizer.normalize(it.text) }.toSet().size)
    for (i in 1 until round.size) {
      assertTrue(
        "Consecutive items shared template at $i",
        round[i].templateKey != round[i - 1].templateKey
      )
    }
  }
}
