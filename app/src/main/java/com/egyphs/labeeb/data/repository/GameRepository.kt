package com.egyphs.labeeb.data.repository

import com.egyphs.labeeb.data.arabic.ArcadeLibraryData
import com.egyphs.labeeb.data.billing.AdEligibility
import com.egyphs.labeeb.data.billing.BillingClientAdapter
import com.egyphs.labeeb.data.billing.EntitlementSnapshot
import com.egyphs.labeeb.data.billing.RewardedAdGate
import com.egyphs.labeeb.data.local.ArcadeScoreEntity
import com.egyphs.labeeb.data.local.DailyCompletionEntity
import com.egyphs.labeeb.data.local.LabeebDao
import com.egyphs.labeeb.data.local.LevelProgressEntity
import com.egyphs.labeeb.data.local.MilestoneClaimEntity
import com.egyphs.labeeb.data.local.PreferencesManager
import com.egyphs.labeeb.data.model.ArcadeModeId
import com.egyphs.labeeb.data.model.EconomyConfig
import com.egyphs.labeeb.data.model.EndlessPack
import com.egyphs.labeeb.data.model.PuzzleRecord
import com.egyphs.labeeb.data.model.PurchaseStatus
import com.egyphs.labeeb.data.model.RewardCurve
import com.egyphs.labeeb.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

data class SolveOutcome(
  val baseCoins: Int,
  val streakBonus: Int,
  val milestoneBonus: Int,
  val xpEarned: Int,
  val newWinStreak: Int,
  val stars: Int,
  val solvedByLabeeb: Boolean = false
)

class GameRepository(
  private val dao: LabeebDao,
  private val prefs: PreferencesManager,
  private val seeder: ExtractedPuzzleSeeder,
  val adGate: RewardedAdGate,
  val billingAdapter: BillingClientAdapter,
  private val isOnlineProvider: () -> Boolean = { false }
) {
  val manifestSummary: ManifestSummary by lazy { seeder.loadManifest() }
  val economy: EconomyConfig by lazy { seeder.loadEconomyConfig() }
  val alphabet: String by lazy { seeder.loadAlphabet() }
  val puzzles: List<PuzzleRecord> by lazy { seeder.loadPuzzles(manifestSummary) }
  val arcadeLibrary: ArcadeLibraryData by lazy { seeder.loadArcadeLibrary() }
  val endlessPacks: List<EndlessPack> by lazy { seeder.loadEndlessPacks() }

  val preferencesFlow: Flow<UserPreferences> = prefs.preferencesFlow
  val allProgressFlow: Flow<List<LevelProgressEntity>> = dao.observeAllProgress()
  val dailyCompletionsFlow: Flow<List<DailyCompletionEntity>> = dao.observeDailyCompletions()
  val milestoneClaimsFlow: Flow<List<MilestoneClaimEntity>> = dao.observeMilestoneClaims()
  val arcadeScoresFlow: Flow<List<ArcadeScoreEntity>> = dao.observeArcadeScores()

  fun isDeviceOnline(): Boolean = isOnlineProvider()

  fun getPuzzleByDisplay(displayNumber: Int): PuzzleRecord? =
    puzzles.firstOrNull { it.displayNumber == displayNumber }

  fun getPuzzleById(id: Int): PuzzleRecord? =
    puzzles.firstOrNull { it.id == id }

  fun getEndlessPack(packId: String): EndlessPack? =
    endlessPacks.firstOrNull { it.packId == packId }

  fun getTodayDailyPuzzle(): PuzzleRecord? =
    DailyPuzzlePicker.pickForDate(DailyPuzzlePicker.todayKey(), puzzles)

  suspend fun spendCoins(amount: Int): Boolean = prefs.spendCoins(amount)

  suspend fun addCoins(delta: Int) = prefs.addCoins(delta)

  suspend fun addXp(delta: Int) = prefs.addXp(delta)

  suspend fun setLastPlayedDisplay(displayNumber: Int) = prefs.setLastPlayedDisplay(displayNumber, puzzles.size)

  /** Free daily Diwan coin gift (+25 coins once per day) so players never stall at 0 coins (P1-5). */
  suspend fun claimDailyLoginGift(coins: Int = DAILY_LOGIN_GIFT_COINS): Boolean =
    prefs.claimDailyLoginGift(DailyPuzzlePicker.todayKey(), coins)

  suspend fun getInProgressJson(levelId: Int): String =
    dao.getProgress(levelId)?.inProgressJson.orEmpty()

  suspend fun saveInProgressJson(levelId: Int, json: String) {
    val existing = dao.getProgress(levelId)
    if (existing == null) {
      dao.upsertProgress(LevelProgressEntity(levelId = levelId, inProgressJson = json))
    } else {
      dao.updateInProgressJson(levelId, json)
    }
  }

  suspend fun clearInProgressJson(levelId: Int) {
    dao.updateInProgressJson(levelId, "")
  }

  suspend fun recordWrongAttempt(levelId: Int) {
    prefs.resetWinStreak()
    val existing = dao.getProgress(levelId)
    dao.upsertProgress(
      (existing ?: LevelProgressEntity(levelId = levelId)).copy(attempts = (existing?.attempts ?: 0) + 1)
    )
  }

  /**
   * Distinct 3rd level state («محلول بلبيب» — P1-4):
   * Does NOT mark `solved = true`, does NOT award coins/XP/stars, and does NOT increment winStreak
   * or self-solved statistics. Unlocks the next level so the player is never blocked.
   */
  suspend fun recordLevelSolvedByLabeeb(puzzle: PuzzleRecord, isEndless: Boolean = false): SolveOutcome {
    val existing = dao.getProgress(puzzle.id)
    val alreadySelfSolved = existing?.solved == true

    if (!isEndless && !alreadySelfSolved) {
      dao.upsertProgress(
        (existing ?: LevelProgressEntity(levelId = puzzle.id)).copy(
          solved = false,
          stars = 0,
          bestHintCount = maxOf(existing?.bestHintCount ?: 0, 3),
          attempts = (existing?.attempts ?: 0) + 1,
          solvedAt = System.currentTimeMillis(),
          solvedByLabeeb = true,
          inProgressJson = ""
        )
      )
    } else if (!isEndless) {
      clearInProgressJson(puzzle.id)
    }

    if (!isEndless && puzzle.displayNumber < puzzles.size) {
      prefs.setLastPlayedDisplay(puzzle.displayNumber + 1, puzzles.size)
    }

    val currentStreak = prefs.preferencesFlow.first().winStreak
    return SolveOutcome(
      baseCoins = 0,
      streakBonus = 0,
      milestoneBonus = 0,
      xpEarned = 0,
      newWinStreak = currentStreak,
      stars = 0,
      solvedByLabeeb = true
    )
  }

  suspend fun recordLevelSolved(puzzle: PuzzleRecord, hintsUsed: Int, isEndless: Boolean = false): SolveOutcome {
    val existing = dao.getProgress(puzzle.id)
    val alreadySelfSolved = existing?.solved == true
    val stars = when {
      hintsUsed == 0 -> 3
      hintsUsed == 1 -> 2
      else -> 1
    }

    if (!isEndless) {
      dao.upsertProgress(
        LevelProgressEntity(
          levelId = puzzle.id,
          solved = true,
          stars = maxOf(if (alreadySelfSolved) existing.stars else 0, stars),
          bestHintCount = if (alreadySelfSolved) minOf(existing.bestHintCount, hintsUsed) else hintsUsed,
          attempts = (existing?.attempts ?: 0) + 1,
          solvedAt = System.currentTimeMillis(),
          solvedByLabeeb = false,
          inProgressJson = ""
        )
      )
    }

    val tier = puzzle.tierInfo
    val newStreak = if (!alreadySelfSolved || isEndless) prefs.incrementWinStreak() else prefs.preferencesFlow.first().winStreak
    val baseCoins = if (isEndless) (tier.baseCoins / 2).coerceAtLeast(10) else if (!alreadySelfSolved) tier.baseCoins else 0
    val streakBonus = if (!alreadySelfSolved || isEndless) RewardCurve.streakBonusCoins(newStreak) else 0
    val xpEarned = if (isEndless) {
      (RewardCurve.calculateXp(tier, newStreak, hintsUsed) * 0.7f).toInt().coerceAtLeast(15)
    } else if (!alreadySelfSolved) {
      RewardCurve.calculateXp(tier, newStreak, hintsUsed)
    } else {
      10 // gentle replay XP without coin farming
    }

    var milestoneBonus = 0
    if (!isEndless && !alreadySelfSolved && puzzle.displayNumber % economy.milestoneInterval == 0) {
      val inserted = dao.insertMilestoneClaim(
        MilestoneClaimEntity(
          milestoneNumber = puzzle.displayNumber,
          bonusCoins = economy.milestoneChestCoins,
          claimedAt = System.currentTimeMillis()
        )
      )
      if (inserted != -1L) {
        milestoneBonus = economy.milestoneChestCoins
      }
    }

    val totalGain = baseCoins + streakBonus + milestoneBonus
    if (totalGain > 0) prefs.addCoins(totalGain)
    if (xpEarned > 0) prefs.addXp(xpEarned)

    if (!isEndless && puzzle.displayNumber < puzzles.size) {
      prefs.setLastPlayedDisplay(puzzle.displayNumber + 1, puzzles.size)
    }

    return SolveOutcome(
      baseCoins = baseCoins,
      streakBonus = streakBonus,
      milestoneBonus = milestoneBonus,
      xpEarned = xpEarned,
      newWinStreak = newStreak,
      stars = stars,
      solvedByLabeeb = false
    )
  }

  suspend fun recordDailySolved(puzzle: PuzzleRecord): Int {
    val today = DailyPuzzlePicker.todayKey()
    val existing = dao.getDailyCompletion(today)
    if (existing != null) return 0

    val currentPrefs = prefs.preferencesFlow.first()
    val consecutive = currentPrefs.lastDailyDate == DailyPuzzlePicker.yesterdayKey()
    val nextStreak = prefs.recordDailyCompletion(today, consecutive)
    val reward = DailyPuzzlePicker.rewardForStreak(nextStreak)
    dao.upsertDailyCompletion(
      DailyCompletionEntity(
        dateKey = today,
        levelId = puzzle.id,
        rewardEarned = reward,
        completedAt = System.currentTimeMillis()
      )
    )
    prefs.addCoins(reward)
    prefs.addXp(45 + nextStreak * 10)
    return reward
  }

  suspend fun recordArcadeResult(mode: ArcadeModeId, score: Int, streak: Int, bonusCoins: Int) {
    val existing = dao.getArcadeScore(mode.key)
    dao.upsertArcadeScore(
      ArcadeScoreEntity(
        modeId = mode.key,
        highScore = maxOf(existing?.highScore ?: 0, score),
        bestStreak = maxOf(existing?.bestStreak ?: 0, streak),
        gamesPlayed = (existing?.gamesPlayed ?: 0) + 1,
        lastPlayedAt = System.currentTimeMillis()
      )
    )
    val guaranteedParticipation = if (bonusCoins > 0) bonusCoins else 5
    prefs.addCoins(guaranteedParticipation)
    val arcadeXp = (score / 4).coerceIn(10, 120)
    prefs.addXp(arcadeXp)
  }

  suspend fun restorePurchases(): EntitlementSnapshot {
    val snapshot = billingAdapter.queryPurchasesAsync()
    when (snapshot.noAdsStatus) {
      PurchaseStatus.OWNED -> prefs.updateNoAdsEntitlement(owned = true, pending = false)
      PurchaseStatus.PENDING -> prefs.updateNoAdsEntitlement(owned = false, pending = true)
      PurchaseStatus.UNAVAILABLE_OFFLINE -> Unit
    }
    return snapshot
  }

  suspend fun checkRewardedAdEligibility(): AdEligibility {
    val p = prefs.preferencesFlow.first()
    return adGate.checkEligibility(
      isOnline = isOnlineProvider(),
      isSdkInitialized = false,
      sessionCount = p.adSessionCount,
      lastAdTimestampMs = p.lastAdTimestampMs
    )
  }

  suspend fun setDarkTheme(enabled: Boolean) = prefs.setDarkTheme(enabled)
  suspend fun setSfxEnabled(enabled: Boolean) = prefs.setSfxEnabled(enabled)
  suspend fun setReducedMotion(enabled: Boolean) = prefs.setReducedMotion(enabled)
  suspend fun setFtueStep(step: Int) = prefs.setFtueStep(step)
  suspend fun markStarterHintUsed() = prefs.markStarterHintUsed()
  suspend fun consumeDailyFreeHintIfAvailable(): Boolean =
    prefs.consumeDailyFreeHintIfAvailable(DailyPuzzlePicker.todayKey())
  suspend fun markTeachingMechanicSeen(mechanicKey: String) =
    prefs.markTeachingMechanicSeen(mechanicKey)

  companion object {
    const val DAILY_LOGIN_GIFT_COINS = 25
  }
}
