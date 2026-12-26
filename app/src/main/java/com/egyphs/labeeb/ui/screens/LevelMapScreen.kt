package com.egyphs.labeeb.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egyphs.labeeb.BuildConfig
import com.egyphs.labeeb.data.local.LevelProgressEntity
import com.egyphs.labeeb.data.model.CampaignMechanic
import com.egyphs.labeeb.data.model.PuzzleRecord
import com.egyphs.labeeb.data.model.RewardCurve
import com.egyphs.labeeb.ui.components.BevelCard
import com.egyphs.labeeb.ui.components.DiwanBackground
import com.egyphs.labeeb.ui.components.DiwanTopBar
import com.egyphs.labeeb.ui.theme.LocalDiwanPalette
import com.egyphs.labeeb.ui.theme.RobotoNumericFontFamily
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun computeMaxUnlockedDisplay(
  puzzles: List<PuzzleRecord>,
  progressMap: Map<Int, LevelProgressEntity>
): Int {
  val total = puzzles.size.coerceAtLeast(1)
  val highestReached = puzzles
    .filter { progressMap[it.id]?.let { p -> p.solved || p.solvedByLabeeb } == true }
    .maxOfOrNull { it.displayNumber } ?: 0
  return (highestReached + 1).coerceIn(1, total)
}

fun resolveMapUnlockedDisplay(
  realMaxUnlocked: Int,
  totalLevels: Int,
  isDebugBuild: Boolean,
  debugUnlockAll: Boolean
): Int = if (isDebugBuild && debugUnlockAll) {
  totalLevels.coerceAtLeast(realMaxUnlocked)
} else {
  realMaxUnlocked
}

fun fastScrollTargetIndex(fraction: Float, totalItems: Int): Int {
  if (totalItems <= 1) return 0
  return (fraction.coerceIn(0f, 1f) * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
}

private fun shortMechanicLabel(mechanic: CampaignMechanic): String = when (mechanic) {
  CampaignMechanic.LETTERS -> "كلمات"
  CampaignMechanic.RAIN -> "مطر"
  CampaignMechanic.HUNTER -> "صائد"
  CampaignMechanic.CARAVAN -> "قافلة"
  CampaignMechanic.SNAKE -> "ثعبان"
}

private fun mechanicAccentColor(mechanic: CampaignMechanic, isDark: Boolean): Color = when (mechanic) {
  CampaignMechanic.LETTERS -> if (isDark) Color(0xFF93D9C4) else Color(0xFF0E6854)
  CampaignMechanic.RAIN -> if (isDark) Color(0xFF69C9FF) else Color(0xFF0D5C8A)
  CampaignMechanic.HUNTER -> if (isDark) Color(0xFFFFB76B) else Color(0xFF9E4F00)
  CampaignMechanic.CARAVAN -> if (isDark) Color(0xFFE7A9FF) else Color(0xFF6E2C8E)
  CampaignMechanic.SNAKE -> if (isDark) Color(0xFFA8EB8C) else Color(0xFF2D6E1B)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LevelMapScreen(
  puzzles: List<PuzzleRecord>,
  progressMap: Map<Int, LevelProgressEntity>,
  claimedMilestones: Set<Int>,
  coins: Int,
  onSelectLevel: (Int) -> Unit,
  onBack: () -> Unit,
  debugUnlockAll: Boolean = false,
  onToggleDebugUnlockAll: () -> Unit = {},
  isDebugBuild: Boolean = BuildConfig.DEBUG
) {
  val palette = LocalDiwanPalette.current
  val haptic = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()
  val gridState = rememberLazyGridState()
  val solvedCount = remember(progressMap) { progressMap.values.count { it.solved } }
  val realMaxUnlockedDisplay = remember(progressMap, puzzles) {
    computeMaxUnlockedDisplay(puzzles, progressMap)
  }
  val totalLevels = puzzles.size
  val isTestModeActive = isDebugBuild && debugUnlockAll
  val maxUnlockedDisplay = resolveMapUnlockedDisplay(
    realMaxUnlocked = realMaxUnlockedDisplay,
    totalLevels = totalLevels,
    isDebugBuild = isDebugBuild,
    debugUnlockAll = debugUnlockAll
  )
  val overallProgress = if (totalLevels == 0) 0f else solvedCount.toFloat() / totalLevels

  val jumpMarks = remember(totalLevels, maxUnlockedDisplay) {
    buildList {
      add(1)
      listOf(100, 200, 300, 400, 500).forEach { if (it < totalLevels) add(it) }
      if (totalLevels > 1) add(totalLevels)
    }.distinct()
  }

  var lockedNotice by remember { mutableStateOf<String?>(null) }
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubFraction by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(lockedNotice) {
    if (lockedNotice != null) {
      delay(2200L)
      lockedNotice = null
    }
  }

  // Start scrolled near the player's actual unlocked frontier if they've progressed past level 25
  LaunchedEffect(totalLevels) {
    if (realMaxUnlockedDisplay > 25 && totalLevels > 0) {
      val initialIdx = (realMaxUnlockedDisplay - 6).coerceIn(0, totalLevels - 1)
      gridState.scrollToItem(initialIdx)
    }
  }

  val gridScrollFraction by remember(puzzles.size) {
    derivedStateOf {
      val maxIndex = (puzzles.size - 1).coerceAtLeast(1)
      (gridState.firstVisibleItemIndex.toFloat() / maxIndex).coerceIn(0f, 1f)
    }
  }
  val activeFraction = if (isScrubbing) scrubFraction else gridScrollFraction
  val previewIndex = fastScrollTargetIndex(activeFraction, puzzles.size)
  val previewPuzzle = puzzles.getOrNull(previewIndex)

  DiwanBackground {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
      DiwanTopBar(title = "خريطة المستويات", coins = coins, onBack = onBack)

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        BevelCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text(
                  text = "خريطة الرحلة ($totalLevels مستوى)",
                  style = MaterialTheme.typography.titleMedium,
                  color = palette.textPrimary
                )
                if (isTestModeActive) {
                  Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.crimson.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, palette.crimson),
                    modifier = Modifier.testTag("level_map_debug_badge")
                  ) {
                    Text(
                      text = "وضع الاختبار",
                      style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                      color = palette.crimson,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                  }
                }
              }
              Text(
                text = if (isTestModeActive) {
                  "جميع المستويات الـ $totalLevels مفتوحة مؤقتاً للاختبار"
                } else {
                  "المفتوح حالياً حتى المستوى $maxUnlockedDisplay"
                },
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
              )
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
              Text(
                text = RewardCurve.formatRatioLtr(solvedCount, totalLevels),
                style = MaterialTheme.typography.labelLarge.copy(
                  fontFamily = RobotoNumericFontFamily,
                  fontFeatureSettings = "tnum",
                  fontWeight = FontWeight.Bold
                ),
                color = palette.accentGoldText
              )
            }
          }
          Spacer(Modifier.height(6.dp))
          LinearProgressIndicator(
            progress = { overallProgress },
            color = palette.brassGold,
            trackColor = palette.slotInset,
            modifier = Modifier
              .fillMaxWidth()
              .height(8.dp)
              .clip(RoundedCornerShape(50))
          )
          Spacer(Modifier.height(8.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(CampaignMechanic.entries) { mechanic ->
              val dotColor = mechanicAccentColor(mechanic, palette.isDark)
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Box(
                  modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                )
                Text(
                  text = mechanic.badgeAr,
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                  color = palette.textSecondary
                )
              }
            }
          }
        }

        if (isDebugBuild) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isTestModeActive) palette.crimson.copy(alpha = 0.16f) else palette.cardSurface,
            border = BorderStroke(1.2.dp, if (isTestModeActive) palette.crimson else palette.cardBorder),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("debug_unlock_all_row")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "فتح كل المستويات للتجربة (DEBUG فقط)",
                  style = MaterialTheme.typography.labelLarge,
                  color = if (isTestModeActive) palette.crimson else palette.textPrimary
                )
                Text(
                  text = "غير موجود في نسخة الإصدار release",
                  style = MaterialTheme.typography.labelSmall,
                  color = palette.textSecondary
                )
              }
              Switch(
                checked = isTestModeActive,
                onCheckedChange = { onToggleDebugUnlockAll() },
                modifier = Modifier.testTag("debug_unlock_all_switch")
              )
            }
          }
        }

        // Quick-jump bar: jump straight to current frontier or any 100-level milestone
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          item {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = palette.brassGold,
              border = BorderStroke(1.5.dp, palette.brassGoldBevel),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                  onClick = {
                    coroutineScope.launch {
                      gridState.animateScrollToItem((realMaxUnlockedDisplay - 1).coerceIn(0, (puzzles.size - 1).coerceAtLeast(0)))
                    }
                  },
                  onLongClick = if (isDebugBuild) {
                    {
                      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      val nextActive = !debugUnlockAll
                      onToggleDebugUnlockAll()
                      lockedNotice = if (nextActive) {
                        "تم تفعيل وضع الاختبار: كل المستويات مفتوحة"
                      } else {
                        "تم إيقاف وضع الاختبار"
                      }
                    }
                  } else null
                )
                .testTag("level_map_jump_current")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.MyLocation,
                  contentDescription = null,
                  tint = palette.onGold,
                  modifier = Modifier.size(18.dp)
                )
                Text(
                  text = "المستوى الحالي ($realMaxUnlockedDisplay)",
                  style = MaterialTheme.typography.labelLarge,
                  color = palette.onGold
                )
              }
            }
          }
          items(jumpMarks) { mark ->
            val unlockedMark = mark <= maxUnlockedDisplay
            Surface(
              onClick = {
                coroutineScope.launch {
                  gridState.animateScrollToItem((mark - 1).coerceIn(0, (puzzles.size - 1).coerceAtLeast(0)))
                }
              },
              shape = RoundedCornerShape(14.dp),
              color = if (unlockedMark) palette.cardSurface else palette.lockedSurface,
              border = BorderStroke(
                1.2.dp,
                if (unlockedMark) palette.primaryTeal else palette.cardBorder.copy(alpha = 0.6f)
              ),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("level_map_jump_$mark")
            ) {
              Box(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = mark.toString(),
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = RobotoNumericFontFamily,
                    fontFeatureSettings = "tnum"
                  ),
                  color = if (unlockedMark) palette.textPrimary else palette.textSecondary
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(6.dp))

      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
      ) {
        val density = LocalDensity.current
        val containerHeightPx = with(density) { (maxHeight - 16.dp).toPx().coerceAtLeast(1f) }
        val thumbHeightPx = with(density) { 52.dp.toPx() }
        val usableRangePx = (containerHeightPx - thumbHeightPx).coerceAtLeast(1f)
        val thumbTopPx = activeFraction.coerceIn(0f, 1f) * usableRangePx

        LazyVerticalGrid(
          columns = GridCells.Fixed(5),
          state = gridState,
          contentPadding = PaddingValues(start = 16.dp, end = 48.dp, top = 6.dp, bottom = 24.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxSize()
            .testTag("level_map_grid")
        ) {
          items(puzzles, key = { it.id }) { puzzle ->
            val prog = progressMap[puzzle.id]
            val solved = prog?.solved == true
            val solvedByLabeeb = !solved && prog?.solvedByLabeeb == true
            val unlocked = puzzle.displayNumber <= maxUnlockedDisplay
            val isCurrent = puzzle.displayNumber == maxUnlockedDisplay && !solved && !solvedByLabeeb
            val isMilestone = puzzle.displayNumber % 10 == 0
            val chestClaimed = puzzle.displayNumber in claimedMilestones

            LevelMapTileCell(
              puzzle = puzzle,
              solved = solved,
              solvedByLabeeb = solvedByLabeeb,
              stars = prog?.stars ?: 0,
              unlocked = unlocked,
              isCurrent = isCurrent,
              isMilestone = isMilestone,
              chestClaimed = chestClaimed,
              onClick = {
                if (unlocked) {
                  onSelectLevel(puzzle.displayNumber)
                } else {
                  lockedNotice = "أكمل المستوى $maxUnlockedDisplay أولاً لفتح المستوى ${puzzle.displayNumber}"
                }
              }
            )
          }
        }

        // Interactive vertical fast-scroller bar on the trailing edge
        if (puzzles.isNotEmpty()) {
          LevelMapFastScroller(
            thumbTopPx = thumbTopPx,
            thumbHeightPx = thumbHeightPx,
            usableRangePx = usableRangePx,
            isScrubbing = isScrubbing,
            onScrubStart = { frac ->
              isScrubbing = true
              scrubFraction = frac
              val target = fastScrollTargetIndex(frac, puzzles.size)
              coroutineScope.launch { gridState.scrollToItem(target) }
            },
            onScrubMove = { frac ->
              scrubFraction = frac
              val target = fastScrollTargetIndex(frac, puzzles.size)
              coroutineScope.launch { gridState.scrollToItem(target) }
            },
            onScrubEnd = { isScrubbing = false },
            modifier = Modifier
              .align(Alignment.CenterEnd)
              .fillMaxHeight()
              .padding(vertical = 8.dp)
          )

          if (isScrubbing && previewPuzzle != null) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = palette.brassGold,
              border = BorderStroke(1.5.dp, palette.brassGoldBevel),
              shadowElevation = 8.dp,
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 56.dp, top = 8.dp)
                .graphicsLayer { translationY = thumbTopPx }
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Text(
                  text = "مستوى ${previewPuzzle.displayNumber}",
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = RobotoNumericFontFamily,
                    fontWeight = FontWeight.Bold
                  ),
                  color = palette.onGold,
                  maxLines = 1
                )
                Text(
                  text = previewPuzzle.mechanic.badgeAr,
                  style = MaterialTheme.typography.labelSmall,
                  color = palette.onGold.copy(alpha = 0.85f),
                  maxLines = 1
                )
              }
            }
          }
        }

        // Friendly feedback banner when tapping a locked tile
        androidx.compose.animation.AnimatedVisibility(
          visible = lockedNotice != null,
          enter = fadeIn(),
          exit = fadeOut(),
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.cardSurface,
            border = BorderStroke(1.5.dp, palette.brassGold),
            shadowElevation = 6.dp
          ) {
            Text(
              text = lockedNotice.orEmpty(),
              style = MaterialTheme.typography.bodyMedium,
              color = palette.textPrimary,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LevelMapTileCell(
  puzzle: PuzzleRecord,
  solved: Boolean,
  solvedByLabeeb: Boolean,
  stars: Int,
  unlocked: Boolean,
  isCurrent: Boolean,
  isMilestone: Boolean,
  chestClaimed: Boolean,
  onClick: () -> Unit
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
  val mechLabel = shortMechanicLabel(puzzle.mechanic)
  val mechColor = mechanicAccentColor(puzzle.mechanic, palette.isDark)
  val accessibilityLabel = buildString {
    append("مستوى ${puzzle.displayNumber}، نوع ${puzzle.mechanic.badgeAr}")
    when {
      solved -> append("، محلول بـ $stars نجوم")
      solvedByLabeeb -> append("، محلول بلبيب")
      isCurrent -> append("، المستوى الحالي")
      unlocked -> append("، مفتوح")
      else -> append("، مقفل")
    }
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 70.dp)
      .semantics { contentDescription = accessibilityLabel }
      .testTag("level_map_tile_${puzzle.displayNumber}")
      .clickable(onClick = onClick)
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
          width = if (isMilestone || isCurrent) 2.dp else 1.2.dp,
          color = when {
            isCurrent -> palette.onGold.copy(alpha = 0.7f)
            isMilestone && !chestClaimed -> palette.brassGold
            else -> palette.inkOutline.copy(alpha = 0.45f)
          },
          shape = RoundedCornerShape(14.dp)
        )
        .padding(horizontal = 3.dp, vertical = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Status / Stars indicator
      Box(modifier = Modifier.height(14.dp), contentAlignment = Alignment.Center) {
        when {
          !unlocked -> Icon(
            imageVector = if (isMilestone) Icons.Rounded.CardGiftcard else Icons.Rounded.Lock,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(13.dp)
          )
          solved -> Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            repeat(3) { idx ->
              Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = if (idx < stars) palette.brassGold else Color.White.copy(alpha = 0.3f),
                modifier = Modifier.size(11.dp)
              )
            }
          }
          solvedByLabeeb -> Icon(
            imageVector = Icons.Rounded.Psychology,
            contentDescription = null,
            tint = palette.brassGold,
            modifier = Modifier.size(14.dp)
          )
          isCurrent -> Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = fgColor,
            modifier = Modifier.size(14.dp)
          )
          isMilestone && !chestClaimed -> Icon(
            imageVector = Icons.Rounded.CardGiftcard,
            contentDescription = null,
            tint = palette.brassGold,
            modifier = Modifier.size(13.dp)
          )
        }
      }

      Text(
        text = puzzle.displayNumber.toString(),
        style = MaterialTheme.typography.titleMedium.copy(
          fontFamily = RobotoNumericFontFamily,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          fontFeatureSettings = "tnum"
        ),
        color = fgColor,
        maxLines = 1
      )

      // Subtle mechanic tag so the player knows the level's exact mechanic before tapping
      Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (unlocked && !solvedByLabeeb) {
          Color.Black.copy(alpha = 0.22f)
        } else {
          mechColor.copy(alpha = 0.16f)
        }
      ) {
        Text(
          text = mechLabel,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
          color = if (isCurrent) palette.onGold else if (unlocked && !solvedByLabeeb) Color.White.copy(alpha = 0.92f) else mechColor,
          maxLines = 1,
          overflow = TextOverflow.Clip,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
      }
    }
  }
}

@Composable
private fun LevelMapFastScroller(
  thumbTopPx: Float,
  thumbHeightPx: Float,
  usableRangePx: Float,
  isScrubbing: Boolean,
  onScrubStart: (Float) -> Unit,
  onScrubMove: (Float) -> Unit,
  onScrubEnd: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalDiwanPalette.current
  val thumbHeight = 52.dp

  Box(
    modifier = modifier
      .width(48.dp)
      .testTag("level_map_fast_scroller")
      .semantics { contentDescription = "شريط التمرير السريع بين المستويات" }
      .pointerInput(usableRangePx) {
        detectTapGestures { offset ->
          val targetFrac = ((offset.y - thumbHeightPx / 2f) / usableRangePx).coerceIn(0f, 1f)
          onScrubStart(targetFrac)
          onScrubEnd()
        }
      }
      .pointerInput(usableRangePx) {
        detectVerticalDragGestures(
          onDragStart = { offset ->
            val targetFrac = ((offset.y - thumbHeightPx / 2f) / usableRangePx).coerceIn(0f, 1f)
            onScrubStart(targetFrac)
          },
          onVerticalDrag = { change, _ ->
            change.consume()
            val targetFrac = ((change.position.y - thumbHeightPx / 2f) / usableRangePx).coerceIn(0f, 1f)
            onScrubMove(targetFrac)
          },
          onDragEnd = onScrubEnd,
          onDragCancel = onScrubEnd
        )
      }
  ) {
    // Visual track rail
    Box(
      modifier = Modifier
        .align(Alignment.Center)
        .width(4.dp)
        .fillMaxHeight()
        .clip(RoundedCornerShape(50))
        .background(palette.cardBorder.copy(alpha = 0.45f))
    )

    // Draggable thumb handle on graphicsLayer (zero Modifier.offset)
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = if (isScrubbing) palette.brassGold else palette.primaryTeal,
      border = BorderStroke(1.5.dp, palette.brassGold),
      shadowElevation = 4.dp,
      modifier = Modifier
        .align(Alignment.TopCenter)
        .size(width = 34.dp, height = thumbHeight)
        .graphicsLayer { translationY = thumbTopPx }
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.UnfoldMore,
          contentDescription = null,
          tint = if (isScrubbing) palette.onGold else Color.White,
          modifier = Modifier.size(18.dp)
        )
      }
    }
  }
}
