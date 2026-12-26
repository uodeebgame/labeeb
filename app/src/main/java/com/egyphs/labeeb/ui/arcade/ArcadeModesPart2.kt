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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Flag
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
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egyphs.labeeb.data.arabic.ArabicArcadeBanks
import com.egyphs.labeeb.data.arabic.ArabicNormalizer
import com.egyphs.labeeb.data.arabic.RootGridPuzzle
import com.egyphs.labeeb.data.arabic.TashkeelChallenge
import com.egyphs.labeeb.data.arabic.TrainCarPrompt
import com.egyphs.labeeb.data.model.ArcadeModeId
import com.egyphs.labeeb.data.model.RainArenaDefaults
import com.egyphs.labeeb.ui.components.BevelButton
import com.egyphs.labeeb.ui.components.BevelCard
import com.egyphs.labeeb.ui.components.DiwanBackground
import com.egyphs.labeeb.ui.components.DiwanTopBar
import com.egyphs.labeeb.ui.components.HarakaBadgeRow
import com.egyphs.labeeb.ui.components.HarakaType
import com.egyphs.labeeb.ui.components.ModePill
import com.egyphs.labeeb.ui.components.buildStyledHarakatWord
import com.egyphs.labeeb.ui.theme.ArabicLineHeightStyle
import com.egyphs.labeeb.ui.theme.ArabicPlatformTextStyle
import com.egyphs.labeeb.ui.theme.LocalDiwanPalette
import com.egyphs.labeeb.ui.theme.LocalReducedMotion
import com.egyphs.labeeb.ui.theme.NotoKufiFontFamily
import com.egyphs.labeeb.ui.theme.NotoSansArabicFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * A4: قافلة التشكيل (Tashkeel Caravan) — Mood: إيقاع القافلة
 * - Displays the contextual Arabic sentence with the target baseWord highlighted in gold
 * - Shows 2 diacritic variants of the SAME word with bold harakat
 * - Animated caravan moving smoothly along a rail track via graphicsLayer
 */
@Composable
fun TashkeelCaravanScreen(
  challengesInput: List<TashkeelChallenge>,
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
  val challenges = remember(roundKey, challengesInput) {
    val src = challengesInput.ifEmpty { ArabicArcadeBanks.TASHKEEL_CHALLENGES }
    src.shuffled(Random(roundKey * 59 + 3))
  }
  var idx by remember(roundKey) { mutableIntStateOf(0) }
  var score by remember(roundKey) { mutableIntStateOf(0) }
  var streak by remember(roundKey) { mutableIntStateOf(0) }
  var bestStreak by remember(roundKey) { mutableIntStateOf(0) }
  var lives by remember(roundKey) { mutableIntStateOf(3) }
  var frozen by remember(roundKey) { mutableStateOf(false) }
  var railPos by remember(roundKey) { mutableFloatStateOf(0f) }
  var gameOver by remember(roundKey) { mutableStateOf(false) }
  var msg by remember(roundKey) { mutableStateOf("اختر ضبط الكلمة الصحيح — يظهر ✓ بالأخضر للصح و⚠ بالأحمر للخطأ عند اللمس") }
  var msgIsPositive by remember(roundKey) { mutableStateOf<Boolean?>(null) }
  var tappedReveal by remember(roundKey) { mutableStateOf<Pair<String, Boolean>?>(null) }
  var wrongShakeTick by remember(roundKey) { mutableIntStateOf(0) }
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

  val current = challenges[idx % challenges.size]
  val sentenceText = remember(current) {
    current.sentence.ifBlank {
      ArabicArcadeBanks.defaultSentenceFor(current.baseWord, current.vocalizedAnswer, current.promptMeaning)
    }
  }
  val swapped = (idx % 2) == 1
  val rightWord = if (swapped) current.decoyVocalized else current.vocalizedAnswer
  val rightLabel = if (swapped) current.decoyName else current.harakatName
  val leftWord = if (swapped) current.vocalizedAnswer else current.decoyVocalized
  val leftLabel = if (swapped) current.harakatName else current.decoyName

  val latestCurrent by rememberUpdatedState(current)
  val latestLives by rememberUpdatedState(lives)
  val latestScore by rememberUpdatedState(score)
  val latestBestStreak by rememberUpdatedState(bestStreak)

  LaunchedEffect(roundKey, frozen, tappedReveal, gameOver) {
    while (!gameOver && tappedReveal == null) {
      delay(40L)
      if (!frozen) {
        val speedRamp = (latestScore / 2500f).coerceAtMost(0.005f)
        railPos += 0.0075f + speedRamp
        if (railPos >= 1f) {
          railPos = 0f
          val nextLives = latestLives - 1
          lives = nextLives
          streak = 0
          wrongShakeTick++
          msgIsPositive = false
          msg = "⚠ وصلت القافلة! الصحيح كان ${latestCurrent.vocalizedAnswer} (${latestCurrent.harakatName})"
          idx++
          if (nextLives <= 0) {
            gameOver = true
            onFinish(latestScore, latestBestStreak, (latestScore / 25).coerceAtMost(35))
          }
        }
      }
    }
  }

  LaunchedEffect(frozen) {
    if (frozen) {
      delay(5_000L)
      frozen = false
    }
  }

  fun pick(chosenVocalized: String) {
    if (gameOver || tappedReveal != null) return
    val matched = ArabicNormalizer.matchesWithHarakat(chosenVocalized, current.vocalizedAnswer)
    tappedReveal = chosenVocalized to matched
    msgIsPositive = matched
    if (matched) {
      onCorrectSfx()
      val gain = 20 + streak * 3
      score += gain
      streak++
      bestStreak = maxOf(bestStreak, streak)
      msg = "تطابق دقيق! ✓ ${current.vocalizedAnswer} (+$gain)"
    } else {
      onWrongSfx()
      wrongShakeTick++
      lives--
      streak = 0
      msg = "⚠ انتبه للحركة! الصحيح: ${current.vocalizedAnswer} (${current.harakatName})"
    }

    val holdMs = if (matched) RainArenaDefaults.CORRECT_REVEAL_HOLD_MS else RainArenaDefaults.WRONG_REVEAL_HOLD_MS
    scope.launch {
      delay(holdMs)
      tappedReveal = null
      if (!matched && lives <= 0) {
        gameOver = true
        onFinish(score, bestStreak, (score / 25).coerceAtMost(35))
      } else {
        railPos = 0f
        idx++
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
      DiwanTopBar(ArcadeModeId.TASHKEEL_CARAVAN.titleAr, coins, onBack, sfxEnabled = sfxEnabled, onToggleSfx = onToggleSfx)
      if (gameOver) {
        ArcadeResultOverlay(
          ArcadeModeId.TASHKEEL_CARAVAN, score, bestStreak, (score / 25).coerceAtMost(35),
          onReplay = { roundKey++ }, onExit = onBack
        )
        return@Column
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        ArcadeHudStrip(score, streak, lives)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ModePill(ArcadeModeId.TASHKEEL_CARAVAN.moodAr, palette.success)
          if (frozen) ModePill("القافلة مجمّدة", palette.brassGold, palette.onGold)
        }

        // Contextual Arabic sentence + word meaning card
        BevelCard(
          containerColor = if (palette.isDark) Color(0xFF102A22) else Color(0xFFFFF8E8),
          borderColor = palette.brassGold
        ) {
          Text(
            text = "السياق في الجملة:",
            style = MaterialTheme.typography.labelLarge,
            color = palette.accentGoldText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
          )
          Spacer(Modifier.height(6.dp))
          Text(
            text = highlightWordInSentence(
              sentence = sentenceText,
              targetWord = current.baseWord,
              baseColor = palette.textPrimary,
              highlightColor = palette.accentGoldText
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
            color = palette.slotInset,
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "المعنى المطلوب لـ «${current.baseWord}»: ${current.promptMeaning}",
              style = MaterialTheme.typography.bodyMedium,
              color = palette.textSecondary,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
          }
        }

        // Animated Caravan Rail (single graphicsLayer translation along horizontal track)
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
            val bounceY = if (reducedMotion || frozen) 0f else sin(railPos * 40f) * 1.5f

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
              color = if (frozen) palette.brassGold else palette.success,
              border = BorderStroke(1.5.dp, palette.board),
              modifier = Modifier.graphicsLayer {
                translationX = (railPos.coerceIn(0f, 1f) * maxShift)
                translationY = bounceY
              }
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.DirectionsTransit,
                  contentDescription = "قافلة التشكيل",
                  tint = if (frozen) palette.onGold else Color.White,
                  modifier = Modifier.size(18.dp)
                )
              }
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = when (msgIsPositive) {
            true -> palette.success.copy(alpha = 0.18f)
            false -> palette.crimson.copy(alpha = 0.18f)
            null -> palette.cardSurface
          },
          border = BorderStroke(
            1.dp,
            when (msgIsPositive) {
              true -> palette.success
              false -> palette.crimson
              null -> palette.cardBorder
            }
          ),
          modifier = Modifier.fillMaxWidth().testTag("arcade_caravan_toast")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            if (msgIsPositive != null) {
              Icon(
                imageVector = if (msgIsPositive == true) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (msgIsPositive == true) palette.success else palette.crimson,
                modifier = Modifier.size(16.dp)
              )
            }
            Text(
              text = msg,
              style = MaterialTheme.typography.bodySmall,
              color = when (msgIsPositive) {
                true -> if (palette.isDark) Color(0xFF9DF2C8) else palette.success
                false -> palette.crimson
                null -> palette.textSecondary
              }
            )
          }
        }

        val rightHaraka = remember(rightWord, leftWord, rightLabel) {
          HarakaType.distinguishingFor(rightWord, leftWord, rightLabel)
        }
        val leftHaraka = remember(leftWord, rightWord, leftLabel) {
          HarakaType.distinguishingFor(leftWord, rightWord, leftLabel)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          TashkeelChoiceCard(
            vocalized = rightWord,
            harakatLabel = rightLabel,
            harakaType = rightHaraka,
            isCorrect = tappedReveal?.let { it.first == rightWord && it.second } == true,
            isWrong = tappedReveal?.let { it.first == rightWord && !it.second } == true,
            onClick = { pick(rightWord) },
            testTag = "arcade_caravan_choice_0",
            modifier = Modifier.weight(1f)
          )
          TashkeelChoiceCard(
            vocalized = leftWord,
            harakatLabel = leftLabel,
            harakaType = leftHaraka,
            isCorrect = tappedReveal?.let { it.first == leftWord && it.second } == true,
            isWrong = tappedReveal?.let { it.first == leftWord && !it.second } == true,
            onClick = { pick(leftWord) },
            testTag = "arcade_caravan_choice_1",
            modifier = Modifier.weight(1f)
          )
        }
      }

      ArcadePowerUpDock(
        mode = ArcadeModeId.TASHKEEL_CARAVAN,
        coins = coins,
        primaryActive = frozen,
        onPrimary = { onSpendCoins(15) { frozen = true; msgIsPositive = null; msg = "تم تجميد القافلة مؤقتاً!" } }
      )
    }
  }
}

@Composable
private fun TashkeelChoiceCard(
  vocalized: String,
  harakatLabel: String,
  harakaType: HarakaType?,
  isCorrect: Boolean,
  isWrong: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier
) {
  val palette = LocalDiwanPalette.current
  val isRevealed = isCorrect || isWrong
  val baseColor = if (isRevealed) Color.White else palette.textPrimary
  val containerColor = when {
    isCorrect -> palette.success
    isWrong -> palette.crimson
    else -> palette.cardSurface
  }
  val borderColor = when {
    isCorrect -> palette.brassGold
    isWrong -> Color(0xFFFFD1C9)
    else -> palette.cardBorder
  }
  val annotated = remember(vocalized, baseColor, isRevealed) {
    buildStyledHarakatWord(
      text = vocalized,
      baseColor = baseColor,
      isRevealed = isRevealed,
      revealedMarkColor = palette.brassGold
    )
  }
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = containerColor,
    border = BorderStroke(2.dp, borderColor),
    shadowElevation = 4.dp,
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
        textColor = baseColor,
        isRevealed = isRevealed
      )
    }
  }
}

private fun highlightWordInSentence(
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
      withStyle(
        SpanStyle(
          color = highlightColor,
          fontWeight = FontWeight.ExtraBold
        )
      ) {
        append(token)
      }
    } else {
      withStyle(SpanStyle(color = baseColor)) {
        append(token)
      }
    }
  }
}

private fun highlightHarakat(
  text: String,
  baseColor: Color,
  markColor: Color
): AnnotatedString = buildAnnotatedString {
  text.forEach { ch ->
    val isMark = (ch in '\u064B'..'\u065F') || ch == '\u0670'
    if (isMark) {
      withStyle(
        SpanStyle(
          color = markColor,
          fontWeight = FontWeight.ExtraBold,
          fontSize = 34.sp
        )
      ) {
        append(ch)
      }
    } else {
      withStyle(
        SpanStyle(
          color = baseColor,
          fontWeight = FontWeight.Bold,
          fontSize = 30.sp
        )
      ) {
        append(ch)
      }
    }
  }
}

/**
 * Legacy helper retained so existing navigation/DB rows stay backwards-compatible,
 * hidden from the 4-mode Arcade Hub UI.
 */
@Composable
fun BlendedTrainScreen(
  carsInput: List<TrainCarPrompt>,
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

  var roundKey by remember { mutableIntStateOf(0) }
  val cars = remember(roundKey, carsInput) {
    val src = carsInput.ifEmpty { ArabicArcadeBanks.TRAIN_CARS }
    src.shuffled(Random(roundKey * 71 + 9))
  }
  var idx by remember(roundKey) { mutableIntStateOf(0) }
  var score by remember(roundKey) { mutableIntStateOf(0) }
  var streak by remember(roundKey) { mutableIntStateOf(0) }
  var bestStreak by remember(roundKey) { mutableIntStateOf(0) }
  var lives by remember(roundKey) { mutableIntStateOf(3) }
  var gameOver by remember(roundKey) { mutableStateOf(false) }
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

  val car = cars[idx % cars.size]
  fun sortTo(laneRegister: String) {
    if (gameOver) return
    if (car.register == laneRegister) {
      score += 20
      streak++
      bestStreak = maxOf(bestStreak, streak)
    } else {
      wrongShakeTick++
      lives--
      streak = 0
      if (lives <= 0) {
        gameOver = true
        onFinish(score, bestStreak, (score / 25).coerceAtMost(35))
        return
      }
    }
    idx++
  }

  DiwanBackground {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .graphicsLayer { translationX = wrongShake.value }
    ) {
      DiwanTopBar(ArcadeModeId.BLENDED_TRAIN.titleAr, coins, onBack, sfxEnabled = sfxEnabled, onToggleSfx = onToggleSfx)
      if (gameOver) {
        ArcadeResultOverlay(
          ArcadeModeId.BLENDED_TRAIN, score, bestStreak, (score / 25).coerceAtMost(35),
          onReplay = { roundKey++ }, onExit = onBack
        )
        return@Column
      }

      Column(
        modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        ArcadeHudStrip(score, streak, lives)
        BevelCard(containerColor = palette.board, borderColor = palette.boardBorder) {
          Text(
            text = car.phrase,
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = NotoKufiFontFamily),
            color = palette.onBoard,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
          )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          BevelButton(
            text = "العامية",
            onClick = { sortTo("عامية") },
            containerColor = palette.brassGold,
            bevelColor = palette.brassGoldBevel,
            contentColor = palette.onGold,
            modifier = Modifier.weight(1f)
          )
          BevelButton(
            text = "الفصحى",
            onClick = { sortTo("فصحى") },
            containerColor = palette.primaryTeal,
            bevelColor = palette.primaryTealBevel,
            modifier = Modifier.weight(1f)
          )
        }
      }
    }
  }
}

/**
 * A6: صائد الجذور (Root Hunter) — Overhauled!
 * - 4x4 Arabic letter grid
 * - Link 3 adjacent letters (8-connected) with a gold #F2C56B line drawn on a single Canvas
 * - Found roots chip strip showing discovered roots + example word
 * - Clear Arabic instructions right on screen
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RootHunterScreen(
  puzzlesInput: List<RootGridPuzzle>,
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

  val boards = remember(puzzlesInput) { puzzlesInput.ifEmpty { ArabicArcadeBanks.ROOT_GRID_PUZZLES } }
  var roundKey by remember { mutableIntStateOf(0) }
  var boardIdx by remember(roundKey) { mutableIntStateOf(0) }
  var score by remember(roundKey) { mutableIntStateOf(0) }
  var streak by remember(roundKey) { mutableIntStateOf(0) }
  var bestStreak by remember(roundKey) { mutableIntStateOf(0) }
  var lives by remember(roundKey) { mutableIntStateOf(5) }
  var multiplier by remember(roundKey) { mutableIntStateOf(1) }
  var gameOver by remember(roundKey) { mutableStateOf(false) }

  val puzzle = boards[boardIdx % boards.size]
  val selectedIndices = remember(roundKey, boardIdx) { mutableStateListOf<Int>() }
  val foundRoots = remember(roundKey, boardIdx) { mutableStateListOf<String>() }
  var wrongCells by remember(roundKey) { mutableStateOf<Set<Int>>(emptySet()) }
  var wrongShakeTick by remember(roundKey) { mutableIntStateOf(0) }
  var msg by remember(roundKey) { mutableStateOf("اربط 3 حروف متجاورة بالضغط عليها لتكوين جذر عربي صحيح") }

  val shakeAnim = remember { Animatable(0f) }
  val screenShake = remember { Animatable(0f) }
  LaunchedEffect(wrongShakeTick) {
    if (wrongShakeTick > 0 && !reducedMotion) {
      shakeAnim.snapTo(0f)
      launch {
        screenShake.snapTo(0f)
        listOf(-10f, 10f, -8f, 8f, -5f, 5f, 0f).forEach { target ->
          screenShake.animateTo(target, tween(38))
        }
      }
      shakeAnim.animateTo(1f, tween(300))
    } else {
      screenShake.snapTo(0f)
    }
    if (wrongShakeTick > 0) {
      delay(360L)
      wrongCells = emptySet()
    }
  }

  LaunchedEffect(multiplier) {
    if (multiplier > 1) {
      delay(10_000L)
      multiplier = 1
    }
  }

  fun isAdjacent(a: Int, b: Int): Boolean {
    val ar = a / 4
    val ac = a % 4
    val br = b / 4
    val bc = b % 4
    return a != b && abs(ar - br) <= 1 && abs(ac - bc) <= 1
  }

  fun onCellTap(cellIdx: Int) {
    if (gameOver || wrongCells.isNotEmpty()) return
    // Tapping last chosen cell deselects it
    if (selectedIndices.lastOrNull() == cellIdx) {
      selectedIndices.removeAt(selectedIndices.lastIndex)
      return
    }
    // Tapping already-in-chain cell clears back to it
    val existingPos = selectedIndices.indexOf(cellIdx)
    if (existingPos >= 0) {
      while (selectedIndices.size > existingPos + 1) selectedIndices.removeAt(selectedIndices.lastIndex)
      return
    }
    // Non-adjacent tap starts a fresh chain from this tile
    if (selectedIndices.isNotEmpty() && !isAdjacent(selectedIndices.last(), cellIdx)) {
      selectedIndices.clear()
      selectedIndices.add(cellIdx)
      msg = "حرف غير مجاور — بدأت سلسلة جديدة من «${puzzle.gridLetters[cellIdx]}»"
      return
    }

    selectedIndices.add(cellIdx)
    if (selectedIndices.size == 3) {
      val formedRaw = selectedIndices.joinToString("") { puzzle.gridLetters[it] }
      val formedNorm = ArabicNormalizer.normalize(formedRaw)
      val matchedLabel = puzzle.targetRoots[formedNorm]
      if (matchedLabel != null && formedNorm !in foundRoots) {
        foundRoots.add(formedNorm)
        val gain = 30 * multiplier
        score += gain
        streak++
        bestStreak = maxOf(bestStreak, streak)
        msg = "أحسنت! جذر صحيح: $matchedLabel (+$gain)"
        selectedIndices.clear()

        if (foundRoots.size >= puzzle.targetRoots.size) {
          score += 50
          boardIdx++
          msg = "أنهيت جميع جذور اللوحة! +50 مكافأة — لوحة جديدة!"
        }
      } else if (formedNorm in foundRoots) {
        wrongCells = selectedIndices.toSet()
        wrongShakeTick++
        selectedIndices.clear()
        msg = "تم صيد هذا الجذر من قبل! ابحث عن جذر آخر."
      } else {
        wrongCells = selectedIndices.toSet()
        wrongShakeTick++
        selectedIndices.clear()
        lives = (lives - 1).coerceAtLeast(0)
        streak = 0
        msg = "«$formedRaw» ليس من الجذور المطلوبة في هذه اللوحة"
        if (lives <= 0) {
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
        .graphicsLayer { translationX = screenShake.value }
    ) {
      DiwanTopBar(ArcadeModeId.ROOT_HUNTER.titleAr, coins, onBack, sfxEnabled = sfxEnabled, onToggleSfx = onToggleSfx)
      if (gameOver) {
        ArcadeResultOverlay(
          ArcadeModeId.ROOT_HUNTER, score, bestStreak, (score / 25).coerceAtMost(35),
          onReplay = { roundKey++ }, onExit = onBack
        )
        return@Column
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          ModePill("النقاط: $score", palette.primaryTeal)
          ModePill("سلسلة ×$streak", palette.brassGold, palette.onGold)
          Spacer(Modifier.weight(1f))
          AnchoredHeartsRow(lives = lives, maxLives = 5)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          ModePill(puzzle.titleAr, palette.crimson)
          ModePill("الجذور: ${foundRoots.size} / ${puzzle.targetRoots.size}", palette.success)
          if (multiplier > 1) ModePill("مضاعف ×$multiplier", palette.brassGold, palette.onGold)
        }

        // Crystal-clear instruction + live selection feedback
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = palette.cardSurface,
          border = BorderStroke(1.dp, if (wrongCells.isNotEmpty()) palette.crimson else palette.cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
              text = "اربط 3 حروف متجاورة (أفقياً أو عمودياً أو قطرياً) لتكوين جذر ثلاثي:",
              style = MaterialTheme.typography.labelLarge,
              color = palette.accentGoldText
            )
            Spacer(Modifier.height(2.dp))
            Text(
              text = if (selectedIndices.isEmpty()) msg else "المسار الحالي: ${selectedIndices.joinToString(" - ") { puzzle.gridLetters[it] }}",
              style = MaterialTheme.typography.bodyMedium,
              color = if (wrongCells.isNotEmpty()) palette.crimson else palette.textPrimary
            )
          }
        }

        // 4x4 Arabic letter grid with single-Canvas gold line overlay
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
          BoxWithConstraints(
            modifier = Modifier
              .fillMaxWidth()
              .aspectRatio(1.06f)
              .clip(RoundedCornerShape(20.dp))
              .background(if (palette.isDark) Color(0xFF0A1D17) else Color(0xFFEADBC0))
              .border(2.dp, palette.crimson.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
              .padding(10.dp)
          ) {
            val activeCells = selectedIndices.toList()
            val lineColor = if (wrongCells.isNotEmpty()) palette.crimson else palette.brassGold
            val shakePx = if (wrongCells.isNotEmpty() && !reducedMotion) sin(shakeAnim.value * Math.PI * 6).toFloat() * 8f else 0f

            // 4x4 tile rows
            Column(
              modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = shakePx },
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
                    val isSelected = idx in activeCells
                    val isWrong = idx in wrongCells
                    Surface(
                      shape = RoundedCornerShape(14.dp),
                      color = when {
                        isWrong -> palette.crimson
                        isSelected -> palette.brassGold
                        else -> palette.board
                      },
                      border = BorderStroke(
                        width = if (isSelected || isWrong) 2.5.dp else 1.5.dp,
                        color = when {
                          isWrong -> Color.White
                          isSelected -> palette.brassGoldBevel
                          else -> palette.boardBorder
                        }
                      ),
                      shadowElevation = if (isSelected) 4.dp else 2.dp,
                      modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable { onCellTap(idx) }
                        .testTag("root_grid_cell_$idx")
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Text(
                          text = puzzle.gridLetters[idx],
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
                            else -> palette.onBoard
                          }
                        )
                      }
                    }
                  }
                }
              }
            }

            // Single Canvas connecting the selected 1..3 cells with a crisp gold line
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
                    color = lineColor.copy(alpha = 0.9f),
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

        // Found roots strip
        BevelCard(
          containerColor = palette.cardSurface,
          borderColor = palette.success.copy(alpha = 0.65f)
        ) {
          Text(
            text = "الجذور المكتشفة (${foundRoots.size}/${puzzle.targetRoots.size})",
            style = MaterialTheme.typography.labelLarge,
            color = palette.success
          )
          Spacer(Modifier.height(6.dp))
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            if (foundRoots.isEmpty()) {
              Text(
                text = "ستظهر الجذور التي تصطادها هنا (مثل: ك-ت-ب، ع-ل-م)...",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
              )
            } else {
              foundRoots.forEach { key ->
                val label = puzzle.targetRoots[key] ?: key
                ModePill(label, palette.success)
              }
            }
          }
        }
      }

      ArcadePowerUpDock(
        mode = ArcadeModeId.ROOT_HUNTER,
        coins = coins,
        primaryActive = multiplier > 1,
        secondaryActive = foundRoots.size >= puzzle.targetRoots.size,
        onPrimary = { onSpendCoins(20) { multiplier = 2; msg = "مضاعف النقاط ×2 لمدة 10 ثوانٍ!" } },
        onSecondary = {
          val nextRoot = puzzle.targetRoots.entries.firstOrNull { it.key !in foundRoots }
          if (nextRoot != null && !gameOver) {
            onSpendCoins(20) {
              foundRoots.add(nextRoot.key)
              score += 20
              msg = "تم كشف الجذر: ${nextRoot.value}"
              if (foundRoots.size >= puzzle.targetRoots.size) {
                score += 50
                boardIdx++
                msg = "أنهيت اللوحة بالكامل! لوحة جديدة!"
              }
            }
          }
        }
      )
    }
  }
}
