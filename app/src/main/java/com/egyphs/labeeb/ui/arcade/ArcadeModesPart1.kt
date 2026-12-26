package com.egyphs.labeeb.ui.arcade

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egyphs.labeeb.data.arabic.ArabicArcadeBanks
import com.egyphs.labeeb.data.arabic.ArabicNormalizer
import com.egyphs.labeeb.data.arabic.CollapseTarget
import com.egyphs.labeeb.data.arabic.FallingPhraseItem
import com.egyphs.labeeb.data.arabic.JoinLetterRules
import com.egyphs.labeeb.data.arabic.RootFamily
import com.egyphs.labeeb.data.model.ArcadeModeId
import com.egyphs.labeeb.data.model.RainArenaDefaults
import com.egyphs.labeeb.data.model.buildInitialRainSeeds
import com.egyphs.labeeb.data.model.buildNonRepeatingProverbRainRound
import com.egyphs.labeeb.data.model.computeMinRainLaneGapNorm
import com.egyphs.labeeb.data.model.enforceRainLaneSeparation
import com.egyphs.labeeb.data.model.pickFreeRainLane
import com.egyphs.labeeb.ui.components.BevelButton
import com.egyphs.labeeb.ui.components.BevelCard
import com.egyphs.labeeb.ui.components.DiwanBackground
import com.egyphs.labeeb.ui.components.DiwanTopBar
import com.egyphs.labeeb.ui.components.ModePill
import com.egyphs.labeeb.ui.theme.ArabicLineHeightStyle
import com.egyphs.labeeb.ui.theme.ArabicPlatformTextStyle
import com.egyphs.labeeb.ui.theme.LocalDiwanPalette
import com.egyphs.labeeb.ui.theme.LocalReducedMotion
import com.egyphs.labeeb.ui.theme.NotoKufiFontFamily
import com.egyphs.labeeb.ui.theme.RobotoNumericFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

private data class RainDrop(
  val uid: Long,
  val item: FallingPhraseItem,
  val lane: Int,
  val yNorm: Float
)

/**
 * A1: مطر الأمثال (Proverb Rain) — Mood: عاصفة الفوانيس
 * - 90-second timer frozen until the player's first tap
 * - 4–6 non-overlapping falling cards in the air at all times across 3 lanes
 * - Clear color/border contrast: green + gold border for valid proverbs, red + coral border for traps
 */
@Composable
fun ProverbRainScreen(
  items: List<FallingPhraseItem>,
  coins: Int,
  sfxEnabled: Boolean,
  onSpendCoins: (Int, () -> Unit) -> Unit,
  onFinish: (score: Int, bestStreak: Int, bonusCoins: Int) -> Unit,
  onToggleSfx: () -> Unit,
  onBack: () -> Unit,
  onCorrectSfx: () -> Unit = {},
  onWrongSfx: () -> Unit = {},
  onTickSfx: () -> Unit = {},
  onHeartLostSfx: () -> Unit = {},
  onLevelLoseSfx: () -> Unit = {}
) {
  val palette = LocalDiwanPalette.current
  val reducedMotion = LocalReducedMotion.current
  BackHandler(onBack = onBack)

  val totalRoundSeconds = RainArenaDefaults.ARCADE_ROUND_SECONDS
  var roundKey by remember { mutableIntStateOf(0) }
  var hasPlayerTouched by remember(roundKey) { mutableStateOf(false) }
  var timeLeftSec by remember(roundKey) { mutableIntStateOf(totalRoundSeconds) }
  var score by remember(roundKey) { mutableIntStateOf(0) }
  var streak by remember(roundKey) { mutableIntStateOf(0) }
  var bestStreak by remember(roundKey) { mutableIntStateOf(0) }
  var lives by remember(roundKey) { mutableIntStateOf(3) }
  var slowMoActive by remember(roundKey) { mutableStateOf(false) }
  var shieldActive by remember(roundKey) { mutableStateOf(false) }
  var gameOver by remember(roundKey) { mutableStateOf(false) }
  var feedbackText by remember(roundKey) { mutableStateOf("المؤقت متجمّد حتى أول لمسة — يظهر ✓ بالأخضر للصح و⚠ بالأحمر للخطأ عند اللمس") }
  var feedbackIsPositive by remember(roundKey) { mutableStateOf<Boolean?>(null) }
  var wrongPins by remember(roundKey) { mutableStateOf<Set<Long>>(emptySet()) }
  var correctPins by remember(roundKey) { mutableStateOf<Set<Long>>(emptySet()) }
  var minLaneGapNorm by remember(roundKey) { mutableFloatStateOf(0.28f) }
  var wrongShakeTick by remember(roundKey) { mutableIntStateOf(0) }
  var lastTickedSec by remember(roundKey) { mutableIntStateOf(-1) }
  val wrongShake = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(wrongShakeTick) {
    if (wrongShakeTick > 0 && !reducedMotion) {
      wrongShake.snapTo(0f)
      listOf(-10f, 10f, -8f, 8f, -5f, 5f, 0f).forEach { target ->
        wrongShake.animateTo(target, tween(38))
      }
    }
  }

  val pool = remember(roundKey, items) {
    val src = items.ifEmpty { ArabicArcadeBanks.PROVERB_RAIN_ITEMS }
    buildNonRepeatingProverbRainRound(
      items = src,
      normalize = ArabicNormalizer::normalize,
      rng = Random(roundKey * 97 + System.currentTimeMillis().toInt())
    )
  }
  val validPool = remember(pool) { pool.filter { it.isValid }.ifEmpty { pool } }
  val shownNormsInRound = remember(roundKey, items) { mutableSetOf<String>() }
  var lastTemplateKey by remember(roundKey, items) { mutableStateOf("") }
  var nextPoolIdx by remember(roundKey) { mutableIntStateOf(0) }
  var uidCounter by remember(roundKey) { mutableLongStateOf(1L) }
  var drops by remember(roundKey) { mutableStateOf(emptyList<RainDrop>()) }
  var rainTick by remember(roundKey) { mutableFloatStateOf(0f) }

  fun pickCandidateFrom(
    candidates: List<FallingPhraseItem>,
    activeNorms: Set<String>,
    avoidTemplateKey: String
  ): Pair<FallingPhraseItem, Int>? {
    if (candidates.isEmpty()) return null
    val size = candidates.size
    val safeStart = ((nextPoolIdx % size) + size) % size
    for (offset in 0 until size) {
      val idx = (safeStart + offset) % size
      val candidate = candidates[idx]
      val norm = ArabicNormalizer.normalize(candidate.text)
      if (norm in activeNorms || norm in shownNormsInRound) continue
      if (avoidTemplateKey.isNotEmpty() && candidate.templateKey.isNotEmpty() && candidate.templateKey == avoidTemplateKey) {
        continue
      }
      return candidate to ((idx + 1) % size)
    }
    return null
  }

  fun pickNextItem(currentDrops: List<RainDrop>): FallingPhraseItem? {
    val activeNorms = currentDrops.map { ArabicNormalizer.normalize(it.item.text) }.toSet()
    val validInAir = currentDrops.count { it.item.isValid }
    val needValid = validInAir < 2
    val primaryPool = if (needValid) validPool else pool
    val picked = pickCandidateFrom(primaryPool, activeNorms, lastTemplateKey)
      ?: pickCandidateFrom(pool, activeNorms, lastTemplateKey)
      ?: pickCandidateFrom(primaryPool, activeNorms, "")
      ?: pickCandidateFrom(pool, activeNorms, "")
      ?: return null
    val chosen = picked.first
    nextPoolIdx = picked.second
    shownNormsInRound.add(ArabicNormalizer.normalize(chosen.text))
    lastTemplateKey = chosen.templateKey
    return chosen
  }

  val latestDrops by rememberUpdatedState(drops)
  val latestHasTouched by rememberUpdatedState(hasPlayerTouched)
  val latestShield by rememberUpdatedState(shieldActive)
  val latestLives by rememberUpdatedState(lives)
  val latestScore by rememberUpdatedState(score)
  val latestBestStreak by rememberUpdatedState(bestStreak)
  val latestMinGapNorm by rememberUpdatedState(minLaneGapNorm)
  val latestWrongPins by rememberUpdatedState(wrongPins)
  val latestCorrectPins by rememberUpdatedState(correctPins)

  // Seed initial 6 staggered words immediately when round starts
  LaunchedEffect(roundKey) {
    val seeds = buildInitialRainSeeds(latestMinGapNorm, desiredCount = RainArenaDefaults.MIN_VISIBLE_WORDS)
    val initial = mutableListOf<RainDrop>()
    seeds.forEach { pos ->
      val item = pickNextItem(initial) ?: return@forEach
      uidCounter++
      initial.add(
        RainDrop(
          uid = uidCounter,
          item = item,
          lane = pos.lane,
          yNorm = pos.yNorm
        )
      )
    }
    drops = initial
  }

  // Tick once per second during the final 10 seconds only (never repeats for the same second)
  LaunchedEffect(roundKey, timeLeftSec, hasPlayerTouched, gameOver) {
    if (hasPlayerTouched && !gameOver && timeLeftSec in 1..10 && timeLeftSec != lastTickedSec) {
      lastTickedSec = timeLeftSec
      onTickSfx()
    }
  }

  // Round timer: stays frozen until first tap, then counts down totalRoundSeconds (100s)
  LaunchedEffect(roundKey, hasPlayerTouched, gameOver) {
    if (!hasPlayerTouched || gameOver) return@LaunchedEffect
    while (timeLeftSec > 0 && !gameOver) {
      delay(1_000L)
      timeLeftSec--
    }
    if (!gameOver && timeLeftSec <= 0) {
      gameOver = true
      onFinish(latestScore, latestBestStreak, (latestScore / 25).coerceAtMost(35))
    }
  }

  // Continuous falling tick across 3 lanes keeping 4–6 non-overlapping words in the air; revealed cards stay pinned in place
  LaunchedEffect(roundKey, gameOver, slowMoActive) {
    if (gameOver) return@LaunchedEffect
    var spawnAccumulatorMs = 0L
    while (!gameOver) {
      delay(32L)
      spawnAccumulatorMs += 32L
      rainTick = (rainTick + 0.02f) % 100f
      val speedRamp = (latestScore / 2600f).coerceAtMost(0.0048f)
      val step = if (slowMoActive) 0.0040f else (0.0068f + speedRamp)
      val pinned = latestWrongPins + latestCorrectPins

      val moved = mutableListOf<RainDrop>()
      var currentLives = latestLives
      for (drop in latestDrops) {
        if (drop.uid in pinned) {
          moved.add(drop)
          continue
        }
        val nextY = drop.yNorm + step
        if (nextY >= 0.92f) {
          if (latestHasTouched) {
            if (drop.item.isValid) {
              if (latestShield) {
                shieldActive = false
                feedbackIsPositive = null
                feedbackText = "درع لبيب حماك من خسارة قلب!"
              } else {
                currentLives = (currentLives - 1).coerceAtLeast(0)
                lives = currentLives
                streak = 0
                wrongShakeTick++
                feedbackIsPositive = false
                feedbackText = "⚠ فاتك مثل صحيح: «${drop.item.text}»"
                if (currentLives <= 0) {
                  onLevelLoseSfx()
                  gameOver = true
                  onFinish(latestScore, latestBestStreak, (latestScore / 25).coerceAtMost(35))
                  break
                } else {
                  onHeartLostSfx()
                }
              }
            } else {
              feedbackIsPositive = true
              feedbackText = "أحسنت تجنّب الفخ!"
            }
          }
        } else {
          moved.add(drop.copy(yNorm = nextY))
        }
      }

      if (!gameOver) {
        val separated = enforceRainLaneSeparation(
          items = moved,
          minLaneGapNorm = latestMinGapNorm,
          laneOf = { it.lane },
          yNormOf = { it.yNorm },
          copyWithY = { item, y -> if (item.uid in pinned) item else item.copy(yNorm = y) }
        ).toMutableList()

        // Immediately top up below 4 words; fast spawn up to 6 words
        while (separated.size < RainArenaDefaults.MIN_WORDS_IN_AIR) {
          val lane = pickFreeRainLane(separated, latestMinGapNorm, { it.lane }, { it.yNorm }) ?: break
          val nextItem = pickNextItem(separated) ?: break
          uidCounter++
          separated.add(
            RainDrop(
              uid = uidCounter,
              item = nextItem,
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
            val nextItem = pickNextItem(separated)
            if (nextItem != null) {
              uidCounter++
              separated.add(
                RainDrop(
                  uid = uidCounter,
                  item = nextItem,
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
  }

  LaunchedEffect(slowMoActive) {
    if (slowMoActive) {
      delay(6_000L)
      slowMoActive = false
    }
  }

  fun onTapDrop(drop: RainDrop) {
    if (gameOver || drop.uid in wrongPins || drop.uid in correctPins) return
    if (!hasPlayerTouched) {
      hasPlayerTouched = true
    }
    if (drop.item.isValid) {
      onCorrectSfx()
      correctPins = correctPins + drop.uid
      val bonus = 15 + streak * 3
      score += bonus
      streak++
      bestStreak = maxOf(bestStreak, streak)
      feedbackIsPositive = true
      feedbackText = "ممتاز! ✓ مثل صحيح (+$bonus)"
      scope.launch {
        delay(RainArenaDefaults.CORRECT_REVEAL_HOLD_MS)
        correctPins = correctPins - drop.uid
        val remaining = drops.filterNot { it.uid == drop.uid }.toMutableList()
        while (remaining.size < RainArenaDefaults.MIN_WORDS_IN_AIR) {
          val lane = pickFreeRainLane(remaining, minLaneGapNorm, { it.lane }, { it.yNorm }) ?: break
          val nextItem = pickNextItem(remaining) ?: break
          uidCounter++
          remaining.add(RainDrop(uid = uidCounter, item = nextItem, lane = lane, yNorm = 0f))
        }
        drops = remaining
      }
    } else {
      onWrongSfx()
      wrongShakeTick++
      wrongPins = wrongPins + drop.uid
      if (shieldActive) {
        shieldActive = false
        feedbackIsPositive = null
        feedbackText = "درع الخطأ امتص ${drop.item.labelHint}!"
      } else {
        lives = (lives - 1).coerceAtLeast(0)
        streak = 0
        feedbackIsPositive = false
        feedbackText = "⚠ فخ! «${drop.item.text}» (${drop.item.labelHint})"
        if (lives <= 0) {
          onLevelLoseSfx()
        } else {
          onHeartLostSfx()
        }
      }
      scope.launch {
        delay(RainArenaDefaults.WRONG_REVEAL_HOLD_MS)
        wrongPins = wrongPins - drop.uid
        val remaining = drops.filterNot { it.uid == drop.uid }.toMutableList()
        while (remaining.size < RainArenaDefaults.MIN_WORDS_IN_AIR) {
          val lane = pickFreeRainLane(remaining, minLaneGapNorm, { it.lane }, { it.yNorm }) ?: break
          val nextItem = pickNextItem(remaining) ?: break
          uidCounter++
          remaining.add(RainDrop(uid = uidCounter, item = nextItem, lane = lane, yNorm = 0f))
        }
        drops = remaining
        if (lives <= 0 && !gameOver) {
          gameOver = true
          onFinish(score, bestStreak, (score / 25).coerceAtMost(35))
        }
      }
    }
  }

  DiwanBackground {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .graphicsLayer { translationX = wrongShake.value }
    ) {
      DiwanTopBar(ArcadeModeId.PROVERB_RAIN.titleAr, coins, onBack, sfxEnabled = sfxEnabled, onToggleSfx = onToggleSfx)
      if (gameOver) {
        ArcadeResultOverlay(
          mode = ArcadeModeId.PROVERB_RAIN,
          score = score,
          bestStreak = bestStreak,
          bonusCoins = (score / 25).coerceAtMost(35),
          onReplay = { roundKey++ },
          onExit = onBack
        )
        return@Column
      }

      Column(
        modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        ArcadeHudStrip(score = score, streak = streak, lives = lives)
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          ModePill(ArcadeModeId.PROVERB_RAIN.moodAr, Color(0xFF1E8878))
          if (slowMoActive) ModePill("تبطيء الزمن", palette.brassGold, palette.onGold)
          if (shieldActive) ModePill("درع جاهز", palette.success)
          Spacer(Modifier.weight(1f))
          Surface(
            shape = RoundedCornerShape(50),
            color = palette.cardSurface,
            border = BorderStroke(
              1.5.dp,
              when {
                !hasPlayerTouched -> palette.primaryTeal
                timeLeftSec <= 12 -> palette.crimson
                else -> palette.brassGold
              }
            ),
            modifier = Modifier.testTag("arcade_rain_timer_pill")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = "الوقت",
                tint = when {
                  !hasPlayerTouched -> palette.primaryTeal
                  timeLeftSec <= 12 -> palette.crimson
                  else -> palette.accentGoldText
                },
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = if (!hasPlayerTouched) "${timeLeftSec}ث (متجمّد)" else "${timeLeftSec}ث",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = RobotoNumericFontFamily),
                color = if (!hasPlayerTouched) palette.primaryTeal else if (timeLeftSec <= 12) palette.crimson else palette.textPrimary
              )
            }
          }
        }

        // Round timer progress bar (stays full & frozen until first touch)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            .background(palette.slotInset)
            .border(1.dp, palette.cardBorder, RoundedCornerShape(50))
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth((timeLeftSec / totalRoundSeconds.toFloat()).coerceIn(0f, 1f))
              .height(8.dp)
              .background(
                when {
                  !hasPlayerTouched -> palette.primaryTeal
                  timeLeftSec <= 12 -> palette.crimson
                  else -> palette.brassGold
                }
              )
          )
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = when (feedbackIsPositive) {
            true -> palette.success.copy(alpha = 0.18f)
            false -> palette.crimson.copy(alpha = 0.18f)
            null -> palette.cardSurface
          },
          border = BorderStroke(
            1.dp,
            when (feedbackIsPositive) {
              true -> palette.success
              false -> palette.crimson
              null -> palette.cardBorder
            }
          ),
          modifier = Modifier.fillMaxWidth().testTag("arcade_rain_toast")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            if (feedbackIsPositive != null) {
              Icon(
                imageVector = if (feedbackIsPositive == true) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (feedbackIsPositive == true) palette.success else palette.crimson,
                modifier = Modifier.size(16.dp)
              )
            }
            Text(
              text = feedbackText,
              style = MaterialTheme.typography.bodySmall,
              color = when (feedbackIsPositive) {
                true -> if (palette.isDark) Color(0xFF9DF2C8) else palette.success
                false -> palette.crimson
                null -> palette.textSecondary
              },
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        // Playable 3-lane falling arena (LTR geometry internally so translationX lanes never flip)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
          BoxWithConstraints(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .clip(RoundedCornerShape(22.dp))
              .background(
                Brush.verticalGradient(
                  listOf(Color(0xFF07120F), Color(0xFF0E2A22))
                )
              )
              .border(1.5.dp, Color(0xFF1E8878).copy(alpha = 0.7f), RoundedCornerShape(22.dp))
              .padding(8.dp)
          ) {
            val density = LocalDensity.current
            val arenaW = constraints.maxWidth.toFloat()
            val arenaH = constraints.maxHeight.toFloat()
            val laneW = arenaW / 3f
            val cardGapPx = with(density) { 4.dp.toPx() }
            val cardW = with(density) { (laneW - cardGapPx * 2).toDp() }
            val cardHeightDp = 74.dp
            val cardHeightPx = with(density) { cardHeightDp.toPx() }
            val verticalGapPx = with(density) { 12.dp.toPx() }
            val maxFallY = (arenaH - cardHeightPx).coerceAtLeast(1f)

            val measuredGapNorm = computeMinRainLaneGapNorm(cardHeightPx, verticalGapPx, maxFallY)
            LaunchedEffect(measuredGapNorm) {
              minLaneGapNorm = measuredGapNorm
            }

            // Single Canvas for lane guides & gentle rain streaks
            Canvas(modifier = Modifier.fillMaxSize()) {
              val w = size.width
              val h = size.height
              for (col in 1..2) {
                val x = w * (col / 3f)
                drawLine(
                  color = Color(0xFFF2C56B).copy(alpha = 0.20f),
                  start = Offset(x, 0f),
                  end = Offset(x, h),
                  strokeWidth = 1.5f
                )
              }
              if (!reducedMotion) {
                for (i in 0..8) {
                  val x = w * ((i * 0.115f + 0.05f) % 1f)
                  val yStart = ((rainTick * 42f + i * 79f) % h)
                  drawLine(
                    color = Color(0xFF3FA57A).copy(alpha = 0.18f),
                    start = Offset(x, yStart),
                    end = Offset(x, (yStart + 24f).coerceAtMost(h)),
                    strokeWidth = 2f
                  )
                }
              }
            }

            drops.forEach { drop ->
              val isCorrectPin = drop.uid in correctPins
              val isWrongPin = drop.uid in wrongPins
              val isRevealed = isCorrectPin || isWrongPin
              val xPx = drop.lane * laneW + cardGapPx
              val yPx = (drop.yNorm * maxFallY).coerceIn(0f, maxFallY)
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
                onClick = { onTapDrop(drop) },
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
                  .testTag("rain_drop_${drop.uid}")
              ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                  Column(
                    modifier = Modifier
                      .fillMaxSize()
                      .padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                  ) {
                    if (isRevealed) {
                      Icon(
                        imageVector = if (isCorrectPin) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                        contentDescription = if (isCorrectPin) "صحيح" else "خطأ",
                        tint = if (isCorrectPin) palette.brassGold else Color(0xFFFFD1C9),
                        modifier = Modifier.size(15.dp)
                      )
                      Spacer(Modifier.height(2.dp))
                    }
                    Text(
                      text = drop.item.text,
                      style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = NotoKufiFontFamily,
                        fontSize = if (drop.item.text.length > 15) 13.sp else 15.sp,
                        lineHeight = 22.sp,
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

      ArcadePowerUpDock(
        mode = ArcadeModeId.PROVERB_RAIN,
        coins = coins,
        primaryActive = slowMoActive,
        secondaryActive = shieldActive,
        onPrimary = { onSpendCoins(15) { slowMoActive = true; feedbackText = "تبطيء الزمن مفعّل!" } },
        onSecondary = { onSpendCoins(15) { shieldActive = true; feedbackText = "درع الخطأ الواحد جاهز!" } }
      )
    }
  }
}

/**
 * A2: ثعبان الجذور (Root Snake) — Mood: سلسلة الجذر
 * - Fixed top root badge `«جذر: ك ت ب»`
 * - Gold `#F2C56B` chain showing linked derivatives
 * - Wrong click flashes red + horizontal shake WITHOUT breaking the chain
 * - 60-second timer bar ends the round smoothly when expired
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RootSnakeScreen(
  familiesInput: List<RootFamily>,
  coins: Int,
  sfxEnabled: Boolean,
  onSpendCoins: (Int, () -> Unit) -> Unit,
  onFinish: (score: Int, bestStreak: Int, bonusCoins: Int) -> Unit,
  onToggleSfx: () -> Unit,
  onBack: () -> Unit,
  onCorrectSfx: () -> Unit = {},
  onWrongSfx: () -> Unit = {}
) {
  val palette = LocalDiwanPalette.current
  val reducedMotion = LocalReducedMotion.current
  BackHandler(onBack = onBack)

  var roundKey by remember { mutableIntStateOf(0) }
  val families = remember(roundKey, familiesInput) {
    val src = familiesInput.ifEmpty { ArabicArcadeBanks.ROOT_FAMILIES }
    src.shuffled(Random(roundKey * 43 + 11))
  }
  var familyIdx by remember(roundKey) { mutableIntStateOf(0) }
  var score by remember(roundKey) { mutableIntStateOf(0) }
  var streak by remember(roundKey) { mutableIntStateOf(0) }
  var bestStreak by remember(roundKey) { mutableIntStateOf(0) }
  var timeLeftSec by remember(roundKey) { mutableIntStateOf(60) }
  var gameOver by remember(roundKey) { mutableStateOf(false) }
  var statusMsg by remember(roundKey) { mutableStateOf("اختر الكلمات المشتقة — يظهر ✓ بالأخضر للصح و⚠ بالأحمر للخطأ عند اللمس") }
  var statusIsPositive by remember(roundKey) { mutableStateOf<Boolean?>(null) }
  var advancingFamily by remember(roundKey) { mutableStateOf(false) }
  val selectedWords = remember(roundKey, familyIdx) { mutableStateListOf<String>() }
  var wrongWord by remember(roundKey) { mutableStateOf<String?>(null) }
  var wrongShakeTick by remember(roundKey) { mutableIntStateOf(0) }
  val scope = rememberCoroutineScope()

  val shakeAnim = remember { Animatable(0f) }
  val screenShake = remember { Animatable(0f) }
  LaunchedEffect(wrongShakeTick) {
    if (wrongShakeTick > 0) {
      val shownWord = wrongWord
      if (!reducedMotion) {
        shakeAnim.snapTo(0f)
        launch {
          screenShake.snapTo(0f)
          listOf(-10f, 10f, -8f, 8f, -5f, 5f, 0f).forEach { target ->
            screenShake.animateTo(target, tween(38))
          }
        }
        shakeAnim.animateTo(1f, tween(300))
      }
      delay(RainArenaDefaults.WRONG_REVEAL_HOLD_MS)
      if (wrongWord == shownWord) {
        wrongWord = null
      }
    }
  }

  val latestScore by rememberUpdatedState(score)
  val latestBestStreak by rememberUpdatedState(bestStreak)

  // 60-second round timer
  LaunchedEffect(roundKey, gameOver) {
    if (gameOver) return@LaunchedEffect
    while (timeLeftSec > 0 && !gameOver) {
      delay(1_000L)
      timeLeftSec--
    }
    if (!gameOver) {
      gameOver = true
      onFinish(latestScore, latestBestStreak, (latestScore / 25).coerceAtMost(35))
    }
  }

  val family = families[familyIdx % families.size]
  val gridWords = remember(family, familyIdx, roundKey) {
    val derived = family.derivedWords.distinct()
    val decoys = family.decoys.distinct().filter { it !in derived }
    (derived + decoys.take((9 - derived.size).coerceAtLeast(0)))
      .shuffled(Random(familyIdx * 19 + 5))
  }

  DiwanBackground {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .graphicsLayer { translationX = screenShake.value }
    ) {
      DiwanTopBar(ArcadeModeId.ROOT_SNAKE.titleAr, coins, onBack, sfxEnabled = sfxEnabled, onToggleSfx = onToggleSfx)
      if (gameOver) {
        ArcadeResultOverlay(
          ArcadeModeId.ROOT_SNAKE, score, bestStreak, (score / 25).coerceAtMost(35),
          onReplay = { roundKey++ }, onExit = onBack
        )
        return@Column
      }

      Column(
        modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // HUD row with 60s countdown
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          ModePill("النقاط: $score", palette.primaryTeal)
          ModePill("سلسلة ×$streak", palette.brassGold, palette.onGold)
          Spacer(Modifier.weight(1f))
          Surface(
            shape = RoundedCornerShape(50),
            color = palette.cardSurface,
            border = BorderStroke(1.5.dp, if (timeLeftSec <= 10) palette.crimson else palette.brassGold)
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = "الوقت",
                tint = if (timeLeftSec <= 10) palette.crimson else palette.accentGoldText,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = "${timeLeftSec}ث",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = RobotoNumericFontFamily),
                color = if (timeLeftSec <= 10) palette.crimson else palette.textPrimary
              )
            }
          }
        }

        // 60-second timer progress bar
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(50))
            .background(palette.slotInset)
            .border(1.dp, palette.cardBorder, RoundedCornerShape(50))
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth((timeLeftSec / 60f).coerceIn(0f, 1f))
              .height(10.dp)
              .background(if (timeLeftSec <= 10) palette.crimson else palette.brassGold)
          )
        }

        // Fixed root badge + gold connected chain
        BevelCard(
          containerColor = if (palette.isDark) Color(0xFF102A22) else Color(0xFFFFF8E8),
          borderColor = palette.brassGold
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
              modifier = Modifier.testTag("arcade_snake_root_badge")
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
            ModePill("التقدم: ${selectedWords.size} / ${family.derivedWords.size}", palette.primaryTeal)
          }

          Spacer(Modifier.height(10.dp))
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            if (selectedWords.isEmpty()) {
              Text(
                text = "اختر أول مشتق لتشكيل السلسلة",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
              )
            } else {
              selectedWords.forEachIndexed { idx, w ->
                ModePill(
                  text = if (idx == 0) "✓ $w" else "← ✓ $w",
                  backgroundColor = palette.success,
                  contentColor = Color.White
                )
              }
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = when (statusIsPositive) {
            true -> palette.success.copy(alpha = 0.18f)
            false -> palette.crimson.copy(alpha = 0.18f)
            null -> palette.cardSurface
          },
          border = BorderStroke(
            1.dp,
            when (statusIsPositive) {
              true -> palette.success
              false -> palette.crimson
              null -> palette.cardBorder
            }
          ),
          modifier = Modifier.fillMaxWidth().testTag("arcade_snake_toast")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            if (statusIsPositive != null) {
              Icon(
                imageVector = if (statusIsPositive == true) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (statusIsPositive == true) palette.success else palette.crimson,
                modifier = Modifier.size(16.dp)
              )
            }
            Text(
              text = statusMsg,
              style = MaterialTheme.typography.bodySmall,
              color = when (statusIsPositive) {
                true -> if (palette.isDark) Color(0xFF9DF2C8) else palette.success
                false -> palette.crimson
                null -> palette.textSecondary
              }
            )
          }
        }

        gridWords.chunked(3).forEach { row ->
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { word ->
              val picked = word in selectedWords
              val isWrong = wrongWord == word
              val shakePx = if (isWrong && !reducedMotion) sin(shakeAnim.value * Math.PI * 6).toFloat() * 8f else 0f
              BevelButton(
                text = word,
                onClick = {
                  if (picked || gameOver || advancingFamily) return@BevelButton
                  if (word in family.derivedWords) {
                    onCorrectSfx()
                    selectedWords.add(word)
                    score += 20 + streak * 2
                    streak++
                    bestStreak = maxOf(bestStreak, streak)
                    statusIsPositive = true
                    statusMsg = "أحسنت! ✓ «$word» من جذر ${family.letters.joinToString(" · ")}"
                    if (selectedWords.size >= family.derivedWords.size) {
                      score += 35
                      advancingFamily = true
                      statusMsg = "أتممت السلسلة! ✓ +35 مكافأة جذر جديد"
                      scope.launch {
                        delay(RainArenaDefaults.CORRECT_REVEAL_HOLD_MS)
                        advancingFamily = false
                        familyIdx++
                      }
                    }
                  } else {
                    onWrongSfx()
                    wrongWord = word
                    wrongShakeTick++
                    streak = 0
                    statusIsPositive = false
                    statusMsg = "⚠ «$word» ليس من جذر ${family.letters.joinToString(" · ")} — السلسلة مستمرة!"
                  }
                },
                enabled = !picked,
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
                minHeight = 60.dp,
                testTag = "arcade_snake_word_$word",
                modifier = Modifier
                  .weight(1f)
                  .graphicsLayer { translationX = shakePx }
              )
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
          }
        }
      }

      ArcadePowerUpDock(
        mode = ArcadeModeId.ROOT_SNAKE,
        coins = coins,
        onPrimary = {
          val remaining = family.derivedWords.firstOrNull { it !in selectedWords }
          if (remaining != null && !gameOver) {
            onSpendCoins(15) {
              selectedWords.add(remaining)
              score += 15
              statusMsg = "مغناطيس الجذر جذب «$remaining»!"
              if (selectedWords.size >= family.derivedWords.size) {
                score += 35
                familyIdx++
              }
            }
          }
        }
      )
    }
  }
}

private data class CollapseSnapshot(
  val board: List<Char>,
  val score: Int,
  val streak: Int,
  val movesLeft: Int
)

/**
 * Legacy helper retained so existing navigation/DB rows stay backwards-compatible,
 * hidden from the 4-mode Arcade Hub UI.
 */
@Composable
fun LetterCollapseScreen(
  targetsInput: List<CollapseTarget>,
  coins: Int,
  sfxEnabled: Boolean,
  onSpendCoins: (Int, () -> Unit) -> Unit,
  onFinish: (score: Int, bestStreak: Int, bonusCoins: Int) -> Unit,
  onToggleSfx: () -> Unit,
  onBack: () -> Unit
) {
  val palette = LocalDiwanPalette.current
  val reducedMotion = LocalReducedMotion.current
  BackHandler(onBack = onBack)

  val cols = 5
  val rows = 5
  val letterPool = remember { ArabicArcadeBanks.COLLAPSE_LETTERS }
  val targets = remember(targetsInput) { targetsInput.ifEmpty { ArabicArcadeBanks.COLLAPSE_TARGETS } }

  fun makeBoard(seed: Int): List<Char> {
    val rng = Random(seed)
    return List(rows * cols) { letterPool[rng.nextInt(letterPool.size)] }
  }

  var roundKey by remember { mutableIntStateOf(0) }
  var board by remember(roundKey) { mutableStateOf(makeBoard(101 + roundKey)) }
  var undoSnapshot by remember(roundKey) { mutableStateOf<CollapseSnapshot?>(null) }
  var score by remember(roundKey) { mutableIntStateOf(0) }
  var streak by remember(roundKey) { mutableIntStateOf(0) }
  var bestStreak by remember(roundKey) { mutableIntStateOf(0) }
  var movesLeft by remember(roundKey) { mutableIntStateOf(15) }
  var hammerMode by remember(roundKey) { mutableStateOf(false) }
  var gameOver by remember(roundKey) { mutableStateOf(false) }
  var infoText by remember(roundKey) { mutableStateOf("اضغط على حرف للانهيار") }
  var wrongShakeTick by remember(roundKey) { mutableIntStateOf(0) }
  val wrongShake = remember { Animatable(0f) }

  LaunchedEffect(wrongShakeTick) {
    if (wrongShakeTick > 0 && !reducedMotion) {
      wrongShake.snapTo(0f)
      listOf(-10f, 10f, -8f, 8f, -5f, 5f, 0f).forEach { target ->
        wrongShake.animateTo(target, tween(38))
      }
    }
  }

  val currentTarget = targets[(15 - movesLeft).coerceAtLeast(0) % targets.size]

  fun collapseAt(index: Int, breakSingle: Boolean) {
    if (gameOver) return
    val target = board[index]
    val toClear = mutableSetOf(index)

    if (!breakSingle) {
      val queue = ArrayDeque<Int>()
      queue.add(index)
      while (queue.isNotEmpty()) {
        val cur = queue.removeFirst()
        val cr = cur / cols
        val cc = cur % cols
        val candidates = mutableListOf<Int>()
        if (cr > 0) candidates.add((cr - 1) * cols + cc)
        if (cr < rows - 1) candidates.add((cr + 1) * cols + cc)
        if (cc > 0 && !JoinLetterRules.isNonJoining(board[cur])) {
          candidates.add(cr * cols + (cc - 1))
        }
        if (cc < cols - 1) {
          val rightIdx = cr * cols + (cc + 1)
          if (!JoinLetterRules.isNonJoining(board[rightIdx])) candidates.add(rightIdx)
        }
        candidates.forEach { n ->
          if (n !in toClear && board[n] == target) {
            toClear.add(n)
            queue.add(n)
          }
        }
      }
    }

    undoSnapshot = CollapseSnapshot(board = board, score = score, streak = streak, movesLeft = movesLeft)
    val mutable = board.toMutableList()
    toClear.forEach { mutable[it] = ' ' }

    val rng = Random(System.currentTimeMillis().toInt() + score + movesLeft)
    for (c in 0 until cols) {
      val kept = mutableListOf<Char>()
      for (r in rows - 1 downTo 0) {
        val ch = mutable[r * cols + c]
        if (ch != ' ') kept.add(ch)
      }
      while (kept.size < rows) kept.add(letterPool[rng.nextInt(letterPool.size)])
      for (r in 0 until rows) {
        mutable[(rows - 1 - r) * cols + c] = kept[r]
      }
    }

    board = mutable
    val matchesTarget = target in currentTarget.word
    if (!matchesTarget) {
      wrongShakeTick++
    }
    val chainBonus = toClear.size * toClear.size * 4
    val gain = toClear.size * 10 + chainBonus + (if (matchesTarget) 15 else 0)
    score += gain
    streak = if (toClear.size > 1 || matchesTarget) streak + 1 else 0
    bestStreak = maxOf(bestStreak, streak)
    movesLeft--
    infoText = "انهارت ${toClear.size} خانة (+$gain)"
    if (movesLeft <= 0) {
      gameOver = true
      onFinish(score, bestStreak, (score / 30).coerceAtMost(35))
    }
  }

  DiwanBackground {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .graphicsLayer { translationX = wrongShake.value }
    ) {
      DiwanTopBar(ArcadeModeId.LETTER_COLLAPSE.titleAr, coins, onBack, sfxEnabled = sfxEnabled, onToggleSfx = onToggleSfx)
      if (gameOver) {
        ArcadeResultOverlay(
          ArcadeModeId.LETTER_COLLAPSE, score, bestStreak, (score / 30).coerceAtMost(35),
          onReplay = { roundKey++ }, onExit = onBack
        )
        return@Column
      }

      Column(
        modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        ArcadeHudStrip(score, streak, movesLeft.coerceAtMost(3))
        Text(
          text = "$infoText\n${currentTarget.note}",
          style = MaterialTheme.typography.bodyMedium,
          color = palette.textSecondary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              for (c in 0 until cols) {
                val idx = r * cols + c
                val ch = board[idx]
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (JoinLetterRules.isNonJoining(ch)) palette.crimson else palette.primaryTeal)
                    .clickable {
                      collapseAt(idx, breakSingle = hammerMode)
                      hammerMode = false
                    },
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = ch.toString(),
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = NotoKufiFontFamily, fontWeight = FontWeight.ExtraBold),
                    color = Color.White
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
