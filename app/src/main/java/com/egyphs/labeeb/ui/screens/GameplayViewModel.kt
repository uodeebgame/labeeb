package com.egyphs.labeeb.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.egyphs.labeeb.audio.FeedbackManager
import com.egyphs.labeeb.data.arabic.ArabicNormalizer
import com.egyphs.labeeb.data.arabic.CampaignMechanicBuilder
import com.egyphs.labeeb.data.arabic.LetterBankBuilder
import com.egyphs.labeeb.data.model.CampaignMechanic
import com.egyphs.labeeb.data.model.HintTier
import com.egyphs.labeeb.data.model.LabeebMood
import com.egyphs.labeeb.data.model.LevelType
import com.egyphs.labeeb.data.model.PuzzleRecord
import com.egyphs.labeeb.data.model.RainArenaDefaults
import com.egyphs.labeeb.data.model.UserPreferences
import com.egyphs.labeeb.data.repository.GameRepository
import com.egyphs.labeeb.data.repository.SolveOutcome
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

data class TrayTile(
  val index: Int,
  val char: String,
  val isUsed: Boolean = false,
  val isEliminated: Boolean = false
)

data class AnswerSlot(
  val index: Int,
  val expectedChar: String,
  val placedChar: String? = null,
  val sourceTrayIndex: Int? = null,
  val isLockedByHint: Boolean = false
)

data class GameplayUiState(
  val puzzle: PuzzleRecord? = null,
  val isDailyMode: Boolean = false,
  val isEndlessMode: Boolean = false,
  val endlessPackId: String? = null,
  val endlessPackTitle: String? = null,
  val endlessIndex: Int = 0,
  val endlessTotal: Int = 0,
  val slots: List<AnswerSlot> = emptyList(),
  val tray: List<TrayTile> = emptyList(),
  val trayCols: Int = 5,
  val trayCellIndices: List<Int?> = emptyList(),
  val choiceOptions: List<String> = emptyList(),
  val selectedChoice: String? = null,
  val selectedWrongChoice: String? = null,
  val teachingBannerDismissed: Boolean = false,
  val rainEliminatedWords: Set<String> = emptySet(),
  val rainWaveTick: Int = 0,
  val hunterSelectedCells: List<Int> = emptyList(),
  val hunterWrongCells: Set<Int> = emptySet(),
  val hunterEliminatedCells: Set<Int> = emptySet(),
  val hunterHintStartCell: Int? = null,
  val caravanRailResetTick: Int = 0,
  val caravanFrozen: Boolean = false,
  val caravanWrongVocalized: String? = null,
  val caravanDecoyEliminated: Boolean = false,
  val snakeGridWords: List<String> = emptyList(),
  val snakeCollectedWords: List<String> = emptyList(),
  val snakeWrongWord: String? = null,
  val snakeEliminatedWords: Set<String> = emptySet(),
  val mood: LabeebMood = LabeebMood.IDLE,
  val bubbleMessage: String? = null,
  val hintsUsedCount: Int = 0,
  val isHintsSheetOpen: Boolean = false,
  val showExitDialog: Boolean = false,
  val showProvenancePreview: Boolean = false,
  val snackbarMessage: String? = null,
  val toastId: Int = 0,
  val incompleteShakeTick: Int = 0,
  val wrongShakeTick: Int = 0,
  val lastPlacedSlotIndex: Int? = null,
  val lastPlacedTick: Int = 0,
  val winOutcome: SolveOutcome? = null,
  val dailyRewardEarned: Int? = null,
  val prefs: UserPreferences = UserPreferences(),
  val ftueHighlightFreeHint: Boolean = false,
  val totalCampaignLevels: Int = 0,
  val isOnline: Boolean = false
) {
  val trayCells: List<TrayTile?>
    get() = if (trayCellIndices.isNotEmpty()) {
      trayCellIndices.map { idx -> idx?.let(tray::getOrNull) }
    } else {
      tray
    }
  val filledSlotsCount: Int
    get() = slots.count { it.placedChar != null }
  val allSlotsFilled: Boolean
    get() = slots.isNotEmpty() && slots.all { it.placedChar != null }
}

/**
 * Pure helper resetting non-hint-locked slots and freeing every corresponding tray tile
 * after a wrong submission (P1-2). Tested directly in unit tests.
 */
fun applyWrongAnswerReset(
  slots: List<AnswerSlot>,
  tray: List<TrayTile>
): Pair<List<AnswerSlot>, List<TrayTile>> {
  val lockedTrayIndices = slots.filter { it.isLockedByHint }.mapNotNull { it.sourceTrayIndex }.toSet()
  val resetSlots = slots.map { slot ->
    if (slot.isLockedByHint) slot else slot.copy(placedChar = null, sourceTrayIndex = null)
  }
  val resetTray = tray.map { tile ->
    if (tile.index in lockedTrayIndices) tile else tile.copy(isUsed = false)
  }
  return resetSlots to resetTray
}

class GameplayViewModel(
  private val repository: GameRepository,
  private val feedback: FeedbackManager
) : ViewModel() {

  private val _uiState = MutableStateFlow(
    GameplayUiState(
      totalCampaignLevels = repository.puzzles.size,
      isOnline = repository.isDeviceOnline()
    )
  )
  val uiState: StateFlow<GameplayUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      repository.preferencesFlow.collect { p ->
        _uiState.update { it.copy(prefs = p, isOnline = repository.isDeviceOnline()) }
      }
    }
  }

  fun loadLevelByDisplay(displayNumber: Int) {
    val puzzle = repository.getPuzzleByDisplay(displayNumber) ?: repository.puzzles.firstOrNull() ?: return
    preparePuzzle(puzzle, isDaily = false)
  }

  fun loadDailyPuzzle() {
    val puzzle = repository.getTodayDailyPuzzle() ?: return
    preparePuzzle(puzzle, isDaily = true)
  }

  fun loadEndlessPuzzle(packId: String, itemIndex: Int = 0) {
    val pack = repository.getEndlessPack(packId) ?: repository.endlessPacks.firstOrNull() ?: return
    if (pack.items.isEmpty()) return
    val safeIdx = ((itemIndex % pack.items.size) + pack.items.size) % pack.items.size
    preparePuzzle(
      puzzle = pack.items[safeIdx],
      isDaily = false,
      isEndless = true,
      packId = pack.packId,
      packTitle = pack.titleAr,
      endlessIndex = safeIdx,
      endlessTotal = pack.items.size
    )
  }

  private fun preparePuzzle(
    puzzle: PuzzleRecord,
    isDaily: Boolean,
    isEndless: Boolean = false,
    packId: String? = null,
    packTitle: String? = null,
    endlessIndex: Int = 0,
    endlessTotal: Int = 0
  ) {
    val exactTargetLetters = ArabicNormalizer.compactLetters(puzzle.answer)
    val rng = Random(puzzle.id * 31 + 7)
    val isLettersTileMode = puzzle.mechanic == CampaignMechanic.LETTERS && !puzzle.isChoiceMode

    val tray: List<TrayTile>
    val trayCols: Int
    val trayCellIndices: List<Int?>
    if (!isLettersTileMode) {
      tray = emptyList()
      trayCols = 5
      trayCellIndices = emptyList()
    } else {
      check(puzzle.trayLayoutCells.isNotEmpty() && puzzle.trayCols > 0) {
        "Missing prebuilt LetterTrayLayout on LETTERS puzzle ${puzzle.displayNumber} (${puzzle.itemId})"
      }
      val layoutCols = puzzle.trayCols
      val layoutCells = puzzle.trayLayoutCells
      val builtTray = mutableListOf<TrayTile>()
      val builtIndices = ArrayList<Int?>(layoutCells.size)
      for (ch in layoutCells) {
        if (ch != null) {
          val tileIndex = builtTray.size
          builtTray.add(TrayTile(index = tileIndex, char = ch.toString()))
          builtIndices.add(tileIndex)
        } else {
          builtIndices.add(null)
        }
      }
      tray = builtTray
      trayCols = layoutCols
      trayCellIndices = builtIndices
    }

    val slots = if (!isLettersTileMode) {
      emptyList()
    } else {
      exactTargetLetters.mapIndexed { idx, ch -> AnswerSlot(index = idx, expectedChar = ch.toString()) }
    }

    val choiceOptions = if (puzzle.isChoiceMode) {
      val base = if (puzzle.options.isNotEmpty()) {
        puzzle.options
      } else {
        listOf(puzzle.answer) + puzzle.distractors
      }
      if (puzzle.type == LevelType.LOGIC || puzzle.type.wireKey.startsWith("choose_")) {
        base
      } else {
        base.distinct().shuffled(rng)
      }
    } else emptyList()

    val snakeGridWords = if (puzzle.mechanic == CampaignMechanic.SNAKE && puzzle.rootFamily != null) {
      val derived = puzzle.rootFamily.derivedWords.distinct()
      val decoys = puzzle.rootFamily.decoys.distinct().filter { it !in derived }
      (derived + decoys.take((9 - derived.size).coerceAtLeast(0)))
        .shuffled(Random(puzzle.id * 19 + 5))
    } else emptyList()

    val currentPrefs = _uiState.value.prefs
    val isFtueLevel1 = isLettersTileMode && !isDaily && !isEndless && puzzle.displayNumber == 1 && !currentPrefs.freeStarterHintUsed

    val initialBubble = when {
      puzzle.isChoiceMode -> "اختار الإجابة الصحيحة من الأربعة"
      puzzle.mechanic == CampaignMechanic.RAIN -> "اختر الكلمة الصحيحة وتجنب الفخاخ — يظهر ✓ بالأخضر للصح و⚠ بالأحمر للخطأ عند اللمس"
      puzzle.mechanic == CampaignMechanic.HUNTER -> "اضغط حروف الإجابة بالترتيب في أي مكان على اللوحة"
      puzzle.mechanic == CampaignMechanic.CARAVAN -> "اقرأ السياق واختر الضبط الصحيح — يظهر ✓ بالأخضر للصح و⚠ بالأحمر للخطأ عند اللمس"
      puzzle.mechanic == CampaignMechanic.SNAKE -> "اختر الكلمات المشتقة من الجذر المعروض — يظهر ✓ بالأخضر للصح و⚠ بالأحمر للخطأ عند اللمس"
      isFtueLevel1 -> "اضغط على الحرف المناسب لإكمال المثل، أو جرّب همسة لبيب مجاناً!"
      puzzle.isRelaxedLevel -> "خذ وقتك — هذا المستوى هادئ بدون مؤقت"
      else -> null
    }

    _uiState.value = GameplayUiState(
      puzzle = puzzle,
      isDailyMode = isDaily,
      isEndlessMode = isEndless,
      endlessPackId = packId,
      endlessPackTitle = packTitle,
      endlessIndex = endlessIndex,
      endlessTotal = endlessTotal,
      slots = slots,
      tray = tray,
      trayCols = trayCols,
      trayCellIndices = trayCellIndices,
      choiceOptions = choiceOptions,
      snakeGridWords = snakeGridWords,
      mood = if (currentPrefs.winStreak >= 3) LabeebMood.STREAK else LabeebMood.IDLE,
      bubbleMessage = initialBubble,
      prefs = currentPrefs,
      ftueHighlightFreeHint = isFtueLevel1,
      totalCampaignLevels = repository.puzzles.size,
      isOnline = repository.isDeviceOnline()
    )

    // P1-6: Restore saved in-progress state for campaign levels
    if (!isDaily && !isEndless) {
      viewModelScope.launch {
        val raw = repository.getInProgressJson(puzzle.id)
        if (raw.isNotBlank()) {
          restoreInProgress(puzzle.id, raw)
        }
      }
    }
  }

  private fun restoreInProgress(expectedPuzzleId: Int, rawJson: String) {
    val state = _uiState.value
    val puzzle = state.puzzle ?: return
    if (puzzle.id != expectedPuzzleId || state.winOutcome != null) return
    runCatching {
      val root = JSONObject(rawJson)
      val savedHints = root.optInt("hintsUsed", 0)
      if (puzzle.isChoiceMode) {
        val selected = root.optString("selectedChoice", "").ifBlank { null }
        val wrong = root.optString("wrongChoice", "").ifBlank { null }
        val optsArr = root.optJSONArray("choices")
        val restoredOpts = if (optsArr != null && optsArr.length() >= 2) {
          List(optsArr.length()) { optsArr.getString(it) }
        } else state.choiceOptions
        _uiState.update {
          it.copy(
            choiceOptions = restoredOpts,
            selectedChoice = selected?.takeIf { s -> s in restoredOpts },
            selectedWrongChoice = wrong,
            hintsUsedCount = savedHints,
            bubbleMessage = if (savedHints > 0 || wrong != null || selected != null) "عدت إلى تقدمك المحفوظ في هذا اللغز" else it.bubbleMessage
          )
        }
        return
      }

      if (puzzle.mechanic == CampaignMechanic.SNAKE) {
        val collectedArr = root.optJSONArray("snakeCollected") ?: return
        val collected = List(collectedArr.length()) { collectedArr.getString(it) }
          .filter { it in state.snakeGridWords }
        if (collected.isNotEmpty() || savedHints > 0) {
          _uiState.update {
            it.copy(
              snakeCollectedWords = collected,
              hintsUsedCount = savedHints,
              bubbleMessage = "عدت إلى تقدمك المحفوظ في هذا اللغز"
            )
          }
        }
        return
      }

      if (puzzle.mechanic != CampaignMechanic.LETTERS) return

      val placedArr = root.optJSONArray("placed") ?: return
      if (placedArr.length() != state.slots.size) return
      val trayIdxArr = root.optJSONArray("trayIdx") ?: return
      val lockedArr = root.optJSONArray("locked") ?: return
      val eliminatedArr = root.optJSONArray("eliminated")

      val eliminatedSet = mutableSetOf<Int>()
      if (eliminatedArr != null) {
        for (i in 0 until eliminatedArr.length()) eliminatedSet.add(eliminatedArr.getInt(i))
      }

      val usedTrayIndices = mutableSetOf<Int>()
      val newSlots = state.slots.mapIndexed { i, slot ->
        val placed = placedArr.optString(i, "").ifBlank { null }
        val src = trayIdxArr.optInt(i, -1).takeIf { it in state.tray.indices }
        val locked = lockedArr.optBoolean(i, false)
        if (placed != null && src != null) usedTrayIndices.add(src)
        slot.copy(placedChar = placed, sourceTrayIndex = src, isLockedByHint = locked)
      }
      val newTray = state.tray.map { tile ->
        tile.copy(isUsed = tile.index in usedTrayIndices, isEliminated = tile.index in eliminatedSet)
      }
      val hasProgress = newSlots.any { it.placedChar != null } || eliminatedSet.isNotEmpty() || savedHints > 0
      if (hasProgress) {
        _uiState.update {
          it.copy(
            slots = newSlots,
            tray = newTray,
            hintsUsedCount = savedHints,
            bubbleMessage = "عدت إلى تقدمك المحفوظ في هذا اللغز"
          )
        }
      }
    }
  }

  private fun persistCurrentInProgress() {
    val state = _uiState.value
    val puzzle = state.puzzle ?: return
    if (state.isDailyMode || state.isEndlessMode || state.winOutcome != null || state.dailyRewardEarned != null) return
    val json = runCatching {
      val root = JSONObject()
      root.put("hintsUsed", state.hintsUsedCount)
      when {
        puzzle.isChoiceMode -> {
          root.put("selectedChoice", state.selectedChoice.orEmpty())
          root.put("wrongChoice", state.selectedWrongChoice.orEmpty())
          root.put("choices", JSONArray(state.choiceOptions))
        }
        puzzle.mechanic == CampaignMechanic.SNAKE -> {
          root.put("snakeCollected", JSONArray(state.snakeCollectedWords))
        }
        puzzle.mechanic == CampaignMechanic.LETTERS -> {
          root.put("placed", JSONArray(state.slots.map { it.placedChar.orEmpty() }))
          root.put("trayIdx", JSONArray(state.slots.map { it.sourceTrayIndex ?: -1 }))
          root.put("locked", JSONArray(state.slots.map { it.isLockedByHint }))
          root.put("eliminated", JSONArray(state.tray.filter { it.isEliminated }.map { it.index }))
        }
      }
      root.toString()
    }.getOrDefault("")
    viewModelScope.launch { repository.saveInProgressJson(puzzle.id, json) }
  }

  fun dismissTeachingBanner() {
    val puzzle = _uiState.value.puzzle
    _uiState.update { it.copy(teachingBannerDismissed = true) }
    if (puzzle != null && puzzle.isTeachingLevel) {
      viewModelScope.launch { repository.markTeachingMechanicSeen(puzzle.mechanic.wireKey) }
    }
  }

  fun onTrayTileClick(tileIndex: Int) {
    val state = _uiState.value
    if (state.puzzle == null || state.winOutcome != null || state.dailyRewardEarned != null) return
    val tile = state.tray.getOrNull(tileIndex) ?: return
    if (tile.isUsed || tile.isEliminated) return
    val openSlotIdx = state.slots.indexOfFirst { it.placedChar == null }
    if (openSlotIdx == -1) {
      showToast("كل الخانات ممتلئة — اضغط «تأكيد» للتحقق")
      return
    }

    feedback.onTap(state.prefs.isSfxEnabled)
    val newSlots = state.slots.toMutableList().apply {
      this[openSlotIdx] = this[openSlotIdx].copy(placedChar = tile.char, sourceTrayIndex = tile.index)
    }
    val newTray = state.tray.toMutableList().apply {
      this[tileIndex] = this[tileIndex].copy(isUsed = true)
    }
    _uiState.update {
      it.copy(
        slots = newSlots,
        tray = newTray,
        selectedWrongChoice = null,
        lastPlacedSlotIndex = openSlotIdx,
        lastPlacedTick = it.lastPlacedTick + 1
      )
    }
    persistCurrentInProgress()
  }

  /**
   * UI Fix 2: Handles BOTH choice mode (submitting `selectedChoice`) and classic `letters` slot mode.
   */
  fun onConfirmClick() {
    val state = _uiState.value
    val puzzle = state.puzzle ?: return
    if (state.winOutcome != null || state.dailyRewardEarned != null) return

    if (puzzle.isChoiceMode) {
      val chosen = state.selectedChoice
      if (chosen == null) {
        feedback.onError(state.prefs.isSfxEnabled)
        _uiState.update {
          it.copy(
            incompleteShakeTick = it.incompleteShakeTick + 1,
            snackbarMessage = "اختر إجابة أولاً ثم اضغط «تأكيد»",
            toastId = it.toastId + 1
          )
        }
        return
      }
      if (ArabicNormalizer.normalize(chosen) == ArabicNormalizer.normalize(puzzle.answer)) {
        onCorrectAnswer()
      } else {
        _uiState.update { it.copy(selectedWrongChoice = chosen, selectedChoice = null) }
        onWrongAnswer()
      }
      return
    }

    if (puzzle.mechanic != CampaignMechanic.LETTERS) return

    if (!state.allSlotsFilled) {
      val filled = state.filledSlotsCount
      val total = state.slots.size
      feedback.onError(state.prefs.isSfxEnabled)
      _uiState.update {
        it.copy(
          incompleteShakeTick = it.incompleteShakeTick + 1,
          snackbarMessage = "لسه فيه خانات فاضية (\u2066$filled/$total\u2069)",
          toastId = it.toastId + 1
        )
      }
      return
    }

    val userText = state.slots.joinToString("") { it.placedChar.orEmpty() }
    val expectedCompact = ArabicNormalizer.normalizedCompactLetters(puzzle.answer).joinToString("")
    val actualCompact = ArabicNormalizer.normalizedCompactLetters(userText).joinToString("")
    if (actualCompact == expectedCompact) {
      onCorrectAnswer()
    } else {
      onWrongAnswer()
    }
  }

  fun onSlotClick(slotIndex: Int) {
    val state = _uiState.value
    if (state.winOutcome != null || state.dailyRewardEarned != null) return
    val slot = state.slots.getOrNull(slotIndex) ?: return
    if (slot.isLockedByHint || slot.placedChar == null) return
    feedback.onTap(state.prefs.isSfxEnabled)
    val newSlots = state.slots.toMutableList().apply {
      this[slotIndex] = slot.copy(placedChar = null, sourceTrayIndex = null)
    }
    val newTray = state.tray.toMutableList().apply {
      val src = slot.sourceTrayIndex
      if (src != null && src in indices) {
        this[src] = this[src].copy(isUsed = false)
      }
    }
    _uiState.update { it.copy(slots = newSlots, tray = newTray) }
    persistCurrentInProgress()
  }

  fun onBackspace() {
    val state = _uiState.value
    if (state.winOutcome != null || state.dailyRewardEarned != null) return
    val lastFilled = state.slots.indexOfLast { it.placedChar != null && !it.isLockedByHint }
    if (lastFilled != -1) onSlotClick(lastFilled)
  }

  /**
   * UI Fix 2: Selecting a choice option highlights it WITHOUT submitting; the player confirms via `onConfirmClick`.
   */
  fun onChoiceClick(option: String) {
    val state = _uiState.value
    val puzzle = state.puzzle ?: return
    if (!puzzle.isChoiceMode || state.winOutcome != null || state.dailyRewardEarned != null) return
    feedback.onTap(state.prefs.isSfxEnabled)
    _uiState.update {
      it.copy(
        selectedChoice = option,
        selectedWrongChoice = null
      )
    }
    persistCurrentInProgress()
  }

  // --- Embedded Campaign Mechanic Handlers (`rain`, `hunter`, `caravan`, `snake`) ---

  fun onRainWordTapped(word: String) {
    val state = _uiState.value
    val puzzle = state.puzzle ?: return
    if (puzzle.mechanic != CampaignMechanic.RAIN || state.winOutcome != null || state.dailyRewardEarned != null) return
    if (ArabicNormalizer.normalize(word) == ArabicNormalizer.normalize(puzzle.answer)) {
      onCorrectAnswer()
    } else {
      _uiState.update {
        it.copy(
          rainEliminatedWords = it.rainEliminatedWords + ArabicNormalizer.normalize(word),
          rainWaveTick = it.rainWaveTick + 1
        )
      }
      onWrongAnswer("⚠ «$word» ليست الإجابة الصحيحة — جرّب كلمة أخرى!")
    }
  }

  fun onRainWaveMissed() {
    val state = _uiState.value
    val puzzle = state.puzzle ?: return
    if (puzzle.mechanic != CampaignMechanic.RAIN || state.winOutcome != null || state.dailyRewardEarned != null) return
    _uiState.update { it.copy(rainWaveTick = it.rainWaveTick + 1) }
    onWrongAnswer("فاتتك الكلمة الصحيحة! ها هي تسقط من جديد")
  }

  fun onHunterCellTap(cellIdx: Int) {
    val state = _uiState.value
    val puzzle = state.puzzle ?: return
    if (puzzle.mechanic != CampaignMechanic.HUNTER || state.winOutcome != null || state.dailyRewardEarned != null) return
    if (state.hunterWrongCells.isNotEmpty() || cellIdx in state.hunterEliminatedCells) return
    val grid = puzzle.hunterGrid
    if (cellIdx !in grid.indices) return

    val current = state.hunterSelectedCells
    if (current.lastOrNull() == cellIdx) {
      feedback.onTap(state.prefs.isSfxEnabled)
      _uiState.update { it.copy(hunterSelectedCells = current.dropLast(1)) }
      return
    }
    val existingPos = current.indexOf(cellIdx)
    if (existingPos >= 0) {
      feedback.onTap(state.prefs.isSfxEnabled)
      _uiState.update { it.copy(hunterSelectedCells = current.take(existingPos + 1)) }
      return
    }

    feedback.onTap(state.prefs.isSfxEnabled)
    val nextChain = current + cellIdx

    val expectedNorm = ArabicNormalizer.normalizedCompactLetters(puzzle.answer).joinToString("")
    val formedNorm = nextChain.joinToString("") { ArabicNormalizer.normalize(grid[it]) }

    if (formedNorm == expectedNorm) {
      _uiState.update { it.copy(hunterSelectedCells = nextChain) }
      onCorrectAnswer()
      return
    }

    if (nextChain.size >= expectedNorm.length) {
      _uiState.update {
        it.copy(
          hunterSelectedCells = emptyList(),
          hunterWrongCells = nextChain.toSet()
        )
      }
      onWrongAnswer()
      viewModelScope.launch {
        delay(RainArenaDefaults.WRONG_REVEAL_HOLD_MS)
        _uiState.update { it.copy(hunterWrongCells = emptySet()) }
      }
      return
    }

    _uiState.update { it.copy(hunterSelectedCells = nextChain) }
  }

  fun onHunterClear() {
    val state = _uiState.value
    if (state.hunterSelectedCells.isEmpty()) return
    feedback.onTap(state.prefs.isSfxEnabled)
    _uiState.update { it.copy(hunterSelectedCells = emptyList()) }
  }

  fun onCaravanPick(vocalized: String) {
    val state = _uiState.value
    val puzzle = state.puzzle ?: return
    val challenge = puzzle.tashkeelChallenge ?: return
    if (puzzle.mechanic != CampaignMechanic.CARAVAN || state.winOutcome != null || state.dailyRewardEarned != null) return

    if (ArabicNormalizer.matchesWithHarakat(vocalized, challenge.vocalizedAnswer)) {
      onCorrectAnswer()
    } else {
      _uiState.update { it.copy(caravanWrongVocalized = vocalized) }
      onWrongAnswer("انتبه للحركة! الصحيح بمعنى «${challenge.promptMeaning}»")
      viewModelScope.launch {
        delay(RainArenaDefaults.WRONG_REVEAL_HOLD_MS)
        _uiState.update {
          if (it.caravanWrongVocalized == vocalized) it.copy(caravanWrongVocalized = null) else it
        }
      }
    }
  }

  fun onCaravanTimeout() {
    val state = _uiState.value
    val puzzle = state.puzzle ?: return
    if (puzzle.mechanic != CampaignMechanic.CARAVAN || state.winOutcome != null || state.dailyRewardEarned != null) return
    _uiState.update { it.copy(caravanRailResetTick = it.caravanRailResetTick + 1) }
    onWrongAnswer("وصلت القافلة! أسرع باختيار الضبط الصحيح")
  }

  fun onSnakeWordTap(word: String) {
    val state = _uiState.value
    val puzzle = state.puzzle ?: return
    val family = puzzle.rootFamily ?: return
    if (puzzle.mechanic != CampaignMechanic.SNAKE || state.winOutcome != null || state.dailyRewardEarned != null) return
    if (word in state.snakeCollectedWords || word in state.snakeEliminatedWords) return

    if (word in family.derivedWords) {
      val nextCollected = state.snakeCollectedWords + word
      val okMsg = "أحسنت! ✓ «$word» من جذر ${family.letters.joinToString(" · ")}"
      val isFinal = nextCollected.size >= family.derivedWords.size
      if (!isFinal) {
        feedback.onCorrect(state.prefs.isSfxEnabled)
      }
      _uiState.update {
        it.copy(
          snakeCollectedWords = nextCollected,
          bubbleMessage = okMsg,
          snackbarMessage = if (isFinal) null else okMsg,
          toastId = if (isFinal) it.toastId else it.toastId + 1
        )
      }
      persistCurrentInProgress()
      if (isFinal) {
        onCorrectAnswer()
      }
    } else {
      _uiState.update { it.copy(snakeWrongWord = word) }
      onWrongAnswer("⚠ «$word» ليس من جذر ${family.letters.joinToString(" · ")} — سلسلتك مستمرة!")
      viewModelScope.launch {
        delay(RainArenaDefaults.WRONG_REVEAL_HOLD_MS)
        _uiState.update {
          if (it.snakeWrongWord == word) it.copy(snakeWrongWord = null) else it
        }
      }
    }
  }

  fun openHintsSheet() {
    // P1-7: Always clear transient toast banner when opening modal sheet
    _uiState.update { it.copy(isHintsSheetOpen = true, snackbarMessage = null) }
  }

  fun closeHintsSheet() {
    // P1-7: Always clear transient toast banner when closing modal sheet
    _uiState.update { it.copy(isHintsSheetOpen = false, snackbarMessage = null) }
  }

  fun requestExitDialog(show: Boolean) {
    // P1-7: Always clear transient toast banner when opening/closing dialog
    _uiState.update { it.copy(showExitDialog = show, snackbarMessage = null) }
  }

  fun toggleProvenancePreview() {
    _uiState.update { it.copy(showProvenancePreview = !it.showProvenancePreview) }
  }

  fun clearSnackbar() {
    _uiState.update { it.copy(snackbarMessage = null) }
  }

  private fun showToast(message: String) {
    _uiState.update { it.copy(snackbarMessage = message, toastId = it.toastId + 1) }
  }

  fun toggleSfx() {
    viewModelScope.launch { repository.setSfxEnabled(!_uiState.value.prefs.isSfxEnabled) }
  }

  fun applyHint(tier: HintTier) {
    val state = _uiState.value
    if (state.winOutcome != null || state.dailyRewardEarned != null) return
    val puzzle = state.puzzle ?: return
    viewModelScope.launch {
      val isFreeStarter = !state.isDailyMode &&
        !state.isEndlessMode &&
        puzzle.displayNumber == 1 &&
        tier == HintTier.EXPOSE_LETTER &&
        !repository.preferencesFlow.first().freeStarterHintUsed

      val charged = when {
        isFreeStarter -> {
          repository.markStarterHintUsed()
          true
        }
        tier == HintTier.EXPOSE_LETTER && repository.consumeDailyFreeHintIfAvailable() -> true
        else -> repository.spendCoins(tier.costCoins)
      }

      if (!charged) {
        _uiState.update {
          it.copy(
            isHintsSheetOpen = false,
            snackbarMessage = "تحتاج ${tier.costCoins} عملة لتفعيل «${tier.titleAr}» — اكسب عملات مجانية من اليومية أو الألعاب",
            toastId = it.toastId + 1,
            mood = LabeebMood.IDLE
          )
        }
        return@launch
      }

      feedback.onHint(state.prefs.isSfxEnabled)
      when (tier) {
        HintTier.EXPOSE_LETTER -> applyExposeLetter(puzzle)
        HintTier.REMOVE_WRONG -> applyRemoveWrong(puzzle)
        HintTier.SOLVE_QUESTION -> applyFullSolveByLabeeb(puzzle)
      }
    }
  }

  /** P1-4: Distinct «محلول بلبيب» state — 0 stars, 0 coins, 0 XP, does NOT increment self-solved count or streak. */
  private suspend fun applyFullSolveByLabeeb(puzzle: PuzzleRecord) {
    val state = _uiState.value
    if (state.isDailyMode) {
      _uiState.update {
        it.copy(
          isHintsSheetOpen = false,
          hintsUsedCount = it.hintsUsedCount + 1,
          ftueHighlightFreeHint = false,
          winOutcome = SolveOutcome(0, 0, 0, 0, it.prefs.winStreak, stars = 0, solvedByLabeeb = true),
          mood = LabeebMood.HINT,
          bubbleMessage = "لبيب حلّها لك — تعلّم الحكمة وعُد غداً لتحدّي جديد!"
        )
      }
      return
    }

    val outcome = repository.recordLevelSolvedByLabeeb(puzzle, isEndless = state.isEndlessMode)
    _uiState.update {
      it.copy(
        isHintsSheetOpen = false,
        snackbarMessage = null,
        hintsUsedCount = it.hintsUsedCount + 1,
        ftueHighlightFreeHint = false,
        winOutcome = outcome,
        mood = LabeebMood.HINT,
        bubbleMessage = "لبيب حلّها لك — يمكنك إعادة المحاولة لاحقاً لحلها بنفسك!"
      )
    }
  }

  private fun applyExposeLetter(puzzle: PuzzleRecord) {
    val state = _uiState.value
    when {
      puzzle.isChoiceMode -> {
        val wrongOption = state.choiceOptions.firstOrNull {
          ArabicNormalizer.normalize(it) != ArabicNormalizer.normalize(puzzle.answer)
        }
        _uiState.update {
          it.copy(
            isHintsSheetOpen = false,
            hintsUsedCount = it.hintsUsedCount + 1,
            selectedWrongChoice = wrongOption,
            selectedChoice = if (it.selectedChoice == wrongOption) null else it.selectedChoice,
            mood = LabeebMood.HINT,
            bubbleMessage = "استبعدت لك همسة لبيب خياراً خاطئاً!",
            ftueHighlightFreeHint = false
          )
        }
        persistCurrentInProgress()
      }

      puzzle.mechanic == CampaignMechanic.RAIN -> {
        val normAns = ArabicNormalizer.normalize(puzzle.answer)
        val decoy = puzzle.rainOptions.firstOrNull {
          val n = ArabicNormalizer.normalize(it)
          n != normAns && n !in state.rainEliminatedWords
        }
        _uiState.update {
          it.copy(
            isHintsSheetOpen = false,
            hintsUsedCount = it.hintsUsedCount + 1,
            rainEliminatedWords = if (decoy != null) it.rainEliminatedWords + ArabicNormalizer.normalize(decoy) else it.rainEliminatedWords,
            mood = LabeebMood.HINT,
            bubbleMessage = "استبعدت لك همسة لبيب فخاً من السماء!",
            ftueHighlightFreeHint = false
          )
        }
      }

      puzzle.mechanic == CampaignMechanic.HUNTER -> {
        val path = findHunterSolutionPath(puzzle.answer, puzzle.hunterGrid)
        val prefixCount = if (path.size > 2) (state.hunterSelectedCells.size + 1).coerceAtMost(path.size - 1) else 1.coerceAtMost(path.size)
        val revealedPrefix = path.take(prefixCount)
        _uiState.update {
          it.copy(
            isHintsSheetOpen = false,
            hintsUsedCount = it.hintsUsedCount + 1,
            hunterHintStartCell = path.firstOrNull(),
            hunterSelectedCells = revealedPrefix,
            mood = LabeebMood.HINT,
            bubbleMessage = if (path.isNotEmpty()) {
              "كشفت لك همسة لبيب بداية الحروف: ${revealedPrefix.joinToString(" ← ") { c -> puzzle.hunterGrid[c] }}"
            } else "ابحث عن حروف الإجابة بالترتيب في أي مكان!",
            ftueHighlightFreeHint = false
          )
        }
      }

      puzzle.mechanic == CampaignMechanic.CARAVAN -> {
        val ch = puzzle.tashkeelChallenge
        _uiState.update {
          it.copy(
            isHintsSheetOpen = false,
            hintsUsedCount = it.hintsUsedCount + 1,
            caravanFrozen = true,
            mood = LabeebMood.HINT,
            bubbleMessage = if (ch != null) {
              "تجمّدت القافلة! الضبط المطلوب يحمل (${ch.harakatName})"
            } else "تجمّدت القافلة مؤقتاً!",
            ftueHighlightFreeHint = false
          )
        }
      }

      puzzle.mechanic == CampaignMechanic.SNAKE -> {
        val family = puzzle.rootFamily
        val nextWord = family?.derivedWords?.firstOrNull { it !in state.snakeCollectedWords }
        if (nextWord != null) {
          val updated = state.snakeCollectedWords + nextWord
          _uiState.update {
            it.copy(
              isHintsSheetOpen = false,
              hintsUsedCount = it.hintsUsedCount + 1,
              snakeCollectedWords = updated,
              mood = LabeebMood.HINT,
              bubbleMessage = "كشفت لك همسة لبيب كلمة «$nextWord»!",
              ftueHighlightFreeHint = false
            )
          }
          persistCurrentInProgress()
          if (updated.size >= family.derivedWords.size) {
            onCorrectAnswer()
          }
        }
      }

      else -> {
        val targetIdx = state.slots.indexOfFirst {
          !it.isLockedByHint && (it.placedChar == null || ArabicNormalizer.normalize(it.placedChar) != ArabicNormalizer.normalize(it.expectedChar))
        }
        if (targetIdx == -1) return
        val targetSlot = state.slots[targetIdx]
        val newSlots = state.slots.toMutableList()
        val newTray = state.tray.toMutableList()

        targetSlot.sourceTrayIndex?.let { oldIdx ->
          if (oldIdx in newTray.indices) newTray[oldIdx] = newTray[oldIdx].copy(isUsed = false)
        }
        val matchIdx = newTray.indexOfFirst {
          !it.isUsed && !it.isEliminated && ArabicNormalizer.normalize(it.char) == ArabicNormalizer.normalize(targetSlot.expectedChar)
        }
        if (matchIdx != -1) {
          newTray[matchIdx] = newTray[matchIdx].copy(isUsed = true)
        }
        newSlots[targetIdx] = targetSlot.copy(
          placedChar = targetSlot.expectedChar,
          sourceTrayIndex = if (matchIdx != -1) matchIdx else null,
          isLockedByHint = true
        )

        _uiState.update {
          it.copy(
            slots = newSlots,
            tray = newTray,
            isHintsSheetOpen = false,
            hintsUsedCount = it.hintsUsedCount + 1,
            mood = LabeebMood.HINT,
            bubbleMessage = "كشفت لك همسة لبيب حرفاً!",
            ftueHighlightFreeHint = false
          )
        }
        persistCurrentInProgress()
      }
    }
  }

  private fun applyRemoveWrong(puzzle: PuzzleRecord) {
    val state = _uiState.value
    when {
      puzzle.isChoiceMode -> {
        val removed = state.choiceOptions.firstOrNull {
          ArabicNormalizer.normalize(it) != ArabicNormalizer.normalize(puzzle.answer)
        }
        _uiState.update {
          it.copy(
            isHintsSheetOpen = false,
            hintsUsedCount = it.hintsUsedCount + 1,
            choiceOptions = if (removed != null && it.choiceOptions.size > 2) it.choiceOptions - removed else it.choiceOptions,
            selectedChoice = if (it.selectedChoice == removed) null else it.selectedChoice,
            mood = LabeebMood.HINT,
            bubbleMessage = "مسح لبيب خياراً مشتتاً!"
          )
        }
        persistCurrentInProgress()
      }

      puzzle.mechanic == CampaignMechanic.RAIN -> {
        val normAns = ArabicNormalizer.normalize(puzzle.answer)
        val decoys = puzzle.rainOptions
          .map { ArabicNormalizer.normalize(it) }
          .filter { it != normAns && it !in state.rainEliminatedWords }
          .take(2)
        _uiState.update {
          it.copy(
            isHintsSheetOpen = false,
            hintsUsedCount = it.hintsUsedCount + 1,
            rainEliminatedWords = it.rainEliminatedWords + decoys,
            mood = LabeebMood.HINT,
            bubbleMessage = "مسح لبيب الكلمات المشتتة من السماء!"
          )
        }
      }

      puzzle.mechanic == CampaignMechanic.HUNTER -> {
        val pathSet = findHunterSolutionPath(puzzle.answer, puzzle.hunterGrid).toSet()
        val extra = puzzle.hunterGrid.indices
          .filter { it !in pathSet && it !in state.hunterEliminatedCells }
          .take(4)
          .toSet()
        _uiState.update {
          it.copy(
            isHintsSheetOpen = false,
            hintsUsedCount = it.hintsUsedCount + 1,
            hunterEliminatedCells = it.hunterEliminatedCells + extra,
            mood = LabeebMood.HINT,
            bubbleMessage = "أزال لبيب حروفاً مشتتة من اللوحة!"
          )
        }
      }

      puzzle.mechanic == CampaignMechanic.CARAVAN -> {
        _uiState.update {
          it.copy(
            isHintsSheetOpen = false,
            hintsUsedCount = it.hintsUsedCount + 1,
            caravanDecoyEliminated = true,
            mood = LabeebMood.HINT,
            bubbleMessage = "مسح لبيب التشكيل الخاطئ!"
          )
        }
      }

      puzzle.mechanic == CampaignMechanic.SNAKE -> {
        val derived = puzzle.rootFamily?.derivedWords?.toSet().orEmpty()
        val decoys = state.snakeGridWords
          .filter { it !in derived && it !in state.snakeEliminatedWords }
          .take(2)
        _uiState.update {
          it.copy(
            isHintsSheetOpen = false,
            hintsUsedCount = it.hintsUsedCount + 1,
            snakeEliminatedWords = it.snakeEliminatedWords + decoys,
            mood = LabeebMood.HINT,
            bubbleMessage = "مسح لبيب كلمات دخيلة عن الجذر!"
          )
        }
      }

      else -> {
        val neededChars = state.slots
          .filter { !it.isLockedByHint }
          .map { ArabicNormalizer.normalize(it.expectedChar) }
          .toMutableList()
        val newTray = state.tray.map { tile ->
          if (tile.isUsed) tile
          else {
            val norm = ArabicNormalizer.normalize(tile.char)
            if (neededChars.remove(norm)) tile else tile.copy(isEliminated = true)
          }
        }
        _uiState.update {
          it.copy(
            tray = newTray,
            isHintsSheetOpen = false,
            hintsUsedCount = it.hintsUsedCount + 1,
            mood = LabeebMood.HINT,
            bubbleMessage = "مسح لبيب الحروف الزائدة من اللوحة!"
          )
        }
        persistCurrentInProgress()
      }
    }
  }

  private fun findHunterSolutionPath(answer: String, grid: List<String>): List<Int> =
    CampaignMechanicBuilder.findNonAdjacentPath(answer, grid)

  private fun onWrongAnswer(customMessage: String? = null) {
    val state = _uiState.value
    val puzzle = state.puzzle ?: return
    feedback.onWrong(state.prefs.isSfxEnabled)
    val (clearedSlots, resetTray) = if (puzzle.mechanic != CampaignMechanic.LETTERS || puzzle.isChoiceMode) {
      state.slots to state.tray
    } else {
      // P1-2: Free all non-locked tray tiles immediately so the player can retry cleanly!
      applyWrongAnswerReset(state.slots, state.tray)
    }
    val errMsg = customMessage ?: "غلطت يا بطل، جرّب تاني!"
    _uiState.update {
      it.copy(
        slots = clearedSlots,
        tray = resetTray,
        wrongShakeTick = it.wrongShakeTick + 1,
        mood = LabeebMood.RETRY,
        bubbleMessage = errMsg,
        snackbarMessage = errMsg,
        toastId = it.toastId + 1
      )
    }
    persistCurrentInProgress()
    viewModelScope.launch { repository.recordWrongAttempt(puzzle.id) }
  }

  private fun onCorrectAnswer() {
    val state = _uiState.value
    val puzzle = state.puzzle ?: return
    feedback.onWin(state.prefs.isSfxEnabled)
    viewModelScope.launch {
      if (puzzle.isTeachingLevel) {
        repository.markTeachingMechanicSeen(puzzle.mechanic.wireKey)
      }
      if (state.isDailyMode) {
        val reward = repository.recordDailySolved(puzzle)
        _uiState.update {
          it.copy(
            dailyRewardEarned = reward,
            snackbarMessage = null,
            mood = LabeebMood.WIN,
            bubbleMessage = "عاش! أنجزت مثل لبيب اليومي"
          )
        }
      } else {
        val outcome = repository.recordLevelSolved(puzzle, state.hintsUsedCount, isEndless = state.isEndlessMode)
        _uiState.update {
          it.copy(
            winOutcome = outcome,
            snackbarMessage = null,
            mood = if (outcome.newWinStreak >= 3) LabeebMood.STREAK else LabeebMood.WIN,
            bubbleMessage = if (outcome.streakBonus > 0) "سلسلة ذهبية! +${outcome.streakBonus} عملات إضافية" else "شاطر يا بطل! إجابة صح"
          )
        }
      }
    }
  }
}
