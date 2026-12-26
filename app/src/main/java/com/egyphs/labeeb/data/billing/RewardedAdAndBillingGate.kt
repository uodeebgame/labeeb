package com.egyphs.labeeb.data.billing

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.egyphs.labeeb.BuildConfig
import com.egyphs.labeeb.data.model.PurchaseStatus

object NetworkConnectivity {
  fun isOnline(context: Context): Boolean {
    return runCatching {
      val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
      val active = cm.activeNetwork ?: return false
      val caps = cm.getNetworkCapabilities(active) ?: return false
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(false)
  }
}

sealed interface AdEligibility {
  data object Available : AdEligibility
  data class CooldownActive(val remainingSeconds: Long) : AdEligibility
  data object SessionCapReached : AdEligibility
  data class UnavailableOffline(val messageAr: String) : AdEligibility
}

/**
 * Policy-safe gate for opt-in rewarded ads:
 *  - Explicit tap only (zero banners / zero auto-interstitials)
 *  - Session cap: 5 rewarded ads/session (range 3–5 per PSD)
 *  - Cooldown: 60 seconds between ads
 *  - Uses test unit ID in debug builds and empty/env unit ID in release until configured
 *  - Honest messaging: distinguishes true offline from online-but-uninitialized service (P1-5)
 */
class RewardedAdGate(
  private val maxPerSession: Int = 5,
  private val cooldownMillis: Long = 60_000L
) {
  val configuredUnitId: String = BuildConfig.ADMOB_REWARDED_UNIT_ID
  val isTestMode: Boolean = BuildConfig.IS_TEST_ADS

  fun checkEligibility(
    isOnline: Boolean,
    isSdkInitialized: Boolean,
    sessionCount: Int,
    lastAdTimestampMs: Long,
    nowMs: Long = System.currentTimeMillis()
  ): AdEligibility {
    if (!isOnline) {
      return AdEligibility.UnavailableOffline("لا يوجد اتصال بالإنترنت حالياً — الألغاز تعمل كاملة")
    }
    if (!isSdkInitialized || configuredUnitId.isBlank()) {
      return AdEligibility.UnavailableOffline("الإعلان مش متاح دلوقتي، جرّب تاني بعدين")
    }
    if (sessionCount >= maxPerSession) {
      return AdEligibility.SessionCapReached
    }
    val elapsed = nowMs - lastAdTimestampMs
    if (lastAdTimestampMs > 0L && elapsed < cooldownMillis) {
      val remaining = ((cooldownMillis - elapsed) + 999L) / 1000L
      return AdEligibility.CooldownActive(remaining)
    }
    return AdEligibility.Available
  }
}

data class EntitlementSnapshot(
  val noAdsStatus: PurchaseStatus,
  val messageAr: String
)

/**
 * Offline-safe contract for Google Play Billing 7.x (`queryPurchasesAsync` restore +
 * `PENDING` state handling for `2258798_noads`). Never fakes purchases when Billing
 * is uninitialized or offline.
 */
interface BillingClientAdapter {
  suspend fun queryPurchasesAsync(): EntitlementSnapshot
  suspend fun launchPurchase(productId: String): PurchaseStatus
}

class OfflineBillingClientAdapter(
  private val isOnlineProvider: () -> Boolean = { false }
) : BillingClientAdapter {
  override suspend fun queryPurchasesAsync(): EntitlementSnapshot {
    val msg = if (isOnlineProvider()) {
      "المتجر مش متاح دلوقتي، جرّب تاني بعدين"
    } else {
      "لا يوجد اتصال بالإنترنت حالياً — متجر Google Play غير متاح"
    }
    return EntitlementSnapshot(
      noAdsStatus = PurchaseStatus.UNAVAILABLE_OFFLINE,
      messageAr = msg
    )
  }

  override suspend fun launchPurchase(productId: String): PurchaseStatus =
    PurchaseStatus.UNAVAILABLE_OFFLINE
}

/**
 * Pure helper evaluating Play Billing entitlement state transitions so `PENDING`
 * and `PURCHASED` states for `2258798_noads` are unit-testable without live network calls.
 */
object NoAdsEntitlementResolver {
  const val NO_ADS_SKU = "2258798_noads"

  fun resolve(
    isBillingConnected: Boolean,
    hasPurchased: Boolean,
    hasPending: Boolean
  ): PurchaseStatus = when {
    hasPurchased -> PurchaseStatus.OWNED
    hasPending -> PurchaseStatus.PENDING
    !isBillingConnected -> PurchaseStatus.UNAVAILABLE_OFFLINE
    else -> PurchaseStatus.UNAVAILABLE_OFFLINE
  }
}
