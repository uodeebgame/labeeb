package com.egyphs.labeeb.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Lightbulb
import com.egyphs.labeeb.R
import com.egyphs.labeeb.data.billing.NoAdsEntitlementResolver
import com.egyphs.labeeb.data.model.PurchaseStatus
import com.egyphs.labeeb.data.model.SHOP_SKUS
import com.egyphs.labeeb.data.model.ShopSku
import com.egyphs.labeeb.data.model.UserPreferences
import com.egyphs.labeeb.data.repository.DailyPuzzlePicker
import com.egyphs.labeeb.data.repository.ManifestSummary
import com.egyphs.labeeb.ui.components.BevelButton
import com.egyphs.labeeb.ui.components.BevelCard
import com.egyphs.labeeb.ui.components.DiwanBackground
import com.egyphs.labeeb.ui.components.DiwanTopBar
import com.egyphs.labeeb.ui.components.ModePill
import com.egyphs.labeeb.ui.theme.LocalDiwanPalette
import com.egyphs.labeeb.ui.theme.NotoKufiFontFamily
import com.egyphs.labeeb.ui.theme.RobotoNumericFontFamily

/**
 * S6: المتجر (Shop)
 * Displays all 4 Play Billing SKUs (`2258798_coins1..4`), Remove Ads (`2258798_noads`),
 * `queryPurchasesAsync` restore button, Rewarded Video card, and free in-app coin recovery paths —
 * distinguishing true offline state from online-but-unavailable billing/ad services (P1-5).
 */
@Composable
fun ShopScreen(
  prefs: UserPreferences,
  isOnline: Boolean,
  dailyGiftAvailable: Boolean,
  onClaimDailyGift: () -> Unit,
  onRestorePurchases: () -> Unit,
  onOfflineActionNotice: (String) -> Unit,
  statusMessage: String?,
  onBack: () -> Unit
) {
  val palette = LocalDiwanPalette.current
  val noAdsStatus = NoAdsEntitlementResolver.resolve(
    isBillingConnected = false,
    hasPurchased = prefs.noAdsOwned,
    hasPending = prefs.noAdsPending
  )
  val storeUnavailableLabel = if (isOnline) "غير متاح حالياً" else "لا يوجد اتصال بالإنترنت"
  val storeUnavailableDetail = if (isOnline) {
    "المتجر مش متاح دلوقتي، جرّب تاني بعدين — Google Play Billing غير مفعّل في هذه النسخة"
  } else {
    "لا يوجد اتصال بالإنترنت حالياً — يمكنك كسب عملات مجاناً من داخل الديوان"
  }
  val adUnavailableDetail = if (isOnline) {
    "الإعلان مش متاح دلوقتي، جرّب تاني بعدين"
  } else {
    "لا يوجد اتصال بالإنترنت حالياً"
  }

  DiwanBackground {
    Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
      DiwanTopBar("متجر الديوان", prefs.coins, onBack)

      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // Honest service status banner
        item {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.lockedSurface,
            border = BorderStroke(1.5.dp, palette.brassGold.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(
                imageVector = if (isOnline) Icons.Rounded.CloudOff else Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = palette.accentGoldText,
                modifier = Modifier.size(22.dp)
              )
              Text(
                text = statusMessage ?: storeUnavailableDetail,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary
              )
            }
          }
        }

        // P1-5: Clear free coin recovery card inside Shop
        item {
          BevelCard(
            containerColor = if (palette.isDark) Color(0xFF1A3122) else Color(0xFFE7F6EC),
            borderColor = palette.success,
            bevelColor = palette.successBevel,
            testTag = "shop_free_coins_card"
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(Icons.Rounded.CardGiftcard, null, tint = palette.success, modifier = Modifier.size(26.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "اكسب عملات مجاناً داخل الديوان",
                  style = MaterialTheme.typography.titleMedium,
                  color = palette.textPrimary
                )
                Text(
                  text = "هدية الدخول اليومي (+25) · مثل لبيب اليومي (+20 إلى +50) · كل جولة أركيد (+5 إلى +35)",
                  style = MaterialTheme.typography.bodyMedium,
                  color = palette.textSecondary
                )
              }
            }
            if (dailyGiftAvailable) {
              Spacer(Modifier.height(10.dp))
              BevelButton(
                text = "استلم هدية الدخول اليومي (+25 عملة)",
                onClick = onClaimDailyGift,
                containerColor = palette.success,
                bevelColor = palette.successBevel,
                contentColor = Color.White,
                minHeight = 48.dp,
                testTag = "shop_claim_daily_gift_button",
                modifier = Modifier.fillMaxWidth()
              )
            }
          }
        }

        // Rewarded Video Card (opt-in only, honest status)
        item {
          BevelCard(
            containerColor = palette.lockedSurface,
            borderColor = palette.cardBorder,
            testTag = "shop_rewarded_video_card"
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(48.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(palette.brassGold.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = if (isOnline) Icons.Rounded.CloudOff else Icons.Rounded.WifiOff,
                  contentDescription = null,
                  tint = palette.accentGoldText,
                  modifier = Modifier.size(24.dp)
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text("مكافأة الصندوق الذهبي (+30 عملة)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text("إعلان اختياري (حتى 5/جلسة، فاصل 60 ثانية)", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
              }
            }
            Spacer(Modifier.height(10.dp))
            BevelButton(
              text = storeUnavailableLabel,
              onClick = { onOfflineActionNotice(adUnavailableDetail) },
              enabled = false,
              minHeight = 48.dp,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }

        // Remove Ads Non-Consumable (`2258798_noads`)
        item {
          val noAdsSku = SHOP_SKUS.first { it.isNonConsumable }
          BevelCard(
            containerColor = palette.cardSurface,
            borderColor = if (noAdsStatus == PurchaseStatus.OWNED) palette.success else palette.brassGold,
            testTag = "shop_noads_card"
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Icon(Icons.Rounded.VerifiedUser, null, tint = palette.accentGoldText, modifier = Modifier.size(32.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(noAdsSku.titleAr, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(noAdsSku.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                Text(
                  text = "SKU: ${noAdsSku.productId} · ${if (noAdsStatus == PurchaseStatus.UNAVAILABLE_OFFLINE) storeUnavailableLabel else noAdsStatus.labelAr}",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (noAdsStatus == PurchaseStatus.PENDING) palette.accentGoldText else palette.textSecondary
                )
              }
              ModePill(noAdsSku.displayPrice, palette.primaryTeal)
            }
            Spacer(Modifier.height(10.dp))
            BevelButton(
              text = when (noAdsStatus) {
                PurchaseStatus.OWNED -> "مفعّل على جهازك"
                PurchaseStatus.PENDING -> "قيد المعالجة..."
                PurchaseStatus.UNAVAILABLE_OFFLINE -> storeUnavailableLabel
              },
              onClick = { onOfflineActionNotice(storeUnavailableDetail) },
              enabled = false,
              minHeight = 48.dp,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }

        item {
          Text("باقات العملات — متجر Google Play", style = MaterialTheme.typography.titleMedium, color = palette.accentGoldText)
        }

        // 4 Coin Packs (`2258798_coins1..4`)
        items(SHOP_SKUS.filter { !it.isNonConsumable }) { sku ->
          ShopCoinPackCard(
            sku = sku,
            unavailableLabel = storeUnavailableLabel,
            onClick = { onOfflineActionNotice(storeUnavailableDetail) }
          )
        }

        // Restore Purchases (`queryPurchasesAsync` contract)
        item {
          BevelButton(
            text = "استعادة المشتريات السابقة",
            onClick = onRestorePurchases,
            icon = Icons.Rounded.Restore,
            containerColor = palette.cardSurface,
            bevelColor = palette.cardBevel,
            contentColor = palette.textPrimary,
            testTag = "shop_restore_button",
            modifier = Modifier.fillMaxWidth()
          )
        }
        item { Spacer(Modifier.height(16.dp)) }
      }
    }
  }
}

@Composable
private fun ShopCoinPackCard(sku: ShopSku, unavailableLabel: String, onClick: () -> Unit) {
  val palette = LocalDiwanPalette.current
  val icon = when (sku.coinsGrant) {
    350 -> Icons.Rounded.MonetizationOn
    750 -> Icons.Rounded.Savings
    else -> Icons.Rounded.Diamond
  }
  BevelCard(
    onClick = onClick,
    containerColor = palette.cardSurface,
    borderColor = if (sku.badgeAr != null) palette.brassGold else palette.cardBorder,
    testTag = "shop_sku_${sku.productId}"
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(46.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(palette.brassGold.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(icon, null, tint = palette.accentGoldText, modifier = Modifier.size(26.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(sku.titleAr, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
          if (sku.badgeAr != null) {
            ModePill(sku.badgeAr, palette.brassGold, palette.onGold)
          }
        }
        Text(
          text = "${sku.coinsGrant} عملة · $unavailableLabel",
          style = MaterialTheme.typography.bodyMedium,
          color = palette.textSecondary
        )
      }
      Surface(shape = RoundedCornerShape(10.dp), color = palette.lockedSurface) {
        Text(
          text = sku.displayPrice,
          style = MaterialTheme.typography.labelLarge.copy(fontFamily = RobotoNumericFontFamily),
          color = palette.textSecondary,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
      }
    }
  }
}

/**
 * S8: الإعدادات (Settings)
 * Live Dark Lantern Diwan / Light Parchment toggle, SFX, Reduced Motion, Privacy Policy,
 * and extraction manifest QA summary footer.
 */
@Composable
fun SettingsScreen(
  prefs: UserPreferences,
  manifestSummary: ManifestSummary,
  solvedCount: Int,
  labeebSolvedCount: Int,
  onToggleDarkTheme: (Boolean) -> Unit,
  onToggleSfx: (Boolean) -> Unit,
  onToggleReducedMotion: (Boolean) -> Unit,
  onBack: () -> Unit
) {
  val palette = LocalDiwanPalette.current
  val context = LocalContext.current
  var showPrivacy by remember { mutableStateOf(false) }
  val todayKey = remember { DailyPuzzlePicker.todayKey() }
  val dailyFreeHints = prefs.effectiveDailyFreeHints(todayKey)

  DiwanBackground {
    Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
      DiwanTopBar("إعدادات الديوان", prefs.coins, onBack)
      Column(
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // Mascot header
        BevelCard {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Image(
              painter = painterResource(id = R.drawable.labeeb_scholar_emblem),
              contentDescription = "لبيب",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .border(2.dp, palette.brassGold, CircleShape)
            )
            Column {
              Text("ديوان لبيب — أمين الألغاز", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
              Text(
                text = "متاح أوفلاين: ${manifestSummary.totalLevels} · محلول: $solvedCount${if (labeebSolvedCount > 0) " · بلبيب: $labeebSolvedCount" else ""}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
              )
            }
          }
        }

        // Daily Free Hints Counter
        BevelCard(
          containerColor = if (palette.isDark) Color(0xFF102A22) else Color(0xFFFFF8E8),
          borderColor = palette.brassGold,
          testTag = "settings_daily_free_hints_card"
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.brassGold.copy(alpha = 0.22f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = palette.accentGoldText, modifier = Modifier.size(24.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "تلميحات مجانية: $dailyFreeHints",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
              )
              Text(
                text = "بتتحدد كل يوم",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
              )
            }
            ModePill("$dailyFreeHints / 3", palette.brassGold, palette.onGold)
          }
        }

        // Theme selector: Dark Lantern Diwan (default) vs Light Parchment
        BevelCard {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Palette, null, tint = palette.brassGold)
            Text("مظهر الديوان", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
          }
          Spacer(Modifier.height(10.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BevelButton(
              text = "الديوان الداكن",
              onClick = { onToggleDarkTheme(true) },
              icon = Icons.Rounded.DarkMode,
              containerColor = if (prefs.isDarkTheme) palette.primaryTeal else palette.lockedSurface,
              bevelColor = if (prefs.isDarkTheme) palette.primaryTealBevel else palette.inkOutline,
              contentColor = if (prefs.isDarkTheme) Color.White else palette.textSecondary,
              testTag = "theme_dark_button",
              modifier = Modifier.weight(1f)
            )
            BevelButton(
              text = "الرقعة الفاتحة",
              onClick = { onToggleDarkTheme(false) },
              icon = Icons.Rounded.LightMode,
              containerColor = if (!prefs.isDarkTheme) palette.brassGold else palette.lockedSurface,
              bevelColor = if (!prefs.isDarkTheme) palette.brassGoldBevel else palette.inkOutline,
              contentColor = if (!prefs.isDarkTheme) palette.onGold else palette.textSecondary,
              testTag = "theme_light_button",
              modifier = Modifier.weight(1f)
            )
          }
        }

        // Sound & Reduced Motion switches
        BevelCard {
          SettingSwitchRow(
            icon = Icons.AutoMirrored.Rounded.VolumeUp,
            title = "المؤثرات الصوتية والاهتزاز",
            subtitle = "تفعيل أصوات الحروف والمكافآت",
            checked = prefs.isSfxEnabled,
            onCheckedChange = onToggleSfx,
            testTag = "settings_sfx_switch"
          )
          Spacer(Modifier.height(10.dp))
          SettingSwitchRow(
            icon = Icons.Rounded.SlowMotionVideo,
            title = "تقليل الحركة (Accessibility)",
            subtitle = "تهدئة اهتزازات وحركات الشخصية",
            checked = prefs.isReducedMotion,
            onCheckedChange = onToggleReducedMotion,
            testTag = "settings_reduced_motion_switch"
          )
          Spacer(Modifier.height(10.dp))
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Translate, null, tint = palette.brassGold, modifier = Modifier.size(22.dp))
            Column {
              Text("اتجاه الواجهة", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
              Text("العربية (RTL)", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
          }
        }

        // Privacy & Rate
        BevelCard(onClick = { showPrivacy = true }, testTag = "settings_privacy_row") {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Shield, null, tint = palette.primaryTeal)
            Column(modifier = Modifier.weight(1f)) {
              Text("سياسة الخصوصية وأمان البيانات", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
              Text("يعمل التطبيق محلياً دون إرسال بيانات شخصية", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
          }
        }

        BevelCard(
          onClick = {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}"))
            runCatching { context.startActivity(intent) }
          },
          testTag = "settings_rate_row"
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Star, null, tint = palette.brassGold)
            Text("قيّم لبيب على متجر Google Play", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
          }
        }

        Spacer(Modifier.height(4.dp))
        Text(
          text = "Egyphs Entertainment\ncom.egyphs.labeeb · v2.1.0 (SDK 36)",
          style = MaterialTheme.typography.labelSmall,
          color = palette.textSecondary,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
      }
    }
  }

  if (showPrivacy) {
    AlertDialog(
      onDismissRequest = { showPrivacy = false },
      containerColor = palette.cardSurface,
      title = { Text("سياسة الخصوصية", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary) },
      text = {
        Text(
          "يحفظ «لبيب: ألغاز وأمثال» تقدمك ورصيد عملاتك وإعداداتك محلياً على جهازك باستخدام Room وDataStore فقط، ولا يتطلب إنشاء حساب أو تسجيل دخول. لا توجد إعلانات تلقائية أو أذونات تخزين واسعة.",
          style = MaterialTheme.typography.bodyMedium,
          color = palette.textSecondary
        )
      },
      confirmButton = {
        TextButton(onClick = { showPrivacy = false }) {
          Text("حسناً", color = palette.accentGoldText, fontFamily = NotoKufiFontFamily)
        }
      }
    )
  }
}

@Composable
private fun SettingSwitchRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String
) {
  val palette = LocalDiwanPalette.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onCheckedChange(!checked) },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Icon(icon, null, tint = palette.brassGold, modifier = Modifier.size(22.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
      colors = SwitchDefaults.colors(
        checkedThumbColor = palette.onGold,
        checkedTrackColor = palette.brassGold
      )
    )
  }
}
