package com.egyphs.labeeb.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.egyphs.labeeb.data.local.LevelProgressEntity
import com.egyphs.labeeb.data.model.EndlessPack
import com.egyphs.labeeb.data.model.PuzzleRecord
import com.egyphs.labeeb.data.model.RewardCurve
import com.egyphs.labeeb.data.model.diwanChapters
import com.egyphs.labeeb.ui.components.BevelCard
import com.egyphs.labeeb.ui.components.DiwanBackground
import com.egyphs.labeeb.ui.components.DiwanTopBar
import com.egyphs.labeeb.ui.components.ModePill
import com.egyphs.labeeb.ui.theme.LocalDiwanPalette
import com.egyphs.labeeb.ui.theme.RobotoNumericFontFamily

@Composable
fun ChapterMapScreen(
  puzzles: List<PuzzleRecord>,
  endlessPacks: List<EndlessPack>,
  progressMap: Map<Int, LevelProgressEntity>,
  claimedMilestones: Set<Int>,
  coins: Int,
  onSelectLevel: (Int) -> Unit,
  onSelectEndlessPack: (String) -> Unit,
  onBack: () -> Unit
) {
  val palette = LocalDiwanPalette.current
  val solvedCount = progressMap.values.count { it.solved }
  val labeebSolvedCount = progressMap.values.count { !it.solved && it.solvedByLabeeb }
  val maxUnlockedDisplay = remember(progressMap, puzzles) {
    computeMaxUnlockedDisplay(puzzles, progressMap)
  }
  val chapters = remember(puzzles.size) { diwanChapters(puzzles.size) }
  var selectedChapterId by remember(chapters) {
    mutableIntStateOf(chapters.firstOrNull { maxUnlockedDisplay in it.startDisplay..it.endDisplay }?.id ?: 1)
  }
  val activeChapter = chapters.firstOrNull { it.id == selectedChapterId } ?: chapters.first()
  val chapterPuzzles = remember(puzzles, activeChapter) {
    puzzles.filter { it.displayNumber in activeChapter.startDisplay..activeChapter.endDisplay }
  }
  val rows = remember(chapterPuzzles) { chapterPuzzles.chunked(5) }
  val overallProgress = if (puzzles.isEmpty()) 0f else solvedCount.toFloat() / puzzles.size

  DiwanBackground {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
      DiwanTopBar(title = "الألغاز", coins = coins, onBack = onBack)

      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        item {
          BevelCard {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "تقدّمك مع لبيب",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
              )
              Text(
                text = "${RewardCurve.formatRatioLtr(solvedCount, puzzles.size)} (${(overallProgress * 100).toInt()}%)",
                style = MaterialTheme.typography.labelLarge.copy(
                  fontFamily = RobotoNumericFontFamily,
                  fontFeatureSettings = "tnum"
                ),
                color = palette.accentGoldText
              )
            }
            if (labeebSolvedCount > 0) {
              Spacer(Modifier.height(4.dp))
              Text(
                text = "محلول بلبيب (لا يُحتسب في الإحصائية): $labeebSolvedCount",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
              )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
              progress = { overallProgress },
              color = palette.brassGold,
              trackColor = palette.slotInset,
              modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
            )
          }
        }

        // Chapter filter pills
        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(chapters) { ch ->
              val selected = ch.id == selectedChapterId
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) palette.primaryTeal else palette.cardSurface,
                border = BorderStroke(
                  1.5.dp,
                  if (selected) palette.brassGold else palette.cardBorder
                ),
                modifier = Modifier
                  .testTag("chapter_tab_${ch.id}")
                  .clickable { selectedChapterId = ch.id }
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                  Text(
                    text = ch.titleAr,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) Color.White else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = "${RewardCurve.formatRangeLtr(ch.startDisplay, ch.endDisplay)} · ${ch.tier.titleAr}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Color(0xFFFFE7B3) else palette.textSecondary
                  )
                }
              }
            }
          }
        }

        item {
          Text(
            text = "${activeChapter.titleAr} — ${activeChapter.subtitleAr}",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
          )
        }

        // 5 tiles per row (`tilesInRow = 5`) with milestone chest row indicator every 10 levels
        items(rows) { rowItems ->
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              rowItems.forEach { puzzle ->
                val prog = progressMap[puzzle.id]
                val solved = prog?.solved == true
                val solvedByLabeeb = !solved && prog?.solvedByLabeeb == true
                val unlocked = puzzle.displayNumber <= maxUnlockedDisplay
                val isCurrent = puzzle.displayNumber == maxUnlockedDisplay && !solved && !solvedByLabeeb
                val isMilestone = puzzle.displayNumber % 10 == 0
                val chestClaimed = puzzle.displayNumber in claimedMilestones

                LevelTileCell(
                  displayNumber = puzzle.displayNumber,
                  solved = solved,
                  solvedByLabeeb = solvedByLabeeb,
                  stars = prog?.stars ?: 0,
                  unlocked = unlocked,
                  isCurrent = isCurrent,
                  isMilestone = isMilestone,
                  chestClaimed = chestClaimed,
                  onClick = { if (unlocked) onSelectLevel(puzzle.displayNumber) },
                  modifier = Modifier.weight(1f)
                )
              }
              repeat(5 - rowItems.size) {
                Spacer(Modifier.weight(1f))
              }
            }
          }
        }

        if (endlessPacks.isNotEmpty()) {
          item {
            Spacer(Modifier.height(6.dp))
            Text(
              text = "حزم الإتقان اللا نهائية (متجددة)",
              style = MaterialTheme.typography.titleMedium,
              color = palette.accentGoldText
            )
          }
          items(endlessPacks) { pack ->
            BevelCard(
              onClick = { onSelectEndlessPack(pack.packId) },
              borderColor = palette.brassGold.copy(alpha = 0.65f),
              testTag = "endless_pack_${pack.packId}"
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(pack.titleAr, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                  Text(pack.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
                ModePill("${pack.items.size} تحدّياً", palette.primaryTeal)
              }
            }
          }
        }

        item { Spacer(Modifier.height(16.dp)) }
      }
    }
  }
}

@Composable
private fun LevelTileCell(
  displayNumber: Int,
  solved: Boolean,
  solvedByLabeeb: Boolean,
  stars: Int,
  unlocked: Boolean,
  isCurrent: Boolean,
  isMilestone: Boolean,
  chestClaimed: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalDiwanPalette.current
  val bgColor = when {
    solved -> palette.success
    solvedByLabeeb -> palette.cardSurface
    isCurrent -> palette.brassGold
    unlocked -> palette.primaryTeal
    else -> palette.lockedSurface
  }
  val bevelColor = when {
    solved -> palette.successBevel
    solvedByLabeeb -> palette.brassGoldBevel
    isCurrent -> palette.brassGoldBevel
    unlocked -> palette.primaryTealBevel
    else -> palette.inkOutline
  }
  val fgColor = when {
    isCurrent -> palette.onGold
    solvedByLabeeb -> palette.textPrimary
    unlocked -> Color.White
    else -> palette.textSecondary
  }

  Box(
    modifier = modifier
      .aspectRatio(0.95f)
      .testTag("level_tile_$displayNumber")
      .clickable(enabled = unlocked, onClick = onClick)
  ) {
    Box(
      modifier = Modifier
        .matchParentSize()
        .padding(top = 4.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(bevelColor)
    )
    Column(
      modifier = Modifier
        .matchParentSize()
        .padding(bottom = 4.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(bgColor)
        .border(
          width = if (isMilestone) 2.dp else 1.2.dp,
          color = if (isMilestone && !chestClaimed) palette.brassGold else palette.inkOutline.copy(alpha = 0.45f),
          shape = RoundedCornerShape(14.dp)
        )
        .padding(4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      if (!unlocked) {
        Icon(
          imageVector = if (isMilestone) Icons.Rounded.CardGiftcard else Icons.Rounded.Lock,
          contentDescription = "مقفل",
          tint = palette.textSecondary,
          modifier = Modifier.size(18.dp)
        )
      } else if (solved) {
        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
          repeat(3) { idx ->
            Icon(
              imageVector = Icons.Rounded.Star,
              contentDescription = null,
              tint = if (idx < stars) palette.brassGold else Color.White.copy(alpha = 0.3f),
              modifier = Modifier.size(12.dp)
            )
          }
        }
      } else if (solvedByLabeeb) {
        Icon(
          imageVector = Icons.Rounded.Psychology,
          contentDescription = "محلول بلبيب",
          tint = palette.brassGold,
          modifier = Modifier.size(16.dp)
        )
      } else if (isCurrent) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = "العب الآن",
          tint = fgColor,
          modifier = Modifier.size(18.dp)
        )
      } else if (isMilestone && !chestClaimed) {
        Icon(
          imageVector = Icons.Rounded.CardGiftcard,
          contentDescription = "صندوق مكافأة +50",
          tint = palette.brassGold,
          modifier = Modifier.size(16.dp)
        )
      }
      Text(
        text = displayNumber.toString(),
        style = MaterialTheme.typography.titleMedium.copy(
          fontFamily = RobotoNumericFontFamily,
          fontWeight = FontWeight.Bold,
          fontFeatureSettings = "tnum"
        ),
        color = fgColor
      )
    }
  }
}
