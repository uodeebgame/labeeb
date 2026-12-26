package com.egyphs.labeeb.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egyphs.labeeb.R
import com.egyphs.labeeb.data.model.CampaignMechanic
import com.egyphs.labeeb.data.model.HintTier
import com.egyphs.labeeb.data.model.LevelType
import com.egyphs.labeeb.data.model.PuzzleRecord
import com.egyphs.labeeb.data.model.RewardCurve
import com.egyphs.labeeb.data.repository.DailyPuzzlePicker
import com.egyphs.labeeb.ui.components.BevelButton
import com.egyphs.labeeb.ui.components.BevelCard
import com.egyphs.labeeb.ui.components.CarvedAnswerSlot
import com.egyphs.labeeb.ui.components.DiwanBackground
import com.egyphs.labeeb.ui.components.DiwanLetterTile
import com.egyphs.labeeb.ui.components.DiwanTopBar
import com.egyphs.labeeb.ui.components.LabeebMascotBubble
import com.egyphs.labeeb.ui.components.ModePill
import com.egyphs.labeeb.ui.theme.ArabicLineHeightStyle
import com.egyphs.labeeb.ui.theme.ArabicPlatformTextStyle
import com.egyphs.labeeb.ui.theme.LocalDiwanPalette
import com.egyphs.labeeb.ui.theme.LocalReducedMotion
import com.egyphs.labeeb.ui.theme.NotoKufiFontFamily
import com.egyphs.labeeb.ui.theme.RobotoNumericFontFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GameplayScreen(
  state: GameplayUiState,
  onTrayClick: (Int) -> Unit,
  onSlotClick: (Int) -> Unit,
  onBackspace: () -> Unit,
  onConfirm: () -> Unit,
  onChoiceClick: (String) -> Unit,
  onOpenHints: () -> Unit,
  onCloseHints: () -> Unit,
  onApplyHint: (HintTier) -> Unit,
  onToggleSfx: () -> Unit,
  onToggleProvenance: () -> Unit,
  onRequestExit: (Boolean) -> Unit,
  onConfirmExit: () -> Unit,
  onNextLevel: (Int) -> Unit,
  onGoHome: () -> Unit,
  onClearSnackbar: () -> Unit,
  onDismissTeachingBanner: () -> Unit = {},
  onRainWordTapped: (String) -> Unit = {},
  onRainWaveMissed: () -> Unit = {},
  onHunterCellTap: (Int) -> Unit = {},
  onHunterClear: () -> Unit = {},
  onCaravanPick: (String) -> Unit = {},
  onCaravanTimeout: () -> Unit = {},
  onSnakeWordTap: (String) -> Unit = {}
) {
  val palette = LocalDiwanPalette.current
  val effectiveReducedMotion = LocalReducedMotion.current || state.prefs.isReducedMotion
  val puzzle = state.puzzle ?: return
  val context = LocalContext.current

  BackHandler {
    when {
      state.isHintsSheetOpen -> onCloseHints()
      state.winOutcome != null || state.dailyRewardEarned != null -> onGoHome()
      else -> onRequestExit(true)
    }
  }

  val modeColor = when (puzzle.type) {
    LevelType.SYNONYM -> palette.brassGold
    LevelType.OPPOSITE -> palette.crimson
    LevelType.LOGIC -> palette.primaryTeal
    else -> palette.primaryTeal
  }
  val modeContentColor = if (puzzle.type == LevelType.SYNONYM) palette.onGold else Color.White

  val confirmShake = remember { Animatable(0f) }
  LaunchedEffect(state.incompleteShakeTick) {
    if (state.incompleteShakeTick > 0 && !effectiveReducedMotion) {
      confirmShake.snapTo(0f)
      listOf(-10f, 10f, -6f, 6f, 0f).forEach { target ->
        confirmShake.animateTo(target, tween(35))
      }
    }
  }

  // P1: Wrong answer 3-cycle horizontal shake + #C4553F tint
  val wrongShake = remember { Animatable(0f) }
  var wrongTintActive by remember { mutableStateOf(false) }
  LaunchedEffect(state.wrongShakeTick) {
    if (state.wrongShakeTick > 0) {
      wrongTintActive = true
      if (!effectiveReducedMotion) {
        wrongShake.snapTo(0f)
        listOf(-16f, 16f, -13f, 13f, -8f, 8f, 0f).forEach { target ->
          wrongShake.animateTo(target, tween(38))
        }
      } else {
        delay(260L)
      }
      wrongTintActive = false
    }
  }

  // P1: Correct (320ms slot green fill + gold sparks) + Word complete (500ms stars fly to coin counter)
  val hasOutcome = state.winOutcome != null || state.dailyRewardEarned != null
  val solvedByLabeeb = state.winOutcome?.solvedByLabeeb == true
  var showWellDone by remember(puzzle.id, state.isDailyMode, state.isEndlessMode) { mutableStateOf(false) }
  val celebrationProgress = remember(puzzle.id, state.isDailyMode, state.isEndlessMode) { Animatable(0f) }

  LaunchedEffect(hasOutcome, solvedByLabeeb, effectiveReducedMotion) {
    if (!hasOutcome) {
      showWellDone = false
      celebrationProgress.snapTo(0f)
    } else if (solvedByLabeeb || effectiveReducedMotion) {
      showWellDone = true
    } else {
      celebrationProgress.snapTo(0f)
      celebrationProgress.animateTo(1f, animationSpec = tween(500, easing = FastOutSlowInEasing))
      showWellDone = true
    }
  }

  // P1-7: Auto-dismiss toast banner after 2.8 seconds (and clear immediately when modals open)
  LaunchedEffect(state.toastId, state.snackbarMessage) {
    if (state.snackbarMessage != null) {
      delay(2800L)
      onClearSnackbar()
    }
  }

  DiwanBackground {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        DiwanTopBar(
          title = when {
            state.isDailyMode -> "مثل لبيب اليومي"
            state.isEndlessMode -> state.endlessPackTitle ?: "حزمة إتقان"
            else -> "مستوى ${puzzle.displayNumber}"
          },
          coins = state.prefs.coins,
          onBack = { onRequestExit(true) },
          sfxEnabled = state.prefs.isSfxEnabled,
          onToggleSfx = onToggleSfx,
          streak = state.prefs.winStreak
        )

        if (showWellDone && hasOutcome) {
          WellDoneContent(
            puzzle = puzzle,
            isDaily = state.isDailyMode,
            isEndless = state.isEndlessMode,
            solvedByLabeeb = solvedByLabeeb,
            stars = if (solvedByLabeeb) 0 else (state.winOutcome?.stars ?: 3),
            baseCoins = if (state.isDailyMode) (state.dailyRewardEarned ?: 0) else (state.winOutcome?.baseCoins ?: 0),
            streakBonus = state.winOutcome?.streakBonus ?: 0,
            milestoneBonus = state.winOutcome?.milestoneBonus ?: 0,
            xpEarned = if (state.isDailyMode) (if ((state.dailyRewardEarned ?: 0) > 0) 45 else 0) else (state.winOutcome?.xpEarned ?: 0),
            dailyStreak = state.prefs.dailyStreak,
            totalCampaignLevels = state.totalCampaignLevels,
            reducedMotion = effectiveReducedMotion,
            onShare = { shareAchievement(context, puzzle, state.isDailyMode, state.prefs.winStreak) },
            onNext = {
              if (state.isEndlessMode) onNextLevel(state.endlessIndex + 1)
              else onNextLevel(puzzle.displayNumber + 1)
            },
            onHome = onGoHome
          )
          return@Column
        }

        Column(
          modifier = Modifier
            .weight(1f)
            .clipToBounds()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          if (state.isDailyMode) {
            DailyStreakStrip(currentStreak = state.prefs.dailyStreak)
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            ModePill(text = puzzle.type.badgeAr, backgroundColor = modeColor, contentColor = modeContentColor)
            if (puzzle.mechanic != CampaignMechanic.LETTERS) {
              ModePill(
                text = puzzle.mechanic.badgeAr,
                backgroundColor = palette.brassGold,
                contentColor = palette.onGold
              )
            }
            if (puzzle.register.isNotBlank() && puzzle.register != puzzle.type.badgeAr) {
              ModePill(
                text = puzzle.register,
                backgroundColor = palette.cardSurface,
                contentColor = palette.textSecondary
              )
            }
            ModePill(
              text = puzzle.tierInfo.titleAr,
              backgroundColor = palette.slotInset,
              contentColor = palette.accentGoldText
            )
            if (puzzle.isEchoPair) {
              Surface(
                shape = RoundedCornerShape(50),
                color = palette.brassGold.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, palette.brassGold)
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(Icons.Rounded.Link, null, tint = palette.accentGoldText, modifier = Modifier.size(14.dp))
                  Text("صدى مزدوج", style = MaterialTheme.typography.labelMedium, color = palette.accentGoldText)
                }
              }
            }
            Spacer(Modifier.weight(1f))
            if (puzzle.expectedDriveFile.isNotBlank() || puzzle.root.isNotBlank()) {
              IconButton(
                onClick = onToggleProvenance,
                modifier = Modifier.testTag("toggle_provenance_button")
              ) {
                Icon(
                  imageVector = Icons.Rounded.Info,
                  contentDescription = "بيانات اللغز",
                  tint = if (state.showProvenancePreview) palette.brassGold else palette.textSecondary,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
          }

          if (puzzle.isRelaxedLevel && !puzzle.isTeachingLevel) {
            Surface(
              shape = RoundedCornerShape(50),
              color = palette.primaryTeal.copy(alpha = 0.16f),
              border = BorderStroke(1.dp, palette.primaryTeal.copy(alpha = 0.55f)),
              modifier = Modifier.testTag("relaxed_level_badge")
            ) {
              Text(
                text = "بداية هادئة · بدون مؤقت",
                style = MaterialTheme.typography.labelMedium,
                color = palette.primaryTeal,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
              )
            }
          }

          if (puzzle.isTeachingLevel &&
            !state.teachingBannerDismissed &&
            puzzle.mechanic.wireKey !in state.prefs.seenTeachingMechanics
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = palette.brassGold.copy(alpha = 0.18f),
              border = BorderStroke(1.5.dp, palette.brassGold),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("teaching_mechanic_banner")
            ) {
              Row(
                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "طريقة جديدة: ${puzzle.mechanic.badgeAr}",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accentGoldText
                  )
                  Text(
                    text = puzzle.mechanic.teachingAr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                  )
                }
                IconButton(
                  onClick = onDismissTeachingBanner,
                  modifier = Modifier.testTag("dismiss_teaching_banner_button")
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "إغلاق شرح الطريقة",
                    tint = palette.accentGoldText,
                    modifier = Modifier.size(20.dp)
                  )
                }
              }
            }
          }

          LabeebMascotBubble(
            mood = state.mood,
            customMessage = state.bubbleMessage,
            reducedMotion = effectiveReducedMotion,
            shakeTrigger = state.wrongShakeTick
          )

          if (puzzle.mechanic != CampaignMechanic.CARAVAN && puzzle.mechanic != CampaignMechanic.SNAKE) {
            // Primary #F7EEDC Parchment clue card
            BevelCard(
              containerColor = palette.board,
              bevelColor = palette.boardBorder,
              borderColor = palette.boardBorder,
              cornerRadius = 20.dp
            ) {
              Text(
                text = puzzle.question,
                style = MaterialTheme.typography.labelLarge,
                color = palette.boardBorder
              )
              Spacer(Modifier.height(6.dp))
              Text(
                text = if (puzzle.isChoiceMode) puzzle.promptText else puzzle.blankTemplate.ifBlank { puzzle.promptText },
                style = MaterialTheme.typography.headlineMedium.copy(
                  fontFamily = NotoKufiFontFamily,
                  fontSize = 22.sp,
                  fontWeight = FontWeight.Bold,
                  lineHeight = 36.sp,
                  lineHeightStyle = ArabicLineHeightStyle,
                  platformStyle = ArabicPlatformTextStyle
                ),
                color = palette.onBoard,
                textAlign = TextAlign.Center,
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 8.dp)
              )
              if (state.showProvenancePreview && (puzzle.expectedDriveFile.isNotBlank() || puzzle.root.isNotBlank())) {
                Spacer(Modifier.height(6.dp))
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = palette.boardDim,
                  border = BorderStroke(1.dp, palette.boardBorder.copy(alpha = 0.5f))
                ) {
                  Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                    Text(
                      text = "معرّف الديوان: ${puzzle.itemId.ifBlank { puzzle.imageKey }}",
                      style = MaterialTheme.typography.labelSmall,
                      color = palette.onBoard
                    )
                  }
                }
              }
            }
          }

          when {
            puzzle.mechanic == CampaignMechanic.RAIN -> {
              CampaignRainBoard(
                puzzle = puzzle,
                state = state,
                reducedMotion = effectiveReducedMotion,
                paused = hasOutcome || state.isHintsSheetOpen || state.showExitDialog,
                onWordTap = onRainWordTapped,
                onWaveMissed = onRainWaveMissed
              )
            }

            puzzle.mechanic == CampaignMechanic.HUNTER -> {
              CampaignHunterBoard(
                puzzle = puzzle,
                state = state,
                reducedMotion = effectiveReducedMotion,
                wrongShakePx = wrongShake.value,
                onCellTap = onHunterCellTap
              )
            }

            puzzle.mechanic == CampaignMechanic.CARAVAN -> {
              CampaignCaravanBoard(
                puzzle = puzzle,
                state = state,
                reducedMotion = effectiveReducedMotion,
                paused = hasOutcome || state.isHintsSheetOpen || state.showExitDialog,
                onPick = onCaravanPick,
                onTimeout = onCaravanTimeout
              )
            }

            puzzle.mechanic == CampaignMechanic.SNAKE -> {
              CampaignSnakeBoard(
                puzzle = puzzle,
                state = state,
                reducedMotion = effectiveReducedMotion,
                onWordTap = onSnakeWordTap
              )
            }

            puzzle.isChoiceMode -> {
              Text(
                text = "اختار الإجابة الصحيحة من الأربعة",
                style = MaterialTheme.typography.labelLarge,
                color = palette.accentGoldText,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("choice_instruction_label")
              )
              Column(
                modifier = Modifier.graphicsLayer { translationX = wrongShake.value },
                verticalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                state.choiceOptions.forEach { option ->
                  val isSelected = state.selectedChoice == option
                  val isWrong = state.selectedWrongChoice == option
                  val isCelebratingRight = hasOutcome && !solvedByLabeeb && option == puzzle.answer
                  BevelButton(
                    text = option,
                    onClick = { onChoiceClick(option) },
                    containerColor = when {
                      isCelebratingRight -> palette.success
                      isWrong -> palette.crimson
                      isSelected -> palette.brassGold
                      else -> palette.cardSurface
                    },
                    bevelColor = when {
                      isCelebratingRight -> palette.successBevel
                      isWrong -> palette.crimsonBevel
                      isSelected -> palette.brassGoldBevel
                      else -> palette.cardBevel
                    },
                    contentColor = when {
                      isWrong || isCelebratingRight -> Color.White
                      isSelected -> palette.onGold
                      else -> palette.textPrimary
                    },
                    minHeight = 60.dp,
                    fontSize = 24.sp,
                    testTag = "choice_option_$option",
                    modifier = Modifier.fillMaxWidth()
                  )
                }
              }
            }

            else -> {
              // Carved slots with 160ms arc entry, 320ms #3FA57A correct fill+pulse, and 3-cycle #C4553F shake
              FlowRow(
                modifier = Modifier
                  .fillMaxWidth()
                  .graphicsLayer { translationX = wrongShake.value },
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                state.slots.forEachIndexed { idx, slot ->
                  CarvedAnswerSlot(
                    letter = slot.placedChar,
                    isLocked = slot.isLockedByHint,
                    isEchoLinked = puzzle.isEchoPair,
                    isCelebratingCorrect = hasOutcome && !solvedByLabeeb,
                    isWrongTint = wrongTintActive && !slot.isLockedByHint,
                    onClick = { onSlotClick(idx) }
                  )
                  if (puzzle.isEchoPair && idx == (state.slots.size / 2) - 1) {
                    Icon(
                      imageVector = Icons.Rounded.Link,
                      contentDescription = "تطابق مزدوج",
                      tint = palette.brassGold,
                      modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .size(20.dp)
                    )
                  }
                }
              }

              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("letter_tray_grid"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                val cols = state.trayCols.coerceAtLeast(1)
                state.trayCells.chunked(cols).forEachIndexed { rowIdx, rowCells ->
                  key("tray_row_${puzzle.id}_$rowIdx") {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      rowCells.forEachIndexed { colIdx, tile ->
                        if (tile != null) {
                          key("tray_tile_${puzzle.id}_${tile.index}") {
                            DiwanLetterTile(
                              letter = tile.char,
                              onClick = { onTrayClick(tile.index) },
                              enabled = !tile.isUsed,
                              isEliminated = tile.isEliminated,
                              modifier = Modifier
                                .weight(1f)
                                .testTag("tray_tile_${tile.index}")
                            )
                          }
                        } else {
                          key("tray_spacer_${puzzle.id}_${rowIdx}_$colIdx") {
                            Spacer(
                              modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                            )
                          }
                        }
                      }
                      repeat(cols - rowCells.size) { Spacer(Modifier.weight(1f)) }
                    }
                  }
                }
              }
            }
          }

          Spacer(Modifier.height(4.dp))
        }

        AnimatedVisibility(
          visible = state.snackbarMessage != null && !state.isHintsSheetOpen && !state.showExitDialog,
          enter = fadeIn() + slideInVertically { it / 2 },
          exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.cardSurface,
            border = BorderStroke(1.5.dp, palette.brassGold),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 4.dp)
              .clickable { onClearSnackbar() }
              .testTag("gameplay_toast_banner")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(Icons.Rounded.Info, null, tint = palette.brassGold, modifier = Modifier.size(18.dp))
              Text(
                text = state.snackbarMessage.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
              )
            }
          }
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          when {
            puzzle.isChoiceMode -> {
              val ready = state.selectedChoice != null
              BevelButton(
                text = "تأكيد",
                onClick = onConfirm,
                enabled = ready,
                icon = if (ready) Icons.Rounded.CheckCircle else null,
                containerColor = palette.primaryTeal,
                bevelColor = palette.primaryTealBevel,
                contentColor = Color.White,
                testTag = "confirm_answer_button",
                modifier = Modifier
                  .weight(0.55f)
                  .graphicsLayer { translationX = confirmShake.value }
              )
            }

            puzzle.mechanic == CampaignMechanic.LETTERS -> {
              val filled = state.filledSlotsCount
              val total = state.slots.size
              val ready = state.allSlotsFilled
              BevelButton(
                text = "مسح",
                onClick = onBackspace,
                icon = Icons.AutoMirrored.Rounded.Backspace,
                containerColor = palette.cardSurface,
                bevelColor = palette.cardBevel,
                contentColor = palette.textPrimary,
                testTag = "backspace_button",
                modifier = Modifier.weight(0.32f)
              )
              BevelButton(
                text = if (ready) "تأكيد" else "تأكيد ${RewardCurve.formatRatioLtr(filled, total)}",
                onClick = onConfirm,
                icon = if (ready) Icons.Rounded.CheckCircle else null,
                containerColor = if (ready) palette.primaryTeal else palette.lockedSurface,
                bevelColor = if (ready) palette.primaryTealBevel else palette.inkOutline,
                contentColor = if (ready) Color.White else palette.textSecondary,
                testTag = "confirm_answer_button",
                modifier = Modifier
                  .weight(0.42f)
                  .graphicsLayer { translationX = confirmShake.value }
              )
            }

            puzzle.mechanic == CampaignMechanic.HUNTER -> {
              BevelButton(
                text = "مسح المسار",
                onClick = onHunterClear,
                enabled = state.hunterSelectedCells.isNotEmpty(),
                icon = Icons.AutoMirrored.Rounded.Backspace,
                containerColor = palette.cardSurface,
                bevelColor = palette.cardBevel,
                contentColor = palette.textPrimary,
                testTag = "hunter_clear_button",
                modifier = Modifier.weight(0.46f)
              )
            }
          }

          BevelButton(
            text = if (state.ftueHighlightFreeHint) "تلميح (مجاني)" else "اسأل لبيب",
            onClick = onOpenHints,
            icon = Icons.Rounded.Lightbulb,
            containerColor = palette.brassGold,
            bevelColor = palette.brassGoldBevel,
            contentColor = palette.onGold,
            testTag = "ask_labeeb_button",
            modifier = Modifier.weight(
              when {
                puzzle.isChoiceMode -> 0.45f
                puzzle.mechanic == CampaignMechanic.LETTERS -> 0.44f
                puzzle.mechanic == CampaignMechanic.HUNTER -> 0.54f
                else -> 1f
              }
            )
          )
        }
      }

      // Single-Canvas 60fps celebration particles (<= 24 particles total: gold sparks + flying stars to coin pill)
      if (hasOutcome && !solvedByLabeeb && !showWellDone && !effectiveReducedMotion) {
        val p = celebrationProgress.value
        val goldColor = palette.brassGold
        val greenColor = palette.success
        Canvas(modifier = Modifier.fillMaxSize()) {
          val origin = Offset(size.width * 0.5f, size.height * 0.54f)
          val coinTarget = Offset(size.width * 0.14f, size.height * 0.05f)
          // 14 radiating gold & emerald sparks (first 320ms = p in 0..0.64)
          val sparkPhase = (p / 0.65f).coerceIn(0f, 1f)
          if (sparkPhase < 1f) {
            val sparkAlpha = (1f - sparkPhase).coerceIn(0f, 1f)
            for (i in 0 until 14) {
              val angle = (i * (2.0 * PI / 14.0)).toFloat()
              val dist = 36f + sparkPhase * 150f
              val sx = origin.x + cos(angle) * dist
              val sy = origin.y + sin(angle) * dist * 0.65f
              drawCircle(
                color = (if (i % 3 == 0) greenColor else goldColor).copy(alpha = sparkAlpha),
                radius = 5.5f * (1f - sparkPhase * 0.4f),
                center = Offset(sx, sy)
              )
            }
          }
          // 6 stars flying cleanly toward the top-bar coin counter (500ms)
          for (i in 0 until 6) {
            val stagger = (i * 0.06f)
            val t = ((p - stagger) / (1f - stagger)).coerceIn(0f, 1f)
            val startX = origin.x + (i - 2.5f) * 34f
            val startY = origin.y + 12f
            val arcLift = sin(t * PI.toFloat()) * 65f
            val cx = startX + (coinTarget.x - startX) * t
            val cy = startY + (coinTarget.y - startY) * t - arcLift
            drawCircle(
              color = goldColor.copy(alpha = (1f - t * 0.25f)),
              radius = 9f - 3f * t,
              center = Offset(cx, cy)
            )
          }
        }
      }
    }
  }

  // S7 Hints Modal Bottom Sheet
  if (state.isHintsSheetOpen) {
    val todayKey = DailyPuzzlePicker.todayKey()
    val dailyFreeRemaining = state.prefs.effectiveDailyFreeHints(todayKey)
    ModalBottomSheet(
      onDismissRequest = onCloseHints,
      containerColor = palette.backgroundTop,
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 18.dp)
          .padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column {
            Text("اسأل لبيب", style = MaterialTheme.typography.headlineMedium, color = palette.accentGoldText)
            Text("اختر تعويذة ذكية لتخطي اللغز", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
          }
          IconButton(onClick = onCloseHints) {
            Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = palette.textPrimary)
          }
        }

        HintTier.entries.forEach { tier ->
          val isFreeStarter = !state.isDailyMode &&
            puzzle.displayNumber == 1 &&
            tier == HintTier.EXPOSE_LETTER &&
            !state.prefs.freeStarterHintUsed
          val isDailyFree = !isFreeStarter &&
            tier == HintTier.EXPOSE_LETTER &&
            dailyFreeRemaining > 0
          val icon = when (tier) {
            HintTier.EXPOSE_LETTER -> Icons.Rounded.Lightbulb
            HintTier.REMOVE_WRONG -> Icons.Rounded.AutoFixHigh
            HintTier.SOLVE_QUESTION -> Icons.Rounded.Psychology
          }
          BevelCard(
            onClick = { onApplyHint(tier) },
            testTag = "hint_card_${tier.name.lowercase()}"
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
                  .background(palette.brassGold),
                contentAlignment = Alignment.Center
              ) {
                Icon(icon, null, tint = palette.onGold, modifier = Modifier.size(22.dp))
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(tier.titleAr, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(tier.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
              }
              Surface(
                shape = RoundedCornerShape(50),
                color = if (isFreeStarter || isDailyFree) palette.success else palette.primaryTeal
              ) {
                Text(
                  text = when {
                    isFreeStarter -> "مجاني"
                    isDailyFree -> "مجاني (${dailyFreeRemaining}/3)"
                    else -> "${tier.costCoins}"
                  },
                  style = MaterialTheme.typography.labelLarge.copy(fontFamily = RobotoNumericFontFamily),
                  color = Color.White,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
              }
            }
          }
        }

        if (state.prefs.coins < HintTier.EXPOSE_LETTER.costCoins && dailyFreeRemaining == 0) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.cardSurface,
            border = BorderStroke(1.dp, palette.brassGold.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(Icons.Rounded.CardGiftcard, null, tint = palette.brassGold, modifier = Modifier.size(20.dp))
              Text(
                text = "رصيدك لا يكفي — احصل على عملات مجانية من مكافأة اليوم (+25)، مثل لبيب اليومي (+20–50)، أو ألعاب لبيب!",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary
              )
            }
          }
        }
      }
    }
  }

  // S10 Exit confirmation dialog
  if (state.showExitDialog) {
    AlertDialog(
      onDismissRequest = { onRequestExit(false) },
      containerColor = palette.cardSurface,
      title = {
        Text("هل تريد مغادرة اللغز؟", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
      },
      text = {
        Text(
          "تم حفظ الحروف التي وضعتها وتلميحاتك في الديوان تلقائياً لتستكمل من نفس النقطة.",
          style = MaterialTheme.typography.bodyMedium,
          color = palette.textSecondary
        )
      },
      confirmButton = {
        BevelButton(
          text = "استمر في اللعب",
          onClick = { onRequestExit(false) },
          containerColor = palette.brassGold,
          bevelColor = palette.brassGoldBevel,
          contentColor = palette.onGold,
          minHeight = 46.dp,
          modifier = Modifier.fillMaxWidth()
        )
      },
      dismissButton = {
        TextButton(
          onClick = onConfirmExit,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text("خروج للقائمة", color = palette.crimson, fontFamily = NotoKufiFontFamily)
        }
      }
    )
  }
}

@Composable
private fun DailyStreakStrip(currentStreak: Int) {
  val palette = LocalDiwanPalette.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    listOf(1 to 20, 2 to 30, 3 to 50).forEach { (day, reward) ->
      val achieved = currentStreak >= day
      Surface(
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(12.dp),
        color = if (achieved) palette.brassGold else palette.cardSurface,
        border = BorderStroke(1.dp, if (achieved) palette.brassGoldBevel else palette.cardBorder)
      ) {
        Column(
          modifier = Modifier.padding(vertical = 8.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Text(
            text = "اليوم $day",
            style = MaterialTheme.typography.labelMedium,
            color = if (achieved) palette.onGold else palette.textSecondary
          )
          Text(
            text = "+$reward",
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = RobotoNumericFontFamily),
            color = if (achieved) palette.onGold else palette.accentGoldText
          )
        }
      }
    }
  }
}

/**
 * 900ms Level Won overlay:
 *  - Big stars animate in sequentially over 900ms
 *  - Owl emblem with subtle radial Canvas glow (zero animated blur!)
 *  - Wisdom line (`hikma`) & answer on #F7EEDC parchment card
 */
@Composable
private fun WellDoneContent(
  puzzle: PuzzleRecord,
  isDaily: Boolean,
  isEndless: Boolean,
  solvedByLabeeb: Boolean,
  stars: Int,
  baseCoins: Int,
  streakBonus: Int,
  milestoneBonus: Int,
  xpEarned: Int,
  dailyStreak: Int,
  totalCampaignLevels: Int,
  reducedMotion: Boolean,
  onShare: () -> Unit,
  onNext: () -> Unit,
  onHome: () -> Unit
) {
  val palette = LocalDiwanPalette.current
  val winProgress = remember(puzzle.id, solvedByLabeeb) { Animatable(if (reducedMotion || solvedByLabeeb) 1f else 0f) }

  LaunchedEffect(puzzle.id, solvedByLabeeb, reducedMotion) {
    if (!reducedMotion && !solvedByLabeeb) {
      winProgress.snapTo(0f)
      winProgress.animateTo(1f, animationSpec = tween(900, easing = FastOutSlowInEasing))
    } else {
      winProgress.snapTo(1f)
    }
  }

  val p = winProgress.value

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 18.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Owl with subtle radial gold glow drawn in Canvas (zero Modifier.blur)
    Box(
      modifier = Modifier.size(148.dp),
      contentAlignment = Alignment.Center
    ) {
      if (!solvedByLabeeb) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val glowAlpha = 0.25f + 0.25f * p
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(palette.brassGold.copy(alpha = glowAlpha), Color.Transparent),
              center = Offset(size.width / 2f, size.height / 2f),
              radius = size.minDimension * 0.52f
            ),
            center = Offset(size.width / 2f, size.height / 2f),
            radius = size.minDimension * 0.52f
          )
        }
      }
      Image(
        painter = painterResource(id = R.drawable.labeeb_puzzle_gold),
        contentDescription = if (solvedByLabeeb) "لبيب يعرض الحل" else "لبيب يحتفل",
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .size(120.dp)
          .graphicsLayer {
            val owlScale = if (reducedMotion || solvedByLabeeb) 1f else (0.86f + 0.14f * p)
            scaleX = owlScale
            scaleY = owlScale
          }
          .clip(RoundedCornerShape(28.dp))
          .border(3.dp, if (solvedByLabeeb) palette.cardBorder else palette.brassGold, RoundedCornerShape(28.dp))
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      repeat(3) { idx ->
        val starStart = idx * 0.22f
        val starT = ((p - starStart) / 0.38f).coerceIn(0f, 1f)
        val starScale = if (reducedMotion) 1f else if (idx < stars) (0.4f + 0.6f * starT) else 0.9f
        Icon(
          imageVector = Icons.Rounded.Star,
          contentDescription = null,
          tint = if (idx < stars) palette.brassGold else palette.lockedSurface,
          modifier = Modifier
            .size(38.dp)
            .graphicsLayer {
              scaleX = starScale
              scaleY = starScale
              alpha = if (idx < stars) starT.coerceAtLeast(0.25f) else 0.65f
            }
        )
      }
    }

    Text(
      text = when {
        solvedByLabeeb -> "لبيب حلّها لك"
        isDaily -> "أتممت مثل لبيب اليومي!"
        else -> "عاش! إجابة صح"
      },
      style = MaterialTheme.typography.headlineLarge,
      color = if (solvedByLabeeb) palette.textPrimary else palette.accentGoldText,
      textAlign = TextAlign.Center
    )
    if (solvedByLabeeb) {
      Text(
        text = "لا يُحتسب هذا المستوى ضمن الألغاز المحلولة يدوياً أو السلسلة. يمكنك إعادته لاحقاً لكسب النجوم!",
        style = MaterialTheme.typography.bodyMedium,
        color = palette.textSecondary,
        textAlign = TextAlign.Center
      )
    }

    // #F7EEDC Parchment card for answer + wisdom line
    BevelCard(
      containerColor = palette.board,
      borderColor = palette.boardBorder,
      bevelColor = palette.boardBorder
    ) {
      Text(
        text = puzzle.tashkeel.ifBlank { puzzle.answer },
        style = MaterialTheme.typography.headlineMedium,
        color = palette.onBoard,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
      )
      if (puzzle.root.isNotBlank()) {
        Text(
          text = "الجذر: ${puzzle.root} · ${puzzle.register}",
          style = MaterialTheme.typography.labelMedium,
          color = palette.boardBorder,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth()
        )
      }
      Spacer(Modifier.height(8.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Icon(Icons.Rounded.AutoStories, null, tint = palette.boardBorder, modifier = Modifier.size(18.dp))
        Text("حكمة لبيب", style = MaterialTheme.typography.labelLarge, color = palette.boardBorder)
      }
      Spacer(Modifier.height(4.dp))
      Text(
        text = puzzle.hikma,
        style = MaterialTheme.typography.bodyMedium,
        color = palette.onBoard
      )
    }

    val rewardPulse = if (reducedMotion || solvedByLabeeb) 1f else (0.85f + 0.15f * ((p - 0.35f) / 0.45f).coerceIn(0f, 1f))
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.graphicsLayer {
        scaleX = rewardPulse
        scaleY = rewardPulse
      }
    ) {
      if (baseCoins > 0) {
        ModePill("+$baseCoins عملة", palette.primaryTeal)
      }
      if (xpEarned > 0) {
        ModePill("+$xpEarned XP", palette.cardSurface, palette.accentGoldText)
      }
      if (streakBonus > 0) {
        ModePill("+$streakBonus سلسلة", palette.brassGold, palette.onGold)
      }
      if (milestoneBonus > 0) {
        Surface(shape = RoundedCornerShape(50), color = palette.success) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Icon(Icons.Rounded.CardGiftcard, null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text("صندوق +$milestoneBonus", style = MaterialTheme.typography.labelMedium, color = Color.White)
          }
        }
      }
      if (isDaily && dailyStreak > 0) {
        ModePill("سلسلة يوم $dailyStreak", palette.brassGold, palette.onGold)
      }
    }

    if (!isDaily && (isEndless || puzzle.displayNumber < totalCampaignLevels)) {
      BevelButton(
        text = if (isEndless) "التحدي التالي في الحزمة" else "المستوى التالي",
        onClick = onNext,
        containerColor = palette.brassGold,
        bevelColor = palette.brassGoldBevel,
        contentColor = palette.onGold,
        testTag = "well_done_next_button",
        modifier = Modifier.fillMaxWidth()
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      BevelButton(
        text = "شارك إنجازك",
        onClick = onShare,
        icon = Icons.Rounded.Share,
        containerColor = palette.cardSurface,
        bevelColor = palette.cardBevel,
        contentColor = palette.textPrimary,
        testTag = "well_done_share_button",
        modifier = Modifier.weight(1f)
      )
      BevelButton(
        text = "الرئيسية",
        onClick = onHome,
        containerColor = palette.cardSurface,
        bevelColor = palette.cardBevel,
        contentColor = palette.textPrimary,
        testTag = "well_done_home_button",
        modifier = Modifier.weight(1f)
      )
    }
  }
}

private fun shareAchievement(context: Context, puzzle: PuzzleRecord, isDaily: Boolean, streak: Int) {
  val text = if (isDaily) {
    "حللت مثل لبيب اليومي (${DailyPuzzlePicker.todayKey()})!\n${puzzle.hikma}\n#لبيب_ألغاز_وأمثال"
  } else {
    "تجاوزت المستوى ${puzzle.displayNumber} في لعبة لبيب: ألغاز وأمثال (سلسلة $streak)!\n${puzzle.hikma}"
  }
  val intent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_TEXT, text)
  }
  runCatching { context.startActivity(Intent.createChooser(intent, "شارك إنجازك")) }
}
