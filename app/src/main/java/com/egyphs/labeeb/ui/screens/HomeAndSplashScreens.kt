package com.egyphs.labeeb.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egyphs.labeeb.R
import com.egyphs.labeeb.data.model.RewardCurve
import com.egyphs.labeeb.data.model.ScholarRank
import com.egyphs.labeeb.data.model.UserPreferences
import com.egyphs.labeeb.ui.components.BevelButton
import com.egyphs.labeeb.ui.components.BevelCard
import com.egyphs.labeeb.ui.components.CoinPill
import com.egyphs.labeeb.ui.components.DiwanBackground
import com.egyphs.labeeb.ui.components.ModePill
import com.egyphs.labeeb.ui.components.StreakPill
import com.egyphs.labeeb.ui.theme.LocalDiwanPalette
import com.egyphs.labeeb.ui.theme.LocalReducedMotion
import com.egyphs.labeeb.ui.theme.NotoKufiFontFamily
import com.egyphs.labeeb.ui.theme.RobotoNumericFontFamily
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(totalLevels: Int, onFinished: () -> Unit) {
  val palette = LocalDiwanPalette.current
  LaunchedEffect(Unit) {
    delay(800L)
    onFinished()
  }
  DiwanBackground {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Box(
        modifier = Modifier
          .size(164.dp)
          .clip(RoundedCornerShape(36.dp))
          .border(3.dp, palette.brassGold, RoundedCornerShape(36.dp))
      ) {
        Image(
          painter = painterResource(id = R.drawable.labeeb_scholar_emblem),
          contentDescription = "لبيب",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
      }
      Spacer(Modifier.height(22.dp))
      Text(
        text = "لبيب: ألغاز وأمثال",
        style = MaterialTheme.typography.displayLarge,
        color = palette.accentGoldText,
        textAlign = TextAlign.Center
      )
      Spacer(Modifier.height(8.dp))
      Text(
        text = "أمين الديوان يفتح لك خزانة $totalLevels لغزاً عربياً",
        style = MaterialTheme.typography.bodyLarge,
        color = palette.textSecondary,
        textAlign = TextAlign.Center
      )
      Spacer(Modifier.height(28.dp))
      Surface(
        shape = RoundedCornerShape(50),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder)
      ) {
        Text(
          text = "Egyphs Entertainment",
          style = MaterialTheme.typography.labelMedium.copy(fontFamily = RobotoNumericFontFamily),
          color = palette.textSecondary,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
      }
    }
  }
}

@Composable
fun HomeScreen(
  prefs: UserPreferences,
  solvedCount: Int,
  totalLevels: Int,
  dailySolvedToday: Boolean,
  dailyGiftAvailable: Boolean,
  onClaimDailyGift: () -> Unit,
  onPlayContinue: (Int) -> Unit,
  onOpenLevelMap: () -> Unit,
  onOpenChapters: () -> Unit,
  onOpenArcade: () -> Unit,
  onOpenDaily: () -> Unit,
  onOpenShop: () -> Unit,
  onOpenSettings: () -> Unit
) {
  val palette = LocalDiwanPalette.current
  val nextLevel = prefs.lastPlayedLevelDisplay.coerceIn(1, totalLevels.coerceAtLeast(1))
  val rank = prefs.scholarRank
  val rankProgress = ScholarRank.progressInRank(prefs.totalXp)
  var showRankDialog by remember { mutableStateOf(false) }

  val reducedMotion = LocalReducedMotion.current
  val infinite = rememberInfiniteTransition(label = "hero_pulse")
  val bobOffset by infinite.animateFloat(
    initialValue = 0f,
    targetValue = if (reducedMotion) 0f else -4f,
    animationSpec = infiniteRepeatable(
      animation = tween(1600, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "bob"
  )

  DiwanBackground {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Top status bar with BiDi-consistent Coin & Streak counters
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        CoinPill(coins = prefs.coins)
        StreakPill(streak = prefs.winStreak)
        Spacer(Modifier.weight(1f))
        Surface(
          shape = RoundedCornerShape(50),
          color = palette.cardSurface,
          border = BorderStroke(1.dp, palette.primaryTeal.copy(alpha = 0.65f))
        ) {
          Text(
            text = "${prefs.totalXp} XP",
            style = MaterialTheme.typography.labelMedium.copy(
              fontFamily = RobotoNumericFontFamily,
              fontFeatureSettings = "tnum"
            ),
            color = palette.primaryTeal,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
          )
        }
        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier
            .testTag("home_settings_button")
            .background(palette.cardSurface, CircleShape)
            .border(1.5.dp, palette.cardBorder, CircleShape)
        ) {
          Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = "الإعدادات",
            tint = palette.textPrimary,
            modifier = Modifier.size(22.dp)
          )
        }
      }

      // Hero banner card: clean full-bleed artwork (NO overlapping text over baked Arabic logo!)
      BevelCard(
        containerColor = if (palette.isDark) Color(0xFF132D32) else Color(0xFFFFF8E8),
        borderColor = palette.brassGold.copy(alpha = 0.7f),
        cornerRadius = 22.dp
      ) {
        Image(
          painter = painterResource(id = R.drawable.labeeb_hero_banner),
          contentDescription = "لبيب: ألغاز وأمثال — أمين الديوان",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(14.dp))
        )
        Spacer(Modifier.height(10.dp))
        // Dedicated non-overlapping status & Scholar Rank ribbon BELOW artwork
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Surface(
            onClick = { showRankDialog = true },
            shape = RoundedCornerShape(50),
            color = palette.brassGold,
            border = BorderStroke(1.dp, palette.brassGoldBevel),
            modifier = Modifier.testTag("home_rank_pill")
          ) {
            Text(
              text = "${rank.titleAr} · مستوى ${rank.ordinal + 1}",
              style = MaterialTheme.typography.labelMedium,
              color = palette.onGold,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
          }
          Text(
            text = "أهلاً يا بطل · $totalLevels لغزاً",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            maxLines = 1,
            modifier = Modifier.weight(1f)
          )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
          progress = { rankProgress },
          color = palette.brassGold,
          trackColor = palette.slotInset,
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
        )
      }

      // Primary Play CTA
      BevelButton(
        text = if (solvedCount == 0) "ابدأ الرحلة — مستوى 1" else "تابع اللعب — مستوى $nextLevel",
        onClick = { onPlayContinue(nextLevel) },
        icon = Icons.Rounded.PlayArrow,
        containerColor = palette.primaryTeal,
        bevelColor = palette.primaryTealBevel,
        contentColor = Color.White,
        minHeight = 56.dp,
        testTag = "home_play_button",
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer { translationY = bobOffset }
      )

      // Dedicated Levels Map entry button («خريطة المستويات»)
      BevelButton(
        text = "خريطة المستويات · ${RewardCurve.formatRatioLtr(solvedCount, totalLevels)}",
        onClick = onOpenLevelMap,
        icon = Icons.Rounded.Map,
        containerColor = palette.brassGold,
        bevelColor = palette.brassGoldBevel,
        contentColor = palette.onGold,
        minHeight = 52.dp,
        testTag = "home_levels_map_button",
        modifier = Modifier.fillMaxWidth()
      )

      // Daily Proverb card
      BevelCard(
        onClick = onOpenDaily,
        containerColor = if (palette.isDark) Color(0xFF28200F) else Color(0xFFFFF1CE),
        borderColor = palette.brassGold,
        bevelColor = palette.brassGoldBevel,
        testTag = "home_daily_card"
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
              .background(palette.brassGold),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.WbSunny,
              contentDescription = null,
              tint = palette.onGold,
              modifier = Modifier.size(26.dp)
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = "مثل لبيب اليومي",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
              )
              if (dailySolvedToday) {
                Surface(shape = RoundedCornerShape(50), color = palette.success) {
                  Text(
                    text = "مكتمل",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                  )
                }
              }
            }
            Text(
              text = if (dailySolvedToday) "عُد لاحقاً للحفاظ على سلسلتك اليومية" else "لغز اليوم بدون إنترنت — حتى +50 عملة",
              style = MaterialTheme.typography.bodyMedium,
              color = palette.textSecondary
            )
          }
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = palette.accentGoldText,
            modifier = Modifier.size(22.dp)
          )
        }
      }

      // P1-5: Free Daily Diwan Login Gift (+25 coins, guaranteed offline coin recovery path)
      if (dailyGiftAvailable) {
        BevelCard(
          onClick = onClaimDailyGift,
          containerColor = if (palette.isDark) Color(0xFF1A3122) else Color(0xFFE7F6EC),
          borderColor = palette.success,
          bevelColor = palette.successBevel,
          testTag = "home_daily_gift_card"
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
                .background(palette.success),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Rounded.CardGiftcard,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(26.dp)
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "مكافأة الدخول اليومي",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
              )
              Text(
                text = "استلم +25 عملة مجاناً — متاحة كل يوم بدون إنترنت",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
              )
            }
            Surface(shape = RoundedCornerShape(50), color = palette.success) {
              Text(
                text = "+25",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = RobotoNumericFontFamily),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
              )
            }
          }
        }
      }

      // 6 Arabic Arcade Modes Hub CTA
      BevelCard(
        onClick = onOpenArcade,
        containerColor = if (palette.isDark) Color(0xFF153841) else Color(0xFFE4F4F1),
        borderColor = palette.primaryTeal,
        bevelColor = palette.primaryTealBevel,
        testTag = "home_arcade_card"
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
              .background(palette.primaryTeal),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.SportsEsports,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(26.dp)
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "ألعاب لبيب (4 أوضاع)",
              style = MaterialTheme.typography.titleMedium,
              color = palette.textPrimary
            )
            Text(
              text = "مطر الأمثال · ثعبان الجذور · قافلة التشكيل · صائد الجذور",
              style = MaterialTheme.typography.bodyMedium,
              color = palette.textSecondary,
              maxLines = 2
            )
          }
        }
      }

      // Secondary row: Chapters & Shop with BiDi-safe ratio display (`3 / N`, never `N / 3`)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        BevelCard(
          onClick = onOpenChapters,
          testTag = "home_chapters_card",
          modifier = Modifier.weight(1f)
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Icon(
              imageVector = Icons.Rounded.Map,
              contentDescription = null,
              tint = palette.accentGoldText,
              modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
              text = "الألغاز",
              style = MaterialTheme.typography.titleMedium.copy(fontFamily = NotoKufiFontFamily),
              color = palette.textPrimary
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
              Text(
                text = RewardCurve.formatRatioLtr(solvedCount, totalLevels),
                style = MaterialTheme.typography.labelLarge.copy(
                  fontFamily = RobotoNumericFontFamily,
                  fontFeatureSettings = "tnum"
                ),
                color = palette.accentGoldText
              )
            }
          }
        }
        BevelCard(
          onClick = onOpenShop,
          testTag = "home_shop_card",
          modifier = Modifier.weight(1f)
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Icon(
              imageVector = Icons.Rounded.Redeem,
              contentDescription = null,
              tint = palette.accentGoldText,
              modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
              text = "المتجر",
              style = MaterialTheme.typography.titleMedium.copy(fontFamily = NotoKufiFontFamily),
              color = palette.textPrimary
            )
            Text(
              text = "باقات العملات",
              style = MaterialTheme.typography.bodyMedium,
              color = palette.textSecondary
            )
          }
        }
      }

      Spacer(Modifier.height(4.dp))
      Text(
        text = "Egyphs Entertainment · v2.1.0",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
        color = palette.textSecondary.copy(alpha = 0.7f),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
      )
      Spacer(Modifier.height(8.dp))
    }
  }

  if (showRankDialog) {
    val nextRank = ScholarRank.entries.firstOrNull { it.ordinal == rank.ordinal + 1 }
    AlertDialog(
      onDismissRequest = { showRankDialog = false },
      containerColor = palette.cardSurface,
      title = {
        Text(
          text = "رتبة الديوان: ${rank.titleAr}",
          style = MaterialTheme.typography.titleLarge,
          color = palette.textPrimary
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = if (nextRank != null) {
              "نقاط خبرتك الحالية: ${prefs.totalXp} XP · متبقٍ ${nextRank.minXp - prefs.totalXp} XP للوصول إلى «${nextRank.titleAr}»."
            } else {
              "بلغت أعلى رتبة في الديوان بنقاط خبرة ${prefs.totalXp} XP!"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
          )
          Spacer(Modifier.height(4.dp))
          ScholarRank.entries.forEach { tier ->
            val current = tier == rank
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (current) palette.brassGold.copy(alpha = 0.22f) else palette.slotInset)
                .padding(horizontal = 10.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "مستوى ${tier.ordinal + 1}: ${tier.titleAr}",
                style = MaterialTheme.typography.labelLarge,
                color = if (current) palette.accentGoldText else palette.textPrimary
              )
              Text(
                text = "${tier.minXp} XP",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = RobotoNumericFontFamily),
                color = palette.textSecondary
              )
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showRankDialog = false }) {
          Text("فهمت", color = palette.accentGoldText, fontFamily = NotoKufiFontFamily)
        }
      }
    )
  }
}
