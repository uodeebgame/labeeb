package com.egyphs.labeeb.ui.arcade

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.egyphs.labeeb.data.local.ArcadeScoreEntity
import com.egyphs.labeeb.data.model.ArcadeModeId
import com.egyphs.labeeb.ui.components.BevelButton
import com.egyphs.labeeb.ui.components.BevelCard
import com.egyphs.labeeb.ui.components.DiwanBackground
import com.egyphs.labeeb.ui.components.DiwanTopBar
import com.egyphs.labeeb.ui.components.ModePill
import com.egyphs.labeeb.ui.theme.LocalDiwanPalette
import com.egyphs.labeeb.ui.theme.RobotoNumericFontFamily

@Composable
fun ArcadeHubScreen(
  scores: Map<String, ArcadeScoreEntity>,
  coins: Int,
  onSelectMode: (ArcadeModeId) -> Unit,
  onBack: () -> Unit
) {
  val palette = LocalDiwanPalette.current
  DiwanBackground {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
      DiwanTopBar(title = "ألعاب لبيب", coins = coins, onBack = onBack)
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        item {
          Text(
            text = "4 أوضاع سريعة تشارك نفس المعجم العربي والعملات وتعمل بدون إنترنت",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
          )
        }
        items(ArcadeModeId.ACTIVE_MODES, key = { it.key }) { mode ->
          val score = scores[mode.key]
          val icon = when (mode) {
            ArcadeModeId.PROVERB_RAIN -> Icons.Rounded.WaterDrop
            ArcadeModeId.ROOT_SNAKE -> Icons.Rounded.LinearScale
            ArcadeModeId.LETTER_COLLAPSE -> Icons.Rounded.GridView
            ArcadeModeId.TASHKEEL_CARAVAN -> Icons.Rounded.AutoAwesome
            ArcadeModeId.BLENDED_TRAIN -> Icons.Rounded.Train
            ArcadeModeId.ROOT_HUNTER -> Icons.Rounded.Bolt
          }
          // Per-game thematic color (never difficulty-based)
          val accent = when (mode) {
            ArcadeModeId.PROVERB_RAIN -> Color(0xFF1E8878)
            ArcadeModeId.ROOT_SNAKE -> palette.brassGold
            ArcadeModeId.TASHKEEL_CARAVAN -> palette.success
            ArcadeModeId.ROOT_HUNTER -> palette.crimson
            ArcadeModeId.LETTER_COLLAPSE, ArcadeModeId.BLENDED_TRAIN -> palette.primaryTeal
          }
          val iconTint = if (accent == palette.brassGold) palette.onGold else Color.White
          val accentText = if (accent == palette.brassGold) palette.accentGoldText else accent

          BevelCard(
            onClick = { onSelectMode(mode) },
            borderColor = accent.copy(alpha = 0.78f),
            testTag = "arcade_mode_${mode.key}"
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(52.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(accent),
                contentAlignment = Alignment.Center
              ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(28.dp))
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(mode.titleAr, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(mode.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.18f)) {
                    Text(
                      text = mode.moodAr,
                      style = MaterialTheme.typography.labelSmall,
                      color = accentText,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                  }
                  Surface(shape = RoundedCornerShape(50), color = palette.slotInset) {
                    Text(
                      text = "الأعلى: ${score?.highScore ?: 0}",
                      style = MaterialTheme.typography.labelSmall,
                      color = palette.accentGoldText,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                  }
                  Surface(shape = RoundedCornerShape(50), color = palette.slotInset) {
                    Text(
                      text = "سلسلة: ${score?.bestStreak ?: 0}",
                      style = MaterialTheme.typography.labelSmall,
                      color = palette.textSecondary,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                  }
                }
              }
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "العب",
                tint = accentText,
                modifier = Modifier.size(28.dp)
              )
            }
          }
        }
        item { Spacer(Modifier.height(16.dp)) }
      }
    }
  }
}

@Composable
fun AnchoredHeartsRow(
  lives: Int,
  maxLives: Int = 3,
  modifier: Modifier = Modifier
) {
  val palette = LocalDiwanPalette.current
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = palette.cardSurface,
    border = BorderStroke(1.dp, palette.crimson.copy(alpha = 0.7f))
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      for (i in 0 until maxLives) {
        val active = i < lives
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
          Icon(
            imageVector = if (active) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (active) "قلب نشط" else "قلب مفقود",
            tint = if (active) palette.crimson else palette.textSecondary.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }
  }
}

@Composable
fun ArcadeHudStrip(
  score: Int,
  streak: Int,
  lives: Int,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    ModePill("النقاط: $score", LocalDiwanPalette.current.primaryTeal)
    ModePill("سلسلة ×$streak", LocalDiwanPalette.current.brassGold, LocalDiwanPalette.current.onGold)
    Spacer(Modifier.weight(1f))
    AnchoredHeartsRow(lives = lives)
  }
}

@Composable
fun ArcadePowerUpDock(
  mode: ArcadeModeId,
  coins: Int,
  onPrimary: () -> Unit,
  onSecondary: (() -> Unit)? = null,
  primaryActive: Boolean = false,
  secondaryActive: Boolean = false
) {
  val palette = LocalDiwanPalette.current
  val canAfford = coins >= mode.powerUpCost
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    BevelButton(
      text = "${mode.powerUpPrimaryAr} (${mode.powerUpCost})",
      onClick = onPrimary,
      enabled = canAfford && !primaryActive,
      containerColor = if (primaryActive) palette.success else palette.brassGold,
      bevelColor = if (primaryActive) palette.successBevel else palette.brassGoldBevel,
      contentColor = if (primaryActive) Color.White else palette.onGold,
      testTag = "powerup_primary_${mode.key}",
      minHeight = 48.dp,
      modifier = Modifier.weight(1f)
    )
    if (mode.powerUpSecondaryAr != null && onSecondary != null) {
      BevelButton(
        text = "${mode.powerUpSecondaryAr} (${mode.powerUpCost})",
        onClick = onSecondary,
        enabled = canAfford && !secondaryActive,
        containerColor = if (secondaryActive) palette.success else palette.cardSurface,
        bevelColor = if (secondaryActive) palette.successBevel else palette.cardBevel,
        contentColor = if (secondaryActive) Color.White else palette.textPrimary,
        testTag = "powerup_secondary_${mode.key}",
        minHeight = 48.dp,
        modifier = Modifier.weight(1f)
      )
    }
  }
}

@Composable
fun ArcadeResultOverlay(
  mode: ArcadeModeId,
  score: Int,
  bestStreak: Int,
  bonusCoins: Int,
  onReplay: () -> Unit,
  onExit: () -> Unit
) {
  val palette = LocalDiwanPalette.current
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Icon(Icons.Rounded.EmojiEvents, null, tint = palette.accentGoldText, modifier = Modifier.size(64.dp))
    Spacer(Modifier.height(10.dp))
    Text(
      text = "انتهت جولة ${mode.titleAr}!",
      style = MaterialTheme.typography.headlineMedium,
      color = palette.accentGoldText,
      textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(14.dp))
    BevelCard(containerColor = palette.board, borderColor = palette.boardBorder) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text("النقاط", style = MaterialTheme.typography.labelMedium, color = palette.boardBorder)
          Text(
            "$score",
            style = MaterialTheme.typography.headlineMedium.copy(
              fontFamily = RobotoNumericFontFamily,
              fontWeight = FontWeight.Bold
            ),
            color = palette.onBoard
          )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text("أفضل سلسلة", style = MaterialTheme.typography.labelMedium, color = palette.boardBorder)
          Text(
            "$bestStreak",
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = RobotoNumericFontFamily),
            color = palette.onBoard
          )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text("مكافأة", style = MaterialTheme.typography.labelMedium, color = palette.boardBorder)
          Text(
            "+$bonusCoins",
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = RobotoNumericFontFamily),
            color = palette.success
          )
        }
      }
    }
    Spacer(Modifier.height(18.dp))
    BevelButton(
      text = "العب مرة أخرى",
      onClick = onReplay,
      containerColor = palette.primaryTeal,
      bevelColor = palette.primaryTealBevel,
      modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(10.dp))
    BevelButton(
      text = "العودة لألعاب لبيب",
      onClick = onExit,
      containerColor = palette.cardSurface,
      bevelColor = palette.cardBevel,
      contentColor = palette.textPrimary,
      modifier = Modifier.fillMaxWidth()
    )
  }
}
