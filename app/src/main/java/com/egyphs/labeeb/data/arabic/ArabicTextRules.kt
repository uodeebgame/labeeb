package com.egyphs.labeeb.data.arabic

object ArabicNormalizer {
  private val HARAKAT_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u0640\\u200B-\\u200F\\uFEFF]")
  private val WHITESPACE_REGEX = Regex("\\s+")

  /** Strips Arabic diacritics (tashkeel), tatweel, and zero-width characters without altering base letters. */
  fun stripDiacritics(input: String): String =
    input.replace(HARAKAT_REGEX, "")

  /**
   * Standard normalization for answer validation and lookup keys:
   *  - أ / إ / آ / ٱ -> ا
   *  - ى -> ي
   *  - ة -> ه
   *  - ؤ -> و
   *  - ئ -> ي
   *  - removes diacritics, tatweel, and zero-width characters
   */
  fun normalize(input: String): String {
    val noMarks = stripDiacritics(input.trim())
    val sb = StringBuilder(noMarks.length)
    for (ch in noMarks) {
      when (ch) {
        'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
        'ى' -> sb.append('ي')
        'ة' -> sb.append('ه')
        'ؤ' -> sb.append('و')
        'ئ' -> sb.append('ي')
        else -> sb.append(ch)
      }
    }
    return sb.toString().replace(WHITESPACE_REGEX, " ").trim()
  }

  /**
   * Preserves Arabic diacritics (فتحة، ضمة، كسرة، سكون) for exact vocalization matching
   * in قافلة التشكيل while normalizing outer whitespace, tatweel, and zero-width chars.
   */
  fun matchesWithHarakat(input: String, expected: String): Boolean {
    val cleanIn = input.replace(Regex("[\\u0640\\u200B-\\u200F\\uFEFF]"), "").trim()
    val cleanExp = expected.replace(Regex("[\\u0640\\u200B-\\u200F\\uFEFF]"), "").trim()
    return cleanIn == cleanExp
  }

  /** Removes spaces and zero-width/mark characters for compact slot counting on single/multi-word answers. */
  fun compactLetters(input: String): List<Char> =
    stripDiacritics(input).filter { !it.isWhitespace() }.toList()

  /**
   * Canonical slot & letter-bank representation:
   * strips harakat, tatweel, zero-width chars, and spaces, and folds hamzas/yaa/taa marbuta.
   * Slot count, letter bank counts, and answer comparison MUST all use this exact sequence.
   */
  fun normalizedCompactLetters(input: String): List<Char> =
    normalize(input).filter { !it.isWhitespace() }.toList()

  private fun normalizeCharSingle(ch: Char): Char = when (ch) {
    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
    'ى' -> 'ي'
    'ة' -> 'ه'
    'ؤ' -> 'و'
    'ئ' -> 'ي'
    else -> ch
  }

  private fun matchesRootRadical(wordChar: Char, rootChar: Char, rootIndex: Int): Boolean {
    if (normalizeCharSingle(wordChar) == normalizeCharSingle(rootChar)) return true
    if (rootChar in "أإآااءؤئ" && wordChar in "أإآااءؤئ") return true
    if (rootIndex > 0 && rootChar in "وياى" && wordChar in "وياى") return true
    return false
  }

  /**
   * Verifies that [word] contains all [rootLetters] as an ordered consonantal subsequence
   * (allowing Arabic hamza forms and hollow/weak middle/final radical alternations).
   */
  fun isDerivedFromRoot(word: String, rootLetters: List<String>): Boolean {
    val radicals = rootLetters.mapNotNull { it.trim().firstOrNull() }
    if (radicals.size < 2) return false
    val stripped = stripDiacritics(word).filter { !it.isWhitespace() }
    var rIdx = 0
    for (ch in stripped) {
      if (rIdx < radicals.size && matchesRootRadical(ch, radicals[rIdx], rIdx)) {
        rIdx++
      }
    }
    return rIdx == radicals.size
  }

  /**
   * Validates that a [RootFamily] has consistent `root`/`letters`, every `derivedWords` entry
   * genuinely derives from `letters`, and zero `decoys` accidentally derive from `letters`.
   */
  fun validateRootFamily(family: RootFamily, label: String = family.root): String? {
    val cleanRoot = normalize(family.root.replace("-", "").replace(" ", ""))
    val cleanLetters = family.letters.joinToString("") { normalize(it) }
    if (family.letters.size < 3 || cleanRoot != cleanLetters) {
      return "Snake '$label' root '${family.root}' mismatches letters=${family.letters}"
    }
    if (family.derivedWords.size < 3 || family.decoys.isEmpty()) {
      return "Snake '$label' requires >=3 derivedWords and >=1 decoys"
    }
    val overlap = family.derivedWords.filter { it in family.decoys }
    if (overlap.isNotEmpty()) {
      return "Snake '$label' has overlapping derived/decoys: $overlap"
    }
    val badDerived = family.derivedWords.filterNot { isDerivedFromRoot(it, family.letters) }
    if (badDerived.isNotEmpty()) {
      return "Snake '$label' (${family.root}) contains non-matching derivedWords: $badDerived"
    }
    val badDecoys = family.decoys.filter { isDerivedFromRoot(it, family.letters) }
    if (badDecoys.isNotEmpty()) {
      return "Snake '$label' (${family.root}) contains decoy matching the root: $badDecoys"
    }
    return null
  }

  /**
   * Validates a [TashkeelChallenge] pair from `tashkeel_final.json` (allowing geminated/shadda
   * variants such as عدد / عَدّ where normalized strings share at least the first two radicals).
   */
  fun validateTashkeelChallenge(ch: TashkeelChallenge, label: String = ch.baseWord): String? {
    if (ch.baseWord.isBlank() || ch.vocalizedAnswer.isBlank() || ch.decoyVocalized.isBlank() || ch.sentence.isBlank()) {
      return "Tashkeel '$label' has blank required field"
    }
    if (matchesWithHarakat(ch.vocalizedAnswer, ch.decoyVocalized)) {
      return "Tashkeel '$label' answer and decoy have identical harakat: '${ch.vocalizedAnswer}'"
    }
    val normBase = normalize(ch.baseWord)
    val normAns = normalize(ch.vocalizedAnswer)
    val normDec = normalize(ch.decoyVocalized)
    if (normBase != normAns) {
      return "Tashkeel '$label' base '${ch.baseWord}' mismatches answer '${ch.vocalizedAnswer}'"
    }
    val decoyCompatible = normDec == normBase ||
      (normDec.length >= 2 && normBase.length >= 2 && normDec.take(2) == normBase.take(2))
    if (!decoyCompatible) {
      return "Tashkeel '$label' base '${ch.baseWord}' incompatible with decoy '${ch.decoyVocalized}'"
    }
    return null
  }
}

/**
 * Single source of truth for the `letters` tile grid rendered to the player AND tested in unit tests.
 * Row-major grid of size [rows] * [cols]; non-null entries are rendered tiles, null entries are empty spacers.
 */
data class LetterTrayLayout(
  val cols: Int,
  val rows: Int,
  val cells: List<Char?>
) {
  val lettersString: String
    get() = buildString {
      cells.forEach { if (it != null) append(it) }
    }

  /**
   * Strict verifier run against the exact rendered [cells] grid:
   *  1. Exact original answer letters (no shape substitution like ك->ل or ة->ه) with exact multiplicity.
   *  2. Distractor count <= 3 and zero distractors overlapping the normalized answer letters.
   *  3. Letter-by-letter constructibility after Arabic normalization.
   *  4. Pairwise Chebyshev non-adjacency (max(|dr|, |dc|) >= 2) between ALL answer tiles
   *     (no horizontal, vertical, or diagonal contact).
   */
  fun verifySolvableAndNonAdjacent(answer: String, label: String = answer): String? {
    if (cols <= 0 || rows <= 0 || cells.size != rows * cols) {
      return "[$label] Invalid tray grid dimensions ${rows}x${cols} for cells.size=${cells.size}"
    }
    val requiredExact = ArabicNormalizer.compactLetters(answer)
    if (requiredExact.isEmpty()) {
      return "[$label] Empty answer"
    }
    val requiredNorm = ArabicNormalizer.normalizedCompactLetters(answer)
    val nonNullCells = cells.mapIndexedNotNull { idx, ch -> if (ch != null) idx to ch else null }

    // 1. Exact original answer letters with exact multiplicity (catches ك->ل, ة->ه, أ->ا, etc.)
    val exactPoolCounts = nonNullCells.groupingBy { it.second }.eachCount()
    val exactNeedCounts = requiredExact.groupingBy { it }.eachCount()
    for ((ch, need) in exactNeedCounts) {
      val have = exactPoolCounts[ch] ?: 0
      if (have < need) {
        return "[$label] Missing exact letter '$ch' (U+${ch.code.toString(16).uppercase()}): need $need, have $have in grid='$lettersString'"
      }
    }

    // 2. Distractors count <= 3 and NONE may overlap normalized answer letters
    val normPool = nonNullCells.map { (idx, ch) ->
      idx to (ArabicNormalizer.normalize(ch.toString()).singleOrNull() ?: ch)
    }
    val normNeedCounts = requiredNorm.groupingBy { it }.eachCount()
    val normPoolCounts = normPool.groupingBy { it.second }.eachCount()
    for ((ch, need) in normNeedCounts) {
      val have = normPoolCounts[ch] ?: 0
      if (have < need) {
        return "[$label] Missing normalized letter '$ch': need $need, have $have in grid='$lettersString'"
      }
    }
    val distractors = normPool.map { it.second }.toMutableList()
    for (ch in requiredNorm) {
      distractors.remove(ch)
    }
    if (distractors.size > 3) {
      return "[$label] Too many distractors (${distractors.size} > 3): $distractors"
    }
    val answerNormSet = requiredNorm.toSet()
    val overlappingDistractors = distractors.filter { it in answerNormSet }
    if (overlappingDistractors.isNotEmpty()) {
      return "[$label] Distractor overlaps answer letters: $overlappingDistractors"
    }

    // 3 & 4. Construct answer letter-by-letter after normalization with pairwise Chebyshev distance >= 2
    val cellsByNorm = normPool.groupBy({ it.second }, { it.first })
    val chosen = IntArray(requiredNorm.size) { -1 }
    val used = mutableSetOf<Int>()

    fun bt(step: Int): Boolean {
      if (step == requiredNorm.size) return true
      val candidates = cellsByNorm[requiredNorm[step]].orEmpty()
      for (cell in candidates) {
        if (cell in used) continue
        val nonAdjToAll = (0 until step).all { prev ->
          LetterBankBuilder.isChebyshevNonAdjacent(chosen[prev], cell, cols)
        }
        if (!nonAdjToAll) continue
        chosen[step] = cell
        used.add(cell)
        if (bt(step + 1)) return true
        used.remove(cell)
        chosen[step] = -1
      }
      return false
    }

    if (!bt(0)) {
      return "[$label] Answer '$answer' has no pairwise non-adjacent placement in ${rows}x${cols} grid='$lettersString'"
    }
    return null
  }
}

object LetterBankBuilder {
  private const val CLEAN_DISTRACTOR_ALPHABET = "ابتثجحخدذرزسشصضطظعغفقكلمنهوي"

  fun buildTray(
    answer: String,
    alphabet: String = CLEAN_DISTRACTOR_ALPHABET,
    targetSize: Int = 15,
    seed: Int = 7
  ): List<Char> {
    val required = ArabicNormalizer.compactLetters(answer)
    val requiredNormSet = ArabicNormalizer.normalizedCompactLetters(answer).toSet()
    val desired = maxOf(targetSize, required.size + 3)

    val candidateDistractors = alphabet
      .mapNotNull { ch -> ArabicNormalizer.normalize(ch.toString()).singleOrNull() }
      .distinct()
      .filter { it !in requiredNormSet && !it.isWhitespace() }
      .shuffled(kotlin.random.Random(seed))

    val bank = required.toMutableList()
    for (d in candidateDistractors) {
      if (bank.size >= desired) break
      bank.add(d)
    }
    bank.shuffle(kotlin.random.Random(seed * 31 + 13))
    return bank
  }

  /**
   * Checks whether two grid indices in a [cols]-column grid are Chebyshev non-adjacent
   * (neither orthogonally nor diagonally touching: max(|dr|, |dc|) >= 2).
   */
  fun isChebyshevNonAdjacent(a: Int, b: Int, cols: Int): Boolean {
    if (a == b || cols <= 0) return false
    val dr = kotlin.math.abs(a / cols - b / cols)
    val dc = kotlin.math.abs(a % cols - b % cols)
    return maxOf(dr, dc) >= 2
  }

  /**
   * Builds a guaranteed-solvable, pairwise non-adjacent [LetterTrayLayout]:
   *  - Uses the EXACT original answer letters from [ArabicNormalizer.compactLetters] (never alters shapes!).
   *  - Keeps 2–3 unique distractor letters that do NOT appear in the normalized answer.
   *  - Places ALL answer letters with pairwise Chebyshev distance >= 2 (no horizontal, vertical, or diagonal contact).
   *  - Uses minimal balanced grids (`3x3` for len <= 4, `3x5` for len <= 6, `5x5` for len <= 9) with `null` spacers.
   */
  fun buildNonAdjacentTrayLayout(
    answer: String,
    rawLetters: String,
    seed: Int
  ): LetterTrayLayout {
    val requiredExact = ArabicNormalizer.compactLetters(answer)
    val requiredNorm = ArabicNormalizer.normalizedCompactLetters(answer)
    val requiredNormSet = requiredNorm.toSet()

    // Extract clean distractors from rawLetters (subtracting normalized answer letters once each)
    val rawExact = ArabicNormalizer.compactLetters(rawLetters)
    val remainingToRemove = requiredNorm.toMutableList()
    val rawDistractors = mutableListOf<Char>()
    for (ch in rawExact) {
      val normCh = ArabicNormalizer.normalize(ch.toString()).singleOrNull() ?: ch
      if (remainingToRemove.remove(normCh)) continue
      if (normCh !in requiredNormSet && rawDistractors.none {
          (ArabicNormalizer.normalize(it.toString()).singleOrNull() ?: it) == normCh
        }
      ) {
        rawDistractors.add(ch)
      }
    }

    val distractors = rawDistractors.take(3).toMutableList()
    if (distractors.size < 2) {
      val usedNorm = requiredNormSet + distractors.mapNotNull {
        ArabicNormalizer.normalize(it.toString()).singleOrNull()
      }
      val extras = CLEAN_DISTRACTOR_ALPHABET
        .filter { ch ->
          val normCh = ArabicNormalizer.normalize(ch.toString()).singleOrNull() ?: ch
          normCh !in usedNorm
        }
        .toList()
        .shuffled(kotlin.random.Random(seed * 17 + 3))
      for (e in extras) {
        if (distractors.size >= 3) break
        distractors.add(e)
      }
    }

    val ansCount = requiredExact.size
    val totalTiles = ansCount + distractors.size

    // Minimal balanced grid with independence number ceil(rows/2) * ceil(cols/2) >= ansCount
    val (rows, cols) = when {
      ansCount <= 4 && totalTiles <= 9 -> 3 to 3
      ansCount <= 6 && totalTiles <= 15 -> 3 to 5
      ansCount <= 9 && totalTiles <= 25 -> 5 to 5
      else -> {
        var r = 3
        var c = 5
        while (((r + 1) / 2) * ((c + 1) / 2) < ansCount || r * c < totalTiles) {
          if (c < 5) c += 2 else if (r <= c) r += 2 else c += 2
        }
        r to c
      }
    }

    val rng = kotlin.random.Random(seed)
    val cellCount = rows * cols

    // Canonical lattice of even rows & even cols is ALWAYS a pairwise Chebyshev-distance >= 2 independent set!
    val evenLattice = buildList {
      for (r in 0 until rows step 2) {
        for (c in 0 until cols step 2) {
          add(r * cols + c)
        }
      }
    }.shuffled(rng)

    val chosenAnswerCells: List<Int> = evenLattice.take(ansCount)
    val usedSet = chosenAnswerCells.toMutableSet()

    val grid = arrayOfNulls<Char>(cellCount)
    val shuffledAnswer = requiredExact.shuffled(kotlin.random.Random(seed * 13 + 5))
    shuffledAnswer.forEachIndexed { idx, ch ->
      grid[chosenAnswerCells[idx]] = ch
    }

    val remainingCells = (0 until cellCount).filter { it !in usedSet }.shuffled(kotlin.random.Random(seed * 31 + 17))
    val shuffledDistractors = distractors.shuffled(kotlin.random.Random(seed * 41 + 11))
    shuffledDistractors.forEachIndexed { idx, ch ->
      grid[remainingCells[idx]] = ch
    }

    return LetterTrayLayout(cols = cols, rows = rows, cells = grid.toList())
  }

  /**
   * Backwards-compatible wrapper returning the compact non-null tile string from [buildNonAdjacentTrayLayout].
   */
  fun buildNonAdjacentTray(
    answer: String,
    rawLetters: String,
    seed: Int,
    cols: Int = 5
  ): String = buildNonAdjacentTrayLayout(answer, rawLetters, seed).lettersString

  /**
   * Verifies that [tray] contains a valid pairwise non-adjacent placement for [answer] in a [cols]-column grid.
   */
  fun hasNonAdjacentAnswerSequence(answer: String, tray: String, cols: Int = 5): Boolean {
    if (cols <= 0) return false
    val target = ArabicNormalizer.normalizedCompactLetters(answer)
    val normTray = ArabicNormalizer.normalizedCompactLetters(tray)
    if (target.isEmpty() || normTray.size < target.size) return false
    val chosen = IntArray(target.size) { -1 }
    val used = BooleanArray(normTray.size)

    fun dfs(step: Int): Boolean {
      if (step == target.size) return true
      val need = target[step]
      for (cell in normTray.indices) {
        if (used[cell] || normTray[cell] != need) continue
        if ((0 until step).any { prev -> !isChebyshevNonAdjacent(chosen[prev], cell, cols) }) continue
        chosen[step] = cell
        used[cell] = true
        if (dfs(step + 1)) return true
        used[cell] = false
        chosen[step] = -1
      }
      return false
    }
    return dfs(0)
  }

  /**
   * Returns an error message if the generated tray violates solvability or duplicate limits,
   * or null when valid.
   */
  fun validate(answer: String, tray: List<Char>): String? {
    val required = ArabicNormalizer.normalizedCompactLetters(answer)
    val requiredCounts = required.groupingBy { it }.eachCount()
    val trayCounts = tray.mapNotNull { ArabicNormalizer.normalize(it.toString()).singleOrNull() }
      .groupingBy { it }.eachCount()
    for ((ch, need) in requiredCounts) {
      val have = trayCounts[ch] ?: 0
      if (have < need) return "Missing letter '$ch': need $need, have $have"
    }
    for ((ch, have) in trayCounts) {
      val maxAllowed = (requiredCounts[ch] ?: 0) + 1
      if (have > maxAllowed) return "Duplicate letter '$ch': have $have, max $maxAllowed"
    }
    return null
  }
}

/**
 * Deterministic builders and solvability verifiers for campaign-embedded mechanics (`hunter` & `rain`).
 */
object CampaignMechanicBuilder {
  private const val GRID_SIZE = 4
  private const val CELL_COUNT = GRID_SIZE * GRID_SIZE
  private const val CLEAN_DISTRACTOR_ALPHABET = "ابتثجحخدذرزسشصضطظعغفقكلمنهوي"

  private val ADJACENT_NEIGHBORS: Array<List<Int>> = Array(CELL_COUNT) { idx ->
    val r = idx / GRID_SIZE
    val c = idx % GRID_SIZE
    buildList {
      for (dr in -1..1) {
        for (dc in -1..1) {
          if (dr == 0 && dc == 0) continue
          val nr = r + dr
          val nc = c + dc
          if (nr in 0 until GRID_SIZE && nc in 0 until GRID_SIZE) {
            add(nr * GRID_SIZE + nc)
          }
        }
      }
    }
  }

  /**
   * Builds a 4x4 (16-tile) Arabic letter grid where [answer]'s normalized letters are scattered
   * with pairwise Chebyshev distance >= 2 (neither orthogonally nor diagonally adjacent).
   * Remaining cells are filled strictly with distractors NOT in [answer] so no duplicate copy
   * can accidentally sit adjacent to an answer letter.
   */
  fun buildHunterGrid(answer: String, seed: Int): List<String> {
    val letters = ArabicNormalizer.normalizedCompactLetters(answer)
    require(letters.isNotEmpty() && letters.size <= CELL_COUNT) {
      "Answer '$answer' length (${letters.size}) cannot fit on 4x4 grid"
    }
    val rng = kotlin.random.Random(seed)
    val cellOrder = (0 until CELL_COUNT).shuffled(rng)
    val path = IntArray(letters.size) { -1 }

    // Try full pairwise non-adjacency first (guaranteed on 4x4 for all lengths <= 4 in campaign v4!)
    fun placePairwise(step: Int): Boolean {
      if (step == letters.size) return true
      for (cell in cellOrder) {
        val ok = (0 until step).all { prev ->
          LetterBankBuilder.isChebyshevNonAdjacent(path[prev], cell, GRID_SIZE)
        }
        if (!ok) continue
        path[step] = cell
        if (placePairwise(step + 1)) return true
        path[step] = -1
      }
      return false
    }

    // Fallback for any ad-hoc longer test word (>4 letters) using non-adjacent consecutive steps
    fun placeConsecutive(step: Int): Boolean {
      if (step == letters.size) return true
      for (cell in cellOrder) {
        val alreadyUsed = (0 until step).any { path[it] == cell }
        if (alreadyUsed) continue
        if (step > 0 && !LetterBankBuilder.isChebyshevNonAdjacent(path[step - 1], cell, GRID_SIZE)) continue
        path[step] = cell
        if (placeConsecutive(step + 1)) return true
        path[step] = -1
      }
      return false
    }

    val found = placePairwise(0) || placeConsecutive(0)
    check(found) { "Unable to place non-adjacent '${answer}' letters on 4x4 grid" }

    val grid = Array(CELL_COUNT) { "" }
    val usedAnswerLetters = letters.toSet()
    letters.forEachIndexed { idx, ch -> grid[path[idx]] = ch.toString() }

    val distractorPool = CLEAN_DISTRACTOR_ALPHABET
      .filter { it !in usedAnswerLetters }
      .ifEmpty { CLEAN_DISTRACTOR_ALPHABET }
      .toList()
      .shuffled(kotlin.random.Random(seed * 37 + 11))

    var dIdx = 0
    for (cell in 0 until CELL_COUNT) {
      if (grid[cell].isEmpty()) {
        grid[cell] = distractorPool[dIdx % distractorPool.size].toString()
        dIdx++
      }
    }
    return grid.toList()
  }

  /**
   * Finds a valid sequence of distinct cells on [grid] spelling [answer] in order
   * (non-adjacent scattered placement).
   */
  fun findNonAdjacentPath(answer: String, grid: List<String>): List<Int> {
    if (grid.size != CELL_COUNT) return emptyList()
    val target = ArabicNormalizer.normalizedCompactLetters(answer)
    if (target.isEmpty() || target.size > CELL_COUNT) return emptyList()
    val normGrid = grid.map { ArabicNormalizer.normalize(it).firstOrNull() ?: ' ' }
    val path = IntArray(target.size) { -1 }

    fun dfs(step: Int, requireAllPairs: Boolean): Boolean {
      if (step == target.size) return true
      val need = target[step]
      for (cell in 0 until CELL_COUNT) {
        if (normGrid[cell] != need) continue
        if ((0 until step).any { path[it] == cell }) continue
        val ok = if (requireAllPairs) {
          (0 until step).all { prev -> LetterBankBuilder.isChebyshevNonAdjacent(path[prev], cell, GRID_SIZE) }
        } else {
          step == 0 || LetterBankBuilder.isChebyshevNonAdjacent(path[step - 1], cell, GRID_SIZE)
        }
        if (!ok) continue
        path[step] = cell
        if (dfs(step + 1, requireAllPairs)) return true
        path[step] = -1
      }
      return false
    }

    if (target.size <= 4 && dfs(0, requireAllPairs = true)) return path.toList()
    if (dfs(0, requireAllPairs = false)) return path.toList()
    return emptyList()
  }

  /**
   * Verifies that [answer] can be spelled from distinct non-adjacent tiles on the 4x4 [grid]
   * (all pairs have Chebyshev distance >= 2 when length <= 4).
   */
  fun isHunterGridNonAdjacent(answer: String, grid: List<String>): Boolean {
    if (grid.size != CELL_COUNT) return false
    val target = ArabicNormalizer.normalizedCompactLetters(answer)
    if (target.isEmpty() || target.size > CELL_COUNT) return false
    val path = findNonAdjacentPath(answer, grid)
    if (path.size != target.size) return false
    if (target.size <= 4) {
      for (i in path.indices) {
        for (j in i + 1 until path.size) {
          if (!LetterBankBuilder.isChebyshevNonAdjacent(path[i], path[j], GRID_SIZE)) return false
        }
      }
    } else {
      for (i in 1 until path.size) {
        if (!LetterBankBuilder.isChebyshevNonAdjacent(path[i - 1], path[i], GRID_SIZE)) return false
      }
    }
    return true
  }

  /**
   * Verifies that [answer] is solvable on [grid] (supports both non-adjacent v4 hunter boards
   * and legacy 8-connected checks).
   */
  fun isConnectableOnGrid(answer: String, grid: List<String>): Boolean {
    if (isHunterGridNonAdjacent(answer, grid)) return true
    if (grid.size != CELL_COUNT) return false
    val target = ArabicNormalizer.normalizedCompactLetters(answer)
    if (target.isEmpty() || target.size > CELL_COUNT) return false
    val normGrid = grid.map { ArabicNormalizer.normalize(it).firstOrNull() ?: ' ' }
    val visited = BooleanArray(CELL_COUNT)

    fun dfs(step: Int, cell: Int): Boolean {
      if (normGrid[cell] != target[step]) return false
      if (step == target.lastIndex) return true
      visited[cell] = true
      for (neighbor in ADJACENT_NEIGHBORS[cell]) {
        if (!visited[neighbor] && dfs(step + 1, neighbor)) return true
      }
      visited[cell] = false
      return false
    }

    for (start in 0 until CELL_COUNT) {
      if (dfs(0, start)) return true
    }
    return false
  }

  fun isAdjacent(a: Int, b: Int): Boolean {
    if (a !in 0 until CELL_COUNT || b !in 0 until CELL_COUNT || a == b) return false
    val ar = a / GRID_SIZE
    val ac = a % GRID_SIZE
    val br = b / GRID_SIZE
    val bc = b % GRID_SIZE
    return kotlin.math.abs(ar - br) <= 1 && kotlin.math.abs(ac - bc) <= 1
  }

  /**
   * Builds [count] distinct word choices for a campaign `rain` level:
   * exact [answer] + (`count - 1`) unique distractors pulled from [distractorPool]
   * (all 403 `wrd-*` answers), excluding any normalized word in [forbiddenNormalized]
   * (such as the previous consecutive Rain level's board words).
   */
  fun buildRainOptions(
    answer: String,
    distractorPool: List<String>,
    seed: Int,
    count: Int = 6,
    forbiddenNormalized: Set<String> = emptySet()
  ): List<String> {
    val normAns = ArabicNormalizer.normalize(answer)
    val rng = kotlin.random.Random(seed)
    val seenNorm = mutableSetOf(normAns)
    val picked = mutableListOf(answer)
    val shuffledPool = distractorPool.shuffled(kotlin.random.Random(seed * 13 + 7))

    // First pass: strictly exclude forbiddenNormalized (previous consecutive Rain board)
    for (candidate in shuffledPool) {
      if (picked.size >= count) break
      val normCand = ArabicNormalizer.normalize(candidate)
      if (normCand.isNotEmpty() && normCand !in forbiddenNormalized && seenNorm.add(normCand)) {
        picked.add(candidate)
      }
    }
    // Safety fallback only if pool is tiny (e.g. unit test with 5 words)
    if (picked.size < count) {
      for (candidate in shuffledPool) {
        if (picked.size >= count) break
        val normCand = ArabicNormalizer.normalize(candidate)
        if (normCand.isNotEmpty() && seenNorm.add(normCand)) {
          picked.add(candidate)
        }
      }
    }
    return picked.shuffled(rng)
  }
}

object JoinLetterRules {
  /** Core Arabic non-joining letters (cut connection to the following letter). */
  val NON_JOINING_BASE: Set<Char> = setOf('ا', 'د', 'ذ', 'ر', 'ز', 'و')

  /** Extended forms including hamza-on-alif/waw and taa marbuta for rendering & physics. */
  val NON_JOINING_ALL: Set<Char> = setOf('ا', 'أ', 'إ', 'آ', 'د', 'ذ', 'ر', 'ز', 'و', 'ؤ', 'ة')

  fun isNonJoining(ch: Char): Boolean = ch in NON_JOINING_ALL

  /**
   * Splits an Arabic word into connected graphic segments based on right-to-left
   * join/non-join rules. Whenever a non-joining letter (`ا د ذ ر ز و`) appears,
   * the current segment terminates after it and a fresh segment begins next.
   */
  fun splitIntoJoinedSegments(word: String): List<String> {
    val clean = ArabicNormalizer.stripDiacritics(word).filter { !it.isWhitespace() }
    if (clean.isEmpty()) return emptyList()

    val segments = mutableListOf<String>()
    val current = StringBuilder()
    for (ch in clean) {
      current.append(ch)
      if (isNonJoining(ch)) {
        segments.add(current.toString())
        current.clear()
      }
    }
    if (current.isNotEmpty()) {
      segments.add(current.toString())
    }
    return segments
  }
}

data class FallingPhraseItem(
  val text: String,
  val isValid: Boolean,
  val labelHint: String,
  val register: String = "فصحى",
  val tier: Int = 1,
  val templateKey: String = ""
)

data class RootFamily(
  val root: String,
  val letters: List<String>,
  val derivedWords: List<String>,
  val decoys: List<String>
)

data class CollapseTarget(
  val word: String,
  val nonJoinCount: Int,
  val note: String
)

data class TashkeelChallenge(
  val baseWord: String,
  val promptMeaning: String,
  val vocalizedAnswer: String,
  val harakatName: String,
  val decoyVocalized: String,
  val decoyName: String,
  val sentence: String = ""
)

data class TrainCarPrompt(
  val phrase: String,
  val register: String, // "عامية" or "فصحى"
  val isIntruder: Boolean = false
)

data class AntonymStonePair(
  val wordA: String,
  val wordB: String,
  val rootHint: String
)

data class RootGridPuzzle(
  val id: Int,
  val titleAr: String,
  val gridLetters: List<String>, // 16 letters (4x4 grid)
  val targetRoots: Map<String, String> // normalized 3-letter root -> meaning/example e.g. "كتب" -> "ك-ت-ب (مكتوب)"
)

data class ArcadeLibraryData(
  val proverbRain: List<FallingPhraseItem>,
  val rootFamilies: List<RootFamily>,
  val collapseTargets: List<CollapseTarget>,
  val tashkeelChallenges: List<TashkeelChallenge>,
  val trainCars: List<TrainCarPrompt>,
  val antonymPairs: List<AntonymStonePair>,
  val collapseLetters: List<Char> = ArabicArcadeBanks.COLLAPSE_LETTERS
)

/**
 * Fallback offline Arabic banks mirroring the single-source-of-truth v3 JSON `arcade_library`,
 * plus curated contextual sentences for قافلة التشكيل and 4x4 Arabic root grids for صائد الجذور.
 */
object ArabicArcadeBanks {
  val COLLAPSE_LETTERS: List<Char> = listOf('ا', 'ب', 'ت', 'د', 'ر', 'س', 'ع', 'ك', 'ل', 'م', 'ن', 'و', 'ز', 'ذ')

  private val TASHKEEL_SENTENCES: Map<String, String> = mapOf(
    "عِلْم" to "يُرفع قدرُ الإنسان بفضل علم نافع يهدي الناس.",
    "عَلَم" to "رفرف علم الوطن عالياً فوق القمة الشامخة.",
    "كُتُب" to "تضم مكتبة الديوان مئات من كتب التراث والأدب.",
    "كَتَبَ" to "جلس الأديب في مجلسه و كتب قصيدةً بديعة.",
    "صَبْر" to "لا يُنال المراد إلا بجميل صبر وعزيمة صادقة.",
    "حُلْم" to "رأيت في منامي حلم فجرٍ مشرقٍ بالأمل.",
    "حِلْم" to "من شيم الحكماء اتساع الصدر بـ حلم ووقار.",
    "بِرّ" to "أوصت الشرائع السماوية بـ بر الوالدين والإحسان.",
    "بَرّ" to "سافرت القافلة في بر واسع وبحر هادئ.",
    "بُرّ" to "حصد الفلاحون سنابل بر ذهبية طيبة المحصول.",
    "سُلَّم" to "ارتقى البَنّاء درجات سلم عالٍ ليصل إلى السطح.",
    "سِلْم" to "تعيش القرية في أمن و سلم وطمأنينة دائمة.",
    "شِعْر" to "ألقى الشاعر أبيات شعر فصيحة في مجلس الديوان.",
    "جِدّ" to "لا يتحقق النجاح الكبير إلا بـ جد واجتهاد.",
    "مَلِك" to "حكم العدل في مملكةٍ يقودها ملك حكيم.",
    "مُلْك" to "لا يدوم ملك بغير عدلٍ ورعايةٍ للرعية."
  )

  fun defaultSentenceFor(baseWord: String, vocalizedAnswer: String, promptMeaning: String): String =
    TASHKEEL_SENTENCES[vocalizedAnswer] ?: "اختر ضبط «$baseWord» بمعنى ($promptMeaning) في هذه الجملة."

  val ROOT_GRID_PUZZLES: List<RootGridPuzzle> = listOf(
    RootGridPuzzle(
      id = 1,
      titleAr = "ديوان العلم والبيان",
      gridLetters = listOf(
        "ك", "ت", "ب", "م",
        "ع", "ل", "م", "ح",
        "ق", "ر", "ا", "ك",
        "ص", "د", "ق", "م"
      ),
      targetRoots = linkedMapOf(
        "كتب" to "ك-ت-ب (مكتوب)",
        "علم" to "ع-ل-م (معلم)",
        "قرا" to "ق-ر-أ (قراءة)",
        "صدق" to "ص-د-ق (صادق)",
        "حكم" to "ح-ك-م (حكمة)"
      )
    ),
    RootGridPuzzle(
      id = 2,
      titleAr = "واحة الصبر والأمل",
      gridLetters = listOf(
        "ص", "ب", "ر", "ج",
        "ا", "م", "ل", "و",
        "ن", "ج", "ح", "د",
        "ف", "ر", "ح", "ع"
      ),
      targetRoots = linkedMapOf(
        "صبر" to "ص-ب-ر (صبور)",
        "امل" to "أ-م-ل (مأمول)",
        "نجح" to "ن-ج-ح (ناجح)",
        "فرح" to "ف-ر-ح (فرحان)",
        "وعد" to "و-ع-د (موعد)"
      )
    ),
    RootGridPuzzle(
      id = 3,
      titleAr = "مجلس الفكر والعمل",
      gridLetters = listOf(
        "ف", "ك", "ر", "س",
        "ع", "م", "ل", "م",
        "ش", "ه", "د", "ع",
        "ب", "د", "ا", "ن"
      ),
      targetRoots = linkedMapOf(
        "فكر" to "ف-ك-ر (تفكير)",
        "عمل" to "ع-م-ل (معمل)",
        "شهد" to "ش-ه-د (مشهد)",
        "سمع" to "س-م-ع (سامع)",
        "بدا" to "ب-د-أ (مبدأ)"
      )
    ),
    RootGridPuzzle(
      id = 4,
      titleAr = "بستان الخير والنور",
      gridLetters = listOf(
        "خ", "ي", "ر", "ن",
        "ن", "و", "ر", "ش",
        "ز", "ر", "ع", "ك",
        "ح", "ف", "ظ", "ر"
      ),
      targetRoots = linkedMapOf(
        "خير" to "خ-ي-ر (مختار)",
        "نور" to "ن-و-ر (منير)",
        "زرع" to "ز-ر-ع (مزرعة)",
        "حفظ" to "ح-ف-ظ (حافظ)",
        "شكر" to "ش-ك-ر (شاكر)"
      )
    )
  )

  val PROVERB_RAIN_ITEMS = listOf(
    FallingPhraseItem("الصبر مفتاح الفرج", true, "مثل صحيح"),
    FallingPhraseItem("الجار قبل الدار", true, "مثل صحيح"),
    FallingPhraseItem("لساني حصاني", true, "مثل صحيح"),
    FallingPhraseItem("الظلم مفتاح الفرج", false, "فخ العكس"),
    FallingPhraseItem("الجهل نور العقول", false, "فخ العكس"),
    FallingPhraseItem("عُقاب العسل", false, "فخ الجناس")
  )

  val ROOT_FAMILIES = listOf(
    RootFamily("ك-ت-ب", listOf("ك", "ت", "ب"), listOf("كاتب", "مكتب", "كتاب", "مكتبة"), listOf("لاعب", "مسجد", "قمر")),
    RootFamily("ع-ل-م", listOf("ع", "ل", "م"), listOf("عالم", "معلم", "علوم", "تعليم"), listOf("كاتب", "بحر", "صقر"))
  )

  val COLLAPSE_TARGETS = listOf(
    CollapseTarget("دار", 3, "كل حروفها قطع: د - ا - ر"),
    CollapseTarget("كتب", 0, "كل حروفها وصل متصلة")
  )

  val TASHKEEL_CHALLENGES: List<TashkeelChallenge> = listOf(
    TashkeelChallenge("علم", "المعرفة والفهم", "عِلْم", "كسرة", "عَلَم", "فتحة", "يُرفع قَدْر الإنسان بفضل عِلْم نافع يهدي الناس."),
    TashkeelChallenge("كتب", "المؤلفات والمجلدات", "كُتُب", "ضمتان", "كَتَبَ", "فتحتان", "تضم المكتبة مئات من كُتُب التراث والأدب."),
    TashkeelChallenge("جدّ", "الأب الكبير", "جَدّ", "فتحة", "جِدّ", "كسرة", "جلس جَدّي في الحديقة يحكي لنا حكايات قديمة."),
    TashkeelChallenge("قدر", "المنزلة والمكانة", "قَدْر", "فتحة", "قِدْر", "كسرة", "له قَدْر كبير عند الناس لصدقه وأمانته."),
    TashkeelChallenge("جمل", "الحيوان المعروف", "جَمَل", "فتحتان", "جُمَل", "ضمتان", "سار الجَمَل في الصحراء يحمل الأمتعة."),
    TashkeelChallenge("حبّ", "المحبة", "حُبّ", "ضمة", "حَبّ", "فتحة", "في قلبه حُبّ للعلم والعمل."),
    TashkeelChallenge("سبع", "العدد بعد الستة", "سَبْع", "فتحة", "سُبْع", "ضمة", "في الأسبوع سَبْع أيام."),
    TashkeelChallenge("ثمن", "السعر", "ثَمَن", "فتحتان", "ثُمْن", "ضمة", "دفعت ثَمَن الكتاب من مصروفي."),
    TashkeelChallenge("ربع", "الجزء من أربعة", "رُبْع", "ضمة", "رَبْع", "فتحة", "أخذت رُبْع الكعكة بعد الغداء."),
    TashkeelChallenge("ملك", "الحاكم", "مَلِك", "كسرة اللام", "مَلَك", "فتحة اللام", "كان مَلِك عادلاً يحب شعبه."),
    TashkeelChallenge("حلم", "الرؤيا في النوم", "حُلْم", "ضمة", "حِلْم", "كسرة", "رأيت في نومي حُلْم جميل."),
    TashkeelChallenge("رجل", "الرجل البالغ", "رَجُل", "ضمة الجيم", "رِجْل", "كسرة الجيم", "وقف رَجُل كريم يساعد الناس."),
    TashkeelChallenge("سنّ", "السن في الفم", "سِنّ", "كسرة", "سَنّ", "فتحة", "سقطت سِنّ الطفل اللبنية."),
    TashkeelChallenge("دين", "الإيمان والأخلاق", "دِين", "كسرة", "دَيْن", "فتحة", "هذا دِين قويم يدعو إلى الخير."),
    TashkeelChallenge("عرق", "جذر الشجرة", "عِرْق", "كسرة", "عَرَق", "فتحتان", "يمتد عِرْق الشجرة في الأرض."),
    TashkeelChallenge("نفس", "النسمة", "نَفَس", "فتحتان", "نَفْس", "فتحة", "أخذ الطفل نَفَس عميق بعد الجري."),
    TashkeelChallenge("شعر", "أحسّ", "شَعَر", "فتحتان", "شَعْر", "فتحة", "شَعَر بالبرد فلبس معطفه."),
    TashkeelChallenge("حجر", "الصخر", "حَجَر", "فتحتان", "حَجْر", "فتحة", "رمى حَجَر صغير في الماء."),
    TashkeelChallenge("كرم", "الجود والسخاء", "كَرَم", "فتحتان", "كَرْم", "فتحة", "عُرف عن جدي كَرَم مع الضيوف."),
    TashkeelChallenge("حدّ", "الحد الفاصل", "حَدّ", "فتحة", "حِدّ", "كسرة", "رسمت حَدّ الملعب بخط أبيض."),
    TashkeelChallenge("فتح", "النصر والظفر", "فَتْح", "فتحة", "فَتَح", "فتحتان", "كان فَتْح البلاد حدثاً كبيراً."),
    TashkeelChallenge("كسر", "الشق في العظم", "كَسْر", "فتحة", "كَسَر", "فتحتان", "جبر الطبيب كَسْر الذراع."),
    TashkeelChallenge("نصر", "الانتصار", "نَصْر", "فتحة", "نَصَر", "فتحتان", "تحقق نَصْر على الأعداء بعد صبر."),
    TashkeelChallenge("ظلم", "الاعتداء على الحق", "ظُلْم", "ضمة", "ظَلَم", "فتحتان", "ظُلْم الإنسان لأخيه يخرّب المجتمع."),
    TashkeelChallenge("عدد", "الرقم والمقدار", "عَدَد", "فتحتان", "عَدّ", "فتحة", "في الصف عَدَد كبير من الطلاب.")
  )

  val TRAIN_CARS = listOf(
    TrainCarPrompt("امشي على جنب الحيط يحتار عدوك فيك", "عامية"),
    TrainCarPrompt("الصبر مفتاح الفرج", "فصحى"),
    TrainCarPrompt("يا خبر بفلوس بكره ببلاش", "عامية", isIntruder = true)
  )

  val ANTONYM_PAIRS = listOf(
    AntonymStonePair("النور", "الظلام", "ن-و-ر / ظ-ل-م"),
    AntonymStonePair("القوة", "الضعف", "ق-و-ي / ض-ع-ف"),
    AntonymStonePair("الصدق", "الكذب", "ص-د-ق / ك-ذ-ب")
  )

  val DEFAULT_LIBRARY = ArcadeLibraryData(
    proverbRain = PROVERB_RAIN_ITEMS,
    rootFamilies = ROOT_FAMILIES,
    collapseTargets = COLLAPSE_TARGETS,
    tashkeelChallenges = TASHKEEL_CHALLENGES,
    trainCars = TRAIN_CARS,
    antonymPairs = ANTONYM_PAIRS,
    collapseLetters = COLLAPSE_LETTERS
  )
}
