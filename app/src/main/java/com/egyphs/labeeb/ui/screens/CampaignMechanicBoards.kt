package com.egyphs.labeeb.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egyphs.labeeb.data.arabic.ArabicArcadeBanks
import com.egyphs.labeeb.data.arabic.ArabicNormalizer
import com.egyphs.labeeb.data.model.PuzzleRecord
import com.egyphs.labeeb.data.model.RainArenaDefaults
import com.egyphs.labeeb.data.model.buildInitialRainSeeds
import com.egyphs.labeeb.data.model.computeMinRainLaneGapNorm
import com.egyphs.labeeb.data.model.enforceRainLaneSeparation
import com.egyphs.labeeb.data.model.pickFreeRainLane
import com.egyphs.labeeb.data.model.pickUniqueRainWord
import com.egyphs.labeeb.ui.components.BevelButton
import com.egyphs.labeeb.ui.components.BevelCard
import com.egyphs.labeeb.ui.components.HarakaBadgeRow
import com.egyphs.labeeb.ui.components.HarakaType
import com.egyphs.labeeb.ui.components.ModePill
import com.egyphs.labeeb.ui.components.buildStyledHarakatWord
import com.egyphs.labeeb.ui.theme.ArabicLineHeightStyle
import com.egyphs.labeeb.ui.theme.ArabicPlatformTextStyle
import com.egyphs.labeeb.ui.theme.LocalDiwanPalette
import com.egyphs.labeeb.ui.theme.NotoKufiFontFamily
import com.egyphs.labeeb.ui.theme.NotoSansArabicFontFamily
import com.egyphs.labeeb.ui.theme.RobotoNumericFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

private data class CampaignRainDrop(
  val uid: Long,
  val word: String,
  val isTarget: Boolean,
  val lane: Int,
  val yNorm: Float
)

@Composable
fun CampaignRainBoard(
  puzzle: PuzzleRecord,
  state: GameplayUiState,
  reducedMotion: Boolean,
  paused: Boolean,
  onWordTap: (String) -> Unit,
  onWaveMissed: () -> Unit
) {
  val palette = LocalDiwanPalette.current
  val totalRoundSeconds = RainArenaDefaults.CAMPAIGN_ROUND_SECONDS
  val normAnswer = remember(puzzle.id) { ArabicNormalizer.normalize(puzzle.answer) }
  val activeWords = remember(puzzle.id, state.rainEliminatedWords) {
    puzzle.rainOptions
      .filterNot { ArabicNormalizer.normalize(it) in state.rainEliminatedWords }
      .ifEmpty { listOf(puzzle.answer) }
  }
  val decoyWords = remember(activeWords, normAnswer) {
    activeWords.filter { ArabicNormalizer.normalize(it) != normAnswer }
  }

  var hasFirstTouch by remember(puzzle.id) { mutableStateOf(false) }
  var timeLeftSec by remember(puzzle.id) { mutableIntStateOf(totalRoundSeconds) }
  var minLaneGapNorm by remember(puzzle.id) { mutableFloatStateOf(0.28f) }
  var uidCounter by remember(puzzle.id) { mutableLongStateOf(1L) }
  var cursor by remember(puzzle.id) { mutableIntStateOf(0) }
  var drops by remember(puzzle.id) { mutableStateOf(emptyList<CampaignRainDrop>()) }
  var rainTick by remember(puzzle.id) { mutableFloatStateOf(0f) }
  var wrongPins by remember(puzzle.id) { mutableStateOf<Set<Long>>(emptySet()) }
  var correctPinUid by remember(puzzle.id) { mutableStateOf<Long?>(null) }
  var lastWaveTick by remember(puzzle.id) { mutableIntStateOf(state.rainWaveTick) }
  val scope = rememberCoroutineScope()

  fun pickNextCampaignWord(currentDrops: List<CampaignRainDrop>, words: List<String>): String? {
    if (words.isEmpty()) return null
    val active = currentDrops.filterNot { it.uid in wrongPins }
    val targetsInAir = active.count { it.isTarget }
    val targetAlreadyVisible = currentDrops.any { ArabicNormalizer.normalize(it.word) == normAnswer }
    if (targetsInAir == 0 && !targetAlreadyVisible) return puzzle.answer
    val pool = if (targetsInAir >= 1 && decoyWords.isNotEmpty()) decoyWords else words
    val picked = pickUniqueRainWord(
      candidates = pool,
      currentDrops = currentDrops,
      dropWordOf = { it.word },
      candidateWordOf = { it },
      normalize = ArabicNormalizer::normalize,
      startCursor = cursor
    ) ?: pickUniqueRainWord(
      candidates = words,
      currentDrops = currentDrops,
      dropWordOf = { it.word },
      candidateWordOf = { it },
      normalize = ArabicNormalizer::normalize,
      startCursor = cursor
    ) ?: return null
    cursor = picked.second
    return picked.first
  }

  val latestDrops by rememberUpdatedState(drops)
  val latestWords by rememberUpdatedState(activeWords)
  val latestMinGapNorm by rememberUpdatedState(minLaneGapNorm)
  val latestWrongPins by rememberUpdatedState(wrongPins)

  fun seedBoard() {
    val seeds = buildInitialRainSeeds(latestMinGapNorm, desiredCount = RainArenaDefaults.MIN_VISIBLE_WORDS)
    val initial = mutableListOf<CampaignRainDrop>()
    seeds.forEach { pos ->
      val word = pickNextCampaignWord(initial, latestWords) ?: return@forEach
      uidCounter++
      initial.add(
        CampaignRainDrop(
          uid = uidCounter,
          word = word,
          isTarget = ArabicNormalizer.normalize(word) == normAnswer,
          lane = pos.lane,
          yNorm = pos.yNorm
        )
      )
    }
    drops = initial
  }

  // Immediately pre-seed 6 staggered drops across the 3 lanes
  LaunchedEffect(puzzle.id) {
    seedBoard()
  }

  // Only reset drops when timeout wave missed (rainWaveTick bumped by VM while wrongPins empty)
  LaunchedEffect(state.rainWaveTick) {
    if (state.rainWaveTick != lastWaveTick) {
      lastWaveTick = state.rainWaveTick
      if (wrongPins.isEmpty() && correctPinUid == null && timeLeftSec <= 0) {
        hasFirstTouch = false
        timeLeftSec = totalRoundSeconds
        seedBoard()
      }
    }
  }

  // Round timer: stays frozen until first touch, then counts down totalRoundSeconds (90s)
  LaunchedEffect(puzzle.id, hasFirstTouch, paused, correctPinUid) {
    if (!hasFirstTouch || paused || correctPinUid != null) return@LaunchedEffect
    while (timeLeftSec > 0 && !paused && correctPinUid == null) {
      delay(1_000L)
      timeLeftSec--
    }
    if (!paused && correctPinUid == null && timeLeftSec <= 0) {
      drops = emptyList()
      onWaveMissed()
    }
  }

  // Continuous falling tick keeping 4–6 non-overlapping words in the air; pinned wrong cards stay in place
  LaunchedEffect(puzzle.id, paused, activeWords, correctPinUid) {
    if (paused || correctPinUid != null) return@LaunchedEffect
    var spawnAccumulatorMs = 0L
    while (!paused && correctPinUid == null) {
      delay(32L)
      spawnAccumulatorMs += 32L
      rainTick = (rainTick + 0.02f) % 100f
      val step = if (reducedMotion) 0.0038f else 0.0058f
      val pinned = latestWrongPins

      val moved = latestDrops.mapNotNull { drop ->
        if (drop.uid in pinned) {
          drop
        } else {
          val nextY = drop.yNorm + step
          if (nextY >= 0.92f) null else drop.copy(yNorm = nextY)
        }
      }

      val separated = enforceRainLaneSeparation(
        items = moved,
        minLaneGapNorm = latestMinGapNorm,
        laneOf = { it.lane },
        yNormOf = { it.yNorm },
        copyWithY = { item, y -> if (item.uid in pinned) item else item.copy(yNorm = y) }
      ).toMutableList()

      while (separated.size < RainArenaDefaults.MIN_WORDS_IN_AIR) {
        val lane = pickFreeRainLane(separated, latestMinGapNorm, { it.lane }, { it.yNorm }) ?: break
        val word = pickNextCampaignWord(separated, latestWords) ?: break
        uidCounter++
        separated.add(
          CampaignRainDrop(
            uid = uidCounter,
            word = word,
            isTarget = ArabicNormalizer.normalize(word) == normAnswer,
            lane = lane,
            yNorm = 0f
          )
        )
        spawnAccumulatorMs = 0L
      }

      if (separated.size < RainArenaDefaults.MAX_WORDS_IN_AIR &&
        spawnAccumulatorMs >= RainArenaDefaults.FAST_SPAWN_INTERVAL_MS
      ) {
        val lane = pickFreeRainLane(separated, latestMinGapNorm, { it.lane }, { it.yNorm })
        if (lane != null) {
          val word = pickNextCampaignWord(separated, latestWords)
          if (word != null) {
            uidCounter++
            separated.add(
              CampaignRainDrop(
                uid = uidCounter,
                word = word,
                isTarget = ArabicNormalizer.normalize(word) == normAnswer,
                lane = lane,
                yNorm = 0f
              )
            )
            spawnAccumulatorMs = 0L
          }
        }
      }

      drops = separated
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Surface(
        shape = RoundedCornerShape(50),
        color = palette.cardSurface,
        border = BorderStroke(
          1.5.dp,
          when {
            !hasFirstTouch -> palette.primaryTeal
            timeLeftSec <= 12 -> palette.crimson
            else -> palette.brassGold
          }
        ),
        modifier = Modifier.testTag("campaign_rain_timer_pill")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Timer,
            contentDescription = "المؤقت",
            tint = when {
              !hasFirstTouch -> palette.primaryTeal
              timeLeftSec <= 12 -> palette.crimson
              else -> palette.accentGoldText
            },
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = if (!hasFirstTouch) "${timeLeftSec}ث · متجمّد" else "${timeLeftSec}ث",
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = RobotoNumericFontFamily),
            color = if (!hasFirstTouch) palette.primaryTeal else if (timeLeftSec <= 12) palette.crimson else palette.textPrimary
          )
        }
      }
      Text(
        text = "يظهر ✓ بالأخضر للصح و⚠ بالأحمر للخطأ عند اللمس",
        style = MaterialTheme.typography.labelSmall,
        color = palette.textSecondary,
        textAlign = TextAlign.End,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f)
      )
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(7.dp)
        .clip(RoundedCornerShape(50))
        .background(palette.slotInset)
        .border(1.dp, palette.cardBorder, RoundedCornerShape(50))
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth((timeLeftSec / totalRoundSeconds.toFloat()).coerceIn(0f, 1f))
          .height(7.dp)
          .background(
            when {
              !hasFirstTouch -> palette.primaryTeal
              timeLeftSec <= 12 -> palette.crimson
              else -> palette.brassGold
            }
          )
      )
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .height(360.dp)
          .clip(RoundedCornerShape(20.dp))
          .background(Brush.verticalGradient(listOf(Color(0xFF07120F), Color(0xFF0E2A22))))
          .border(1.5.dp, palette.primaryTeal.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
          .padding(8.dp)
          .testTag("campaign_rain_arena")
      ) {
        val density = LocalDensity.current
        val arenaW = constraints.maxWidth.toFloat()
        val arenaH = constraints.maxHeight.toFloat()
        val laneW = arenaW / 3f
        val gapPx = with(density) { 4.dp.toPx() }
        val cardW = with(density) { (laneW - gapPx * 2).toDp() }
        val cardHeightDp = 64.dp
        val cardHeightPx = with(density) { cardHeightDp.toPx() }
        val verticalGapPx = with(density) { 10.dp.toPx() }
        val maxFallY = (arenaH - cardHeightPx).coerceAtLeast(1f)

        val measuredGapNorm = computeMinRainLaneGapNorm(cardHeightPx, verticalGapPx, maxFallY)
        LaunchedEffect(measuredGapNorm) {
          minLaneGapNorm = measuredGapNorm
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height
          for (col in 1..2) {
            val x = w * (col / 3f)
            drawLine(
              color = Color(0xFFF2C56B).copy(alpha = 0.22f),
              start = Offset(x, 0f),
              end = Offset(x, h),
              strokeWidth = 1.5f
            )
          }
          if (!reducedMotion) {
            for (i in 0..7) {
              val x = w * ((i * 0.125f + 0.05f) % 1f)
              val yStart = ((rainTick * 42f + i * 71f) % h)
              drawLine(
                color = Color(0xFF3FA57A).copy(alpha = 0.18f),
                start = Offset(x, yStart),
                end = Offset(x, (yStart + 22f).coerceAtMost(h)),
                strokeWidth = 2f
              )
            }
          }
        }

        drops.forEach { drop ->
          val xPx = drop.lane * laneW + gapPx
          val yPx = (drop.yNorm * maxFallY).coerceIn(0f, maxFallY)
          val isCorrectPin = correctPinUid == drop.uid
          val isWrongPin = drop.uid in wrongPins
          val isRevealed = isCorrectPin || isWrongPin
          val cardBg = when {
            isCorrectPin -> palette.success
            isWrongPin -> palette.crimson
            else -> palette.board
          }
          val cardBorder = when {
            isCorrectPin -> palette.brassGold
            isWrongPin -> Color(0xFFFFD1C9)
            else -> palette.boardBorder
          }
          val cardTextColor = if (!isRevealed) palette.onBoard else Color.White
          val cardScale = if (isCorrectPin && !reducedMotion) 1.07f else 1f
          Surface(
            onClick = {
              if (correctPinUid != null || isWrongPin) return@Surface
              if (!hasFirstTouch) hasFirstTouch = true
              if (drop.isTarget) {
                correctPinUid = drop.uid
                scope.launch {
                  delay(RainArenaDefaults.CORRECT_REVEAL_HOLD_MS)
                  onWordTap(drop.word)
                }
              } else {
                wrongPins = wrongPins + drop.uid
                onWordTap(drop.word)
                scope.launch {
                  delay(RainArenaDefaults.WRONG_REVEAL_HOLD_MS)
                  wrongPins = wrongPins - drop.uid
                  val remaining = drops.filterNot { it.uid == drop.uid }.toMutableList()
                  while (remaining.size < RainArenaDefaults.MIN_WORDS_IN_AIR) {
                    val lane = pickFreeRainLane(remaining, latestMinGapNorm, { it.lane }, { it.yNorm }) ?: break
                    val word = pickNextCampaignWord(remaining, latestWords) ?: break
                    uidCounter++
                    remaining.add(
                      CampaignRainDrop(
                        uid = uidCounter,
                        word = word,
                        isTarget = ArabicNormalizer.normalize(word) == normAnswer,
                        lane = lane,
                        yNorm = 0f
                      )
                    )
                  }
                  drops = remaining
                }
              }
            },
            shape = RoundedCornerShape(14.dp),
            color = cardBg,
            border = BorderStroke(2.dp, cardBorder),
            shadowElevation = if (isRevealed) 8.dp else 4.dp,
            modifier = Modifier
              .width(cardW)
              .height(cardHeightDp)
              .graphicsLayer {
                translationX = xPx
                translationY = yPx
                scaleX = cardScale
                scaleY = cardScale
              }
              .testTag("campaign_rain_word_${drop.uid}")
          ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
              Row(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
              ) {
                if (isRevealed) {
                  Icon(
                    imageVector = if (isCorrectPin) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                    contentDescription = if (isCorrectPin) "صحيح" else "خطأ",
                    tint = if (isCorrectPin) palette.brassGold else Color(0xFFFFD1C9),
                    modifier = Modifier.size(16.dp)
                  )
                  Spacer(Modifier.width(4.dp))
                }
                Text(
                  text = drop.word,
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = NotoKufiFontFamily,
                    fontSize = if (drop.word.length > 10) 15.sp else 17.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeightStyle = ArabicLineHeightStyle,
                    platformStyle = ArabicPlatformTextStyle
                  ),
                  color = cardTextColor,
                  textAlign = TextAlign.Center,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun CampaignHunterBoard(
  puzzle: PuzzleRecord,
  state: GameplayUiState,
  reducedMotion: Boolean,
  wrongShakePx: Float,
  onCellTap: (Int) -> Unit
) {
  val palette = LocalDiwanPalette.current
  val expectedLen = remember(puzzle.id) { ArabicNormalizer.normalizedCompactLetters(puzzle.answer).size }
  val grid = puzzle.hunterGrid

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = palette.cardSurface,
    border = BorderStroke(1.dp, if (state.hunterWrongCells.isNotEmpty()) palette.crimson else palette.cardBorder),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      val pathText = if (state.hunterSelectedCells.isEmpty()) {
        "اضغط حروف الإجابة بالترتيب في أي مكان"
      } else {
        state.hunterSelectedCells.joinToString("") { grid.getOrElse(it) { "" } }
      }
      Text(
        text = pathText,
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = NotoKufiFontFamily),
        color = if (state.hunterWrongCells.isNotEmpty()) palette.crimson else palette.accentGoldText
      )
      ModePill(
        text = "${state.hunterSelectedCells.size} / $expectedLen",
        backgroundColor = palette.slotInset,
        contentColor = palette.textPrimary
      )
    }
  }

  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(1.08f)
        .clip(RoundedCornerShape(20.dp))
        .background(if (palette.isDark) Color(0xFF0A1D17) else Color(0xFFEADBC0))
        .border(2.dp, palette.crimson.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
        .padding(10.dp)
        .testTag("campaign_hunter_grid")
    ) {
      val activeCells = state.hunterSelectedCells
      val lineColor = if (state.hunterWrongCells.isNotEmpty()) palette.crimson else palette.brassGold

      Column(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { if (!reducedMotion) translationX = wrongShakePx },
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        for (r in 0 until 4) {
          Row(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            for (c in 0 until 4) {
              val idx = r * 4 + c
              val letter = grid.getOrElse(idx) { "" }
              val isSelected = idx in activeCells
              val isWrong = idx in state.hunterWrongCells
              val isEliminated = idx in state.hunterEliminatedCells
              val isHintStart = idx == state.hunterHintStartCell && !isSelected

              Surface(
                shape = RoundedCornerShape(14.dp),
                color = when {
                  isWrong -> palette.crimson
                  isSelected -> palette.brassGold
                  isEliminated -> palette.lockedSurface.copy(alpha = 0.45f)
                  else -> palette.board
                },
                border = BorderStroke(
                  width = if (isSelected || isWrong || isHintStart) 2.5.dp else 1.5.dp,
                  color = when {
                    isWrong -> Color.White
                    isSelected -> palette.brassGoldBevel
                    isHintStart -> palette.primaryTeal
                    isEliminated -> palette.inkOutline.copy(alpha = 0.3f)
                    else -> palette.boardBorder
                  }
                ),
                shadowElevation = if (isSelected) 4.dp else 2.dp,
                modifier = Modifier
                  .weight(1f)
                  .fillMaxSize()
                  .clickable(enabled = !isEliminated) { onCellTap(idx) }
                  .testTag("campaign_hunter_cell_$idx")
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = letter,
                    style = MaterialTheme.typography.headlineLarge.copy(
                      fontFamily = NotoKufiFontFamily,
                      fontWeight = FontWeight.ExtraBold,
                      fontSize = 26.sp,
                      lineHeight = 39.sp,
                      lineHeightStyle = ArabicLineHeightStyle,
                      platformStyle = ArabicPlatformTextStyle
                    ),
                    color = when {
                      isWrong -> Color.White
                      isSelected -> palette.onGold
                      isEliminated -> palette.textSecondary.copy(alpha = 0.4f)
                      else -> palette.onBoard
                    }
                  )
                }
              }
            }
          }
        }
      }

      if (activeCells.isNotEmpty()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val cellW = size.width / 4f
          val cellH = size.height / 4f
          val centers = activeCells.map { idx ->
            val r = idx / 4
            val c = idx % 4
            Offset((c + 0.5f) * cellW, (r + 0.5f) * cellH)
          }
          for (i in 0 until centers.lastIndex) {
            drawLine(
              color = lineColor.copy(alpha = 0.88f),
              start = centers[i],
              end = centers[i + 1],
              strokeWidth = 6.dp.toPx(),
              cap = StrokeCap.Round
            )
          }
          centers.forEach { pt ->
            drawCircle(
              color = lineColor,
              radius = 7.dp.toPx(),
              center = pt
            )
          }
        }
      }
    }
  }
}

@Composable
fun CampaignCaravanBoard(
  puzzle: PuzzleRecord,
  state: GameplayUiState,
  reducedMotion: Boolean,
  paused: Boolean,
  onPick: (String) -> Unit,
  onTimeout: () -> Unit
) {
  val palette = LocalDiwanPalette.current
  val challenge = puzzle.tashkeelChallenge ?: return
  val sentenceText = remember(puzzle.id) {
    challenge.sentence.ifBlank {
      ArabicArcadeBanks.defaultSentenceFor(challenge.baseWord, challenge.vocalizedAnswer, challenge.promptMeaning)
    }
  }

  val swapped = (puzzle.id % 2) == 1
  val rightWord = if (swapped) challenge.decoyVocalized else challenge.vocalizedAnswer
  val rightLabel = if (swapped) challenge.decoyName else challenge.harakatName
  val rightIsDecoy = swapped
  val leftWord = if (swapped) challenge.vocalizedAnswer else challenge.decoyVocalized
  val leftLabel = if (swapped) challenge.harakatName else challenge.decoyName
  val leftIsDecoy = !swapped

  var railPos by remember(puzzle.id, state.caravanRailResetTick) { mutableFloatStateOf(0f) }
  var pendingReveal by remember(puzzle.id) { mutableStateOf<Pair<String, Boolean>?>(null) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(puzzle.id, state.caravanRailResetTick, state.caravanFrozen, pendingReveal, paused) {
    if (paused || pendingReveal != null) return@LaunchedEffect
    while (!paused && pendingReveal == null) {
      delay(40L)
      if (!state.caravanFrozen) {
        railPos += 0.0055f
        if (railPos >= 1f) {
          railPos = 0f
          onTimeout()
          return@LaunchedEffect
        }
      }
    }
  }

  BevelCard(
    containerColor = palette.board,
    borderColor = palette.boardBorder,
    bevelColor = palette.boardBorder,
    cornerRadius = 20.dp,
    testTag = "campaign_caravan_card"
  ) {
    Text(
      text = "السياق في الجملة:",
      style = MaterialTheme.typography.labelLarge,
      color = palette.boardBorder,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(6.dp))
    Text(
      text = highlightCampaignWord(
        sentence = sentenceText,
        targetWord = challenge.baseWord,
        baseColor = palette.onBoard,
        highlightColor = palette.crimson
      ),
      style = MaterialTheme.typography.headlineMedium.copy(
        fontFamily = NotoSansArabicFontFamily,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 38.sp,
        lineHeightStyle = ArabicLineHeightStyle,
        platformStyle = ArabicPlatformTextStyle
      ),
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = palette.boardDim,
      border = BorderStroke(1.dp, palette.boardBorder.copy(alpha = 0.45f)),
      modifier = Modifier.fillMaxWidth()
    ) {
      Text(
        text = "المعنى المطلوب لـ «${challenge.baseWord}»: ${challenge.promptMeaning}",
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = palette.onBoard,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
      )
    }
  }

  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .height(44.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(palette.slotInset)
        .border(1.dp, palette.cardBorder, RoundedCornerShape(16.dp))
        .padding(horizontal = 10.dp),
      contentAlignment = Alignment.CenterStart
    ) {
      val density = LocalDensity.current
      val trackW = constraints.maxWidth.toFloat()
      val caravanWidthPx = with(density) { 46.dp.toPx() }
      val maxShift = (trackW - caravanWidthPx).coerceAtLeast(1f)
      val bounceY = if (reducedMotion || state.caravanFrozen) 0f else sin(railPos * 40f) * 1.5f

      Canvas(modifier = Modifier.fillMaxSize()) {
        val yMid = size.height / 2f
        drawLine(
          color = Color(0xFFF2C56B).copy(alpha = 0.45f),
          start = Offset(12f, yMid),
          end = Offset(size.width - 12f, yMid),
          strokeWidth = 3f,
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
        )
      }

      Icon(
        imageVector = Icons.Rounded.Flag,
        contentDescription = "نهاية المسار",
        tint = palette.crimson,
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .size(20.dp)
      )

      Surface(
        shape = RoundedCornerShape(50),
        color = if (state.caravanFrozen) palette.brassGold else palette.success,
        border = BorderStroke(1.5.dp, palette.board),
        modifier = Modifier.graphicsLayer {
          translationX = (railPos.coerceIn(0f, 1f) * maxShift)
          translationY = bounceY
        }
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = Icons.Rounded.DirectionsTransit,
            contentDescription = "قافلة التشكيل",
            tint = if (state.caravanFrozen) palette.onGold else Color.White,
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }
  }

  Text(
    text = "اختر الضبط الصحيح — يظهر ✓ بالأخضر للصح و⚠ بالأحمر للخطأ عند اللمس",
    style = MaterialTheme.typography.labelSmall,
    color = palette.textSecondary,
    textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth()
  )

  fun triggerCaravanTap(pickedWord: String) {
    if (pendingReveal != null) return
    val isRight = ArabicNormalizer.matchesWithHarakat(pickedWord, challenge.vocalizedAnswer)
    pendingReveal = pickedWord to isRight
    if (isRight) {
      scope.launch {
        delay(RainArenaDefaults.CORRECT_REVEAL_HOLD_MS)
        onPick(pickedWord)
      }
    } else {
      onPick(pickedWord)
      scope.launch {
        delay(RainArenaDefaults.WRONG_REVEAL_HOLD_MS)
        if (pendingReveal?.first == pickedWord) {
          pendingReveal = null
        }
      }
    }
  }

  val rightHaraka = remember(rightWord, leftWord, rightLabel) {
    HarakaType.distinguishingFor(rightWord, leftWord, rightLabel)
  }
  val leftHaraka = remember(leftWord, rightWord, leftLabel) {
    HarakaType.distinguishingFor(leftWord, rightWord, leftLabel)
  }

  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    CampaignTashkeelCard(
      vocalized = rightWord,
      harakatLabel = rightLabel,
      harakaType = rightHaraka,
      disabled = rightIsDecoy && state.caravanDecoyEliminated,
      isCorrect = pendingReveal?.let { it.first == rightWord && it.second } == true,
      isWrong = state.caravanWrongVocalized == rightWord || pendingReveal?.let { it.first == rightWord && !it.second } == true,
      onClick = { triggerCaravanTap(rightWord) },
      testTag = "campaign_caravan_choice_0",
      modifier = Modifier.weight(1f)
    )
    CampaignTashkeelCard(
      vocalized = leftWord,
      harakatLabel = leftLabel,
      harakaType = leftHaraka,
      disabled = leftIsDecoy && state.caravanDecoyEliminated,
      isCorrect = pendingReveal?.let { it.first == leftWord && it.second } == true,
      isWrong = state.caravanWrongVocalized == leftWord || pendingReveal?.let { it.first == leftWord && !it.second } == true,
      onClick = { triggerCaravanTap(leftWord) },
      testTag = "campaign_caravan_choice_1",
      modifier = Modifier.weight(1f)
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CampaignSnakeBoard(
  puzzle: PuzzleRecord,
  state: GameplayUiState,
  reducedMotion: Boolean,
  onWordTap: (String) -> Unit
) {
  val palette = LocalDiwanPalette.current
  val family = puzzle.rootFamily ?: return

  var wrongShakeTick by remember(puzzle.id) { mutableIntStateOf(0) }
  LaunchedEffect(state.snakeWrongWord) {
    if (state.snakeWrongWord != null) wrongShakeTick++
  }
  val shakeAnim = remember { Animatable(0f) }
  LaunchedEffect(wrongShakeTick) {
    if (wrongShakeTick > 0 && !reducedMotion) {
      shakeAnim.snapTo(0f)
      shakeAnim.animateTo(1f, tween(300))
    }
  }

  BevelCard(
    containerColor = palette.board,
    borderColor = palette.boardBorder,
    bevelColor = palette.boardBorder,
    cornerRadius = 20.dp,
    testTag = "campaign_snake_card"
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Surface(
        shape = RoundedCornerShape(50),
        color = palette.brassGold,
        border = BorderStroke(1.dp, palette.brassGoldBevel),
        modifier = Modifier.testTag("campaign_snake_root_badge")
      ) {
        Text(
          text = "جذر: ${family.letters.joinToString(" · ")}",
          style = MaterialTheme.typography.titleMedium.copy(
            fontFamily = NotoKufiFontFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold
          ),
          color = palette.onGold,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
      }
      ModePill("التقدم: ${state.snakeCollectedWords.size} / ${family.derivedWords.size}", palette.primaryTeal)
    }

    Spacer(Modifier.height(10.dp))
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      if (state.snakeCollectedWords.isEmpty()) {
        Text(
          text = "اختر الكلمات المشتقة — يظهر ✓ بالأخضر للصح و⚠ بالأحمر للخطأ عند اللمس",
          style = MaterialTheme.typography.bodyMedium,
          color = palette.boardBorder,
          textAlign = TextAlign.Center
        )
      } else {
        state.snakeCollectedWords.forEachIndexed { idx, w ->
          ModePill(
            text = if (idx == 0) "✓ $w" else "← ✓ $w",
            backgroundColor = palette.success,
            contentColor = Color.White
          )
        }
      }
    }
  }

  state.snakeGridWords.chunked(3).forEach { row ->
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      row.forEach { word ->
        val picked = word in state.snakeCollectedWords
        val isWrong = state.snakeWrongWord == word
        val isEliminated = word in state.snakeEliminatedWords
        val shakePx = if (isWrong && !reducedMotion) sin(shakeAnim.value * Math.PI * 6).toFloat() * 8f else 0f
        BevelButton(
          text = word,
          onClick = { onWordTap(word) },
          enabled = !picked && !isEliminated,
          preserveColorsWhenDisabled = picked,
          icon = when {
            picked -> Icons.Rounded.CheckCircle
            isWrong -> Icons.Rounded.Warning
            else -> null
          },
          containerColor = when {
            isWrong -> palette.crimson
            picked -> palette.success
            else -> palette.cardSurface
          },
          bevelColor = when {
            isWrong -> palette.crimsonBevel
            picked -> palette.successBevel
            else -> palette.cardBevel
          },
          contentColor = when {
            isWrong || picked -> Color.White
            else -> palette.textPrimary
          },
          minHeight = 56.dp,
          testTag = "campaign_snake_word_$word",
          modifier = Modifier
            .weight(1f)
            .graphicsLayer { translationX = shakePx }
        )
      }
      repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
    }
  }
}

@Composable
private fun CampaignTashkeelCard(
  vocalized: String,
  harakatLabel: String,
  harakaType: HarakaType?,
  disabled: Boolean,
  isCorrect: Boolean,
  isWrong: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier
) {
  val palette = LocalDiwanPalette.current
  val isRevealed = isCorrect || isWrong
  val effectiveBase = when {
    disabled -> palette.textSecondary
    isRevealed -> Color.White
    else -> palette.textPrimary
  }
  val containerColor = when {
    disabled -> palette.lockedSurface
    isCorrect -> palette.success
    isWrong -> palette.crimson
    else -> palette.cardSurface
  }
  val borderColor = when {
    disabled -> palette.inkOutline
    isCorrect -> palette.brassGold
    isWrong -> Color(0xFFFFD1C9)
    else -> palette.cardBorder
  }
  val annotated = remember(vocalized, effectiveBase, isRevealed) {
    buildStyledHarakatWord(
      text = vocalized,
      baseColor = effectiveBase,
      isRevealed = isRevealed,
      revealedMarkColor = palette.brassGold
    )
  }
  Surface(
    onClick = onClick,
    enabled = !disabled,
    shape = RoundedCornerShape(18.dp),
    color = containerColor,
    border = BorderStroke(2.dp, borderColor),
    shadowElevation = if (disabled) 0.dp else 4.dp,
    modifier = modifier
      .height(136.dp)
      .testTag(testTag)
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 10.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
      ) {
        if (isRevealed) {
          Icon(
            imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
            contentDescription = if (isCorrect) "صحيح" else "خطأ",
            tint = if (isCorrect) palette.brassGold else Color(0xFFFFD1C9),
            modifier = Modifier.size(20.dp)
          )
          Spacer(Modifier.width(6.dp))
        }
        Text(
          text = annotated,
          style = MaterialTheme.typography.displayLarge.copy(
            fontFamily = NotoSansArabicFontFamily,
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 52.sp,
            lineHeightStyle = ArabicLineHeightStyle,
            platformStyle = ArabicPlatformTextStyle
          ),
          textAlign = TextAlign.Center,
          maxLines = 1
        )
      }
      Spacer(Modifier.height(10.dp))
      HarakaBadgeRow(
        harakaType = harakaType,
        label = harakatLabel,
        textColor = effectiveBase,
        isRevealed = isRevealed
      )
    }
  }
}

private fun highlightCampaignWord(
  sentence: String,
  targetWord: String,
  baseColor: Color,
  highlightColor: Color
): AnnotatedString = buildAnnotatedString {
  val normalizedTarget = ArabicNormalizer.normalize(targetWord)
  val tokens = sentence.split(" ")
  tokens.forEachIndexed { idx, token ->
    if (idx > 0) append(" ")
    val cleanToken = ArabicNormalizer.normalize(token.trim('،', '.', '؟', '!', 'ـ'))
    if (cleanToken == normalizedTarget || cleanToken.endsWith(normalizedTarget)) {
      withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.ExtraBold)) {
        append(token)
      }
    } else {
      withStyle(SpanStyle(color = baseColor)) {
        append(token)
      }
    }
  }
}

private fun highlightCampaignHarakat(
  text: String,
  baseColor: Color,
  markColor: Color
): AnnotatedString = buildAnnotatedString {
  text.forEach { ch ->
    val isMark = (ch in '\u064B'..'\u065F') || ch == '\u0670'
    if (isMark) {
      withStyle(SpanStyle(color = markColor, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp)) {
        append(ch)
      }
    } else {
      withStyle(SpanStyle(color = baseColor, fontWeight = FontWeight.Bold, fontSize = 30.sp)) {
        append(ch)
      }
    }
  }
}
