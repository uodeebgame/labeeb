package com.egyphs.labeeb.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.egyphs.labeeb.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.labeebDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "labeeb_preferences"
)

class PreferencesManager(private val context: Context) {
  private object Keys {
    val COINS = intPreferencesKey("coins")
    val TOTAL_XP = intPreferencesKey("total_xp")
    val WIN_STREAK = intPreferencesKey("win_streak")
    val DAILY_STREAK = intPreferencesKey("daily_streak")
    val LAST_DAILY_DATE = stringPreferencesKey("last_daily_date")
    val DARK_THEME = booleanPreferencesKey("dark_theme")
    val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
    val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
    val FTUE_STEP = intPreferencesKey("ftue_step")
    val FREE_STARTER_HINT_USED = booleanPreferencesKey("free_starter_hint_used")
    val FREE_DAILY_HINTS_REMAINING = intPreferencesKey("free_daily_hints_remaining")
    val LAST_FREE_HINTS_DATE = stringPreferencesKey("last_free_hints_date")
    val AD_SESSION_COUNT = intPreferencesKey("ad_session_count")
    val LAST_AD_TS = longPreferencesKey("last_ad_ts")
    val NO_ADS_OWNED = booleanPreferencesKey("no_ads_owned")
    val NO_ADS_PENDING = booleanPreferencesKey("no_ads_pending")
    val LAST_PLAYED_DISPLAY = intPreferencesKey("last_played_display")
    val LAST_LOGIN_GIFT_DATE = stringPreferencesKey("last_login_gift_date")
    val SEEN_TEACHING_MECHANICS = stringPreferencesKey("seen_teaching_mechanics")
  }

  val preferencesFlow: Flow<UserPreferences> = context.labeebDataStore.data.map { prefs ->
    UserPreferences(
      coins = prefs[Keys.COINS] ?: 60,
      totalXp = prefs[Keys.TOTAL_XP] ?: 0,
      winStreak = prefs[Keys.WIN_STREAK] ?: 0,
      dailyStreak = prefs[Keys.DAILY_STREAK] ?: 0,
      lastDailyDate = prefs[Keys.LAST_DAILY_DATE] ?: "",
      isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
      isSfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
      isReducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
      ftueStep = prefs[Keys.FTUE_STEP] ?: 0,
      freeStarterHintUsed = prefs[Keys.FREE_STARTER_HINT_USED] ?: false,
      freeDailyHintsRemaining = prefs[Keys.FREE_DAILY_HINTS_REMAINING] ?: 3,
      lastFreeHintsDate = prefs[Keys.LAST_FREE_HINTS_DATE] ?: "",
      adSessionCount = prefs[Keys.AD_SESSION_COUNT] ?: 0,
      lastAdTimestampMs = prefs[Keys.LAST_AD_TS] ?: 0L,
      noAdsOwned = prefs[Keys.NO_ADS_OWNED] ?: false,
      noAdsPending = prefs[Keys.NO_ADS_PENDING] ?: false,
      lastPlayedLevelDisplay = prefs[Keys.LAST_PLAYED_DISPLAY] ?: 1,
      lastLoginGiftDate = prefs[Keys.LAST_LOGIN_GIFT_DATE] ?: "",
      seenTeachingMechanics = prefs[Keys.SEEN_TEACHING_MECHANICS]
        .orEmpty()
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()
    )
  }

  suspend fun addCoins(delta: Int) {
    context.labeebDataStore.edit { prefs ->
      val current = prefs[Keys.COINS] ?: 60
      prefs[Keys.COINS] = (current + delta).coerceAtLeast(0)
    }
  }

  suspend fun addXp(delta: Int) {
    if (delta <= 0) return
    context.labeebDataStore.edit { prefs ->
      val current = prefs[Keys.TOTAL_XP] ?: 0
      prefs[Keys.TOTAL_XP] = (current + delta).coerceAtLeast(0)
    }
  }

  suspend fun spendCoins(amount: Int): Boolean {
    var succeeded = false
    context.labeebDataStore.edit { prefs ->
      val current = prefs[Keys.COINS] ?: 60
      if (current >= amount) {
        prefs[Keys.COINS] = current - amount
        succeeded = true
      }
    }
    return succeeded
  }

  suspend fun incrementWinStreak(): Int {
    var next = 0
    context.labeebDataStore.edit { prefs ->
      next = (prefs[Keys.WIN_STREAK] ?: 0) + 1
      prefs[Keys.WIN_STREAK] = next
    }
    return next
  }

  suspend fun resetWinStreak() {
    context.labeebDataStore.edit { prefs -> prefs[Keys.WIN_STREAK] = 0 }
  }

  suspend fun recordDailyCompletion(dateKey: String, consecutive: Boolean): Int {
    var streak = 1
    context.labeebDataStore.edit { prefs ->
      val prev = prefs[Keys.DAILY_STREAK] ?: 0
      streak = if (consecutive) prev + 1 else 1
      prefs[Keys.DAILY_STREAK] = streak
      prefs[Keys.LAST_DAILY_DATE] = dateKey
    }
    return streak
  }

  suspend fun setDarkTheme(enabled: Boolean) {
    context.labeebDataStore.edit { it[Keys.DARK_THEME] = enabled }
  }

  suspend fun setSfxEnabled(enabled: Boolean) {
    context.labeebDataStore.edit { it[Keys.SFX_ENABLED] = enabled }
  }

  suspend fun setReducedMotion(enabled: Boolean) {
    context.labeebDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
  }

  suspend fun setFtueStep(step: Int) {
    context.labeebDataStore.edit { it[Keys.FTUE_STEP] = step }
  }

  suspend fun markStarterHintUsed() {
    context.labeebDataStore.edit { it[Keys.FREE_STARTER_HINT_USED] = true }
  }

  suspend fun consumeDailyFreeHintIfAvailable(dateKey: String): Boolean {
    var consumed = false
    context.labeebDataStore.edit { prefs ->
      val remaining = if (prefs[Keys.LAST_FREE_HINTS_DATE] == dateKey) {
        (prefs[Keys.FREE_DAILY_HINTS_REMAINING] ?: 3).coerceIn(0, 3)
      } else {
        3
      }
      if (remaining > 0) {
        prefs[Keys.LAST_FREE_HINTS_DATE] = dateKey
        prefs[Keys.FREE_DAILY_HINTS_REMAINING] = remaining - 1
        consumed = true
      } else if (prefs[Keys.LAST_FREE_HINTS_DATE] != dateKey) {
        prefs[Keys.LAST_FREE_HINTS_DATE] = dateKey
        prefs[Keys.FREE_DAILY_HINTS_REMAINING] = 3
      }
    }
    return consumed
  }

  suspend fun setLastPlayedDisplay(displayNumber: Int, maxLevels: Int = Int.MAX_VALUE) {
    context.labeebDataStore.edit { it[Keys.LAST_PLAYED_DISPLAY] = displayNumber.coerceIn(1, maxLevels.coerceAtLeast(1)) }
  }

  suspend fun recordAdRewardTimestamp(timestampMs: Long) {
    context.labeebDataStore.edit { prefs ->
      prefs[Keys.AD_SESSION_COUNT] = (prefs[Keys.AD_SESSION_COUNT] ?: 0) + 1
      prefs[Keys.LAST_AD_TS] = timestampMs
    }
  }

  suspend fun updateNoAdsEntitlement(owned: Boolean, pending: Boolean) {
    context.labeebDataStore.edit { prefs ->
      prefs[Keys.NO_ADS_OWNED] = owned
      prefs[Keys.NO_ADS_PENDING] = pending
    }
  }

  /** Grants a free daily Diwan coin gift once per calendar date so players never hit a coin dead-end (P1-5). */
  suspend fun claimDailyLoginGift(dateKey: String, coins: Int): Boolean {
    var claimed = false
    context.labeebDataStore.edit { prefs ->
      if (prefs[Keys.LAST_LOGIN_GIFT_DATE] != dateKey) {
        prefs[Keys.LAST_LOGIN_GIFT_DATE] = dateKey
        val current = prefs[Keys.COINS] ?: 60
        prefs[Keys.COINS] = (current + coins).coerceAtLeast(0)
        claimed = true
      }
    }
    return claimed
  }

  suspend fun markTeachingMechanicSeen(mechanicKey: String) {
    val clean = mechanicKey.trim()
    if (clean.isEmpty()) return
    context.labeebDataStore.edit { prefs ->
      val current = prefs[Keys.SEEN_TEACHING_MECHANICS]
        .orEmpty()
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toMutableSet()
      if (current.add(clean)) {
        prefs[Keys.SEEN_TEACHING_MECHANICS] = current.sorted().joinToString(",")
      }
    }
  }
}
