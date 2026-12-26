package com.egyphs.labeeb.data.model

import com.egyphs.labeeb.data.arabic.FallingPhraseItem
import kotlin.random.Random

object RainArenaDefaults {
  const val MIN_WORDS_IN_AIR = 4
  const val MAX_WORDS_IN_AIR = 6
  const val MIN_VISIBLE_WORDS = 6
  const val FAST_SPAWN_INTERVAL_MS = 140L
  const val ARCADE_ROUND_SECONDS = 100
  const val CAMPAIGN_ROUND_SECONDS = 90
  const val WRONG_REVEAL_HOLD_MS = 1_500L
  const val CORRECT_REVEAL_HOLD_MS = 550L
}

data class RainLanePosition(
  val lane: Int,
  val yNorm: Float
)

/**
 * Computes minimum vertical normalized spacing between two cards in the same lane
 * from real measured pixel bounds so cards never touch or cover one another.
 */
fun computeMinRainLaneGapNorm(
  cardHeightPx: Float,
  minVerticalGapPx: Float,
  maxFallY: Float
): Float {
  val safeFall = maxFallY.coerceAtLeast(1f)
  return ((cardHeightPx + minVerticalGapPx) / safeFall).coerceIn(0.22f, 0.45f)
}

/**
 * Produces up to 6 staggered starting positions across the 3 lanes so the board
 * immediately begins filled with 4–6 non-overlapping words in the air.
 */
fun buildInitialRainSeeds(
  minLaneGapNorm: Float,
  desiredCount: Int = RainArenaDefaults.MIN_VISIBLE_WORDS
): List<RainLanePosition> {
  val lane0Bottom = (0.04f + minLaneGapNorm + 0.08f).coerceAtMost(0.84f)
  val lane2Bottom = (0.09f + minLaneGapNorm + 0.11f).coerceAtMost(0.86f)
  val lane1Bottom = (0.16f + minLaneGapNorm + 0.10f).coerceAtMost(0.88f)
  val candidates = listOf(
    RainLanePosition(0, 0.04f),
    RainLanePosition(1, 0.16f),
    RainLanePosition(2, 0.09f),
    RainLanePosition(0, lane0Bottom),
    RainLanePosition(2, lane2Bottom),
    RainLanePosition(1, lane1Bottom)
  )
  val accepted = mutableListOf<RainLanePosition>()
  for (candidate in candidates) {
    if (accepted.size >= desiredCount.coerceIn(RainArenaDefaults.MIN_WORDS_IN_AIR, RainArenaDefaults.MAX_WORDS_IN_AIR)) {
      break
    }
    val clashes = accepted.any {
      it.lane == candidate.lane && kotlin.math.abs(it.yNorm - candidate.yNorm) < minLaneGapNorm
    }
    if (!clashes) accepted.add(candidate)
  }
  return accepted
}

/**
 * Enforces vertical spacing within each lane (bottom-to-top) so cards never overlap,
 * returning updated indices mapped by item key.
 */
fun <T> enforceRainLaneSeparation(
  items: List<T>,
  minLaneGapNorm: Float,
  laneOf: (T) -> Int,
  yNormOf: (T) -> Float,
  copyWithY: (T, Float) -> T
): List<T> {
  if (items.size <= 1) return items
  val result = mutableListOf<T>()
  for (lane in 0..2) {
    val laneItems = items.filter { laneOf(it) == lane }.sortedByDescending(yNormOf)
    var nextMaxAllowedY = 1f
    for (item in laneItems) {
      val y = yNormOf(item).coerceAtMost(nextMaxAllowedY)
      if (y >= 0f) {
        result.add(copyWithY(item, y))
        nextMaxAllowedY = y - minLaneGapNorm
      }
    }
  }
  return result
}

/**
 * Picks a free lane (0..2) whose top region is clear of any card below [minLaneGapNorm],
 * preferring the least populated lane for even visual distribution.
 */
fun <T> pickFreeRainLane(
  items: List<T>,
  minLaneGapNorm: Float,
  laneOf: (T) -> Int,
  yNormOf: (T) -> Float,
  rng: Random = Random.Default
): Int? {
  val free = (0..2).filter { lane ->
    items.none { laneOf(it) == lane && yNormOf(it) < minLaneGapNorm }
  }
  if (free.isEmpty()) return null
  val minCount = free.minOf { lane -> items.count { laneOf(it) == lane } }
  val leastLoaded = free.filter { lane -> items.count { laneOf(it) == lane } == minCount }
  return leastLoaded[rng.nextInt(leastLoaded.size)]
}

/**
 * Picks the next candidate (cycling from [startCursor]) whose normalized word is NOT
 * currently present in [currentDrops] (including falling AND pinned wrong/correct cards).
 * Returns `(chosenItem, nextCursor)` or `null` if every candidate is already in the air.
 */
fun <C, D> pickUniqueRainWord(
  candidates: List<C>,
  currentDrops: List<D>,
  dropWordOf: (D) -> String,
  candidateWordOf: (C) -> String,
  normalize: (String) -> String,
  startCursor: Int
): Pair<C, Int>? {
  if (candidates.isEmpty()) return null
  val activeNormalized = currentDrops.map { normalize(dropWordOf(it)) }.toSet()
  val size = candidates.size
  val safeStart = ((startCursor % size) + size) % size
  for (offset in 0 until size) {
    val idx = (safeStart + offset) % size
    val candidate = candidates[idx]
    val norm = normalize(candidateWordOf(candidate))
    if (norm !in activeNormalized) {
      return candidate to ((idx + 1) % size)
    }
  }
  return null
}

/**
 * Extracts the proverb template sentence (with `______`) from a `library_v3.json` prompt
 * such as `أكمل المثل: «______ قبل الدار»`.
 */
fun extractProverbTemplate(prompt: String): String {
  val open = prompt.indexOf('«')
  val close = prompt.indexOf('»', startIndex = open + 1)
  if (open >= 0 && close > open) {
    val inside = prompt.substring(open + 1, close).trim()
    if (inside.contains("______")) return inside
  }
  return prompt
    .removePrefix("أكمل المثل:")
    .removePrefix("أكمل المثل")
    .trim()
    .trim('«', '»', ' ')
}

/**
 * Builds Arcade Proverb Rain items from `library_v3.json` `complete_proverb` `(prompt, answer)` pairs:
 *  - One valid item per proverb (`isValid = true`, `register = "فصحى"`).
 *  - One distractor per proverb using another proverb's answer (`isValid = false`, `register = "فصحى"`),
 *    strictly verified NOT to match any valid proverb after normalization and with zero duplicates.
 */
fun buildProverbRainFromLibrary(
  entries: List<Pair<String, String>>,
  normalize: (String) -> String
): List<FallingPhraseItem> {
  data class Prepared(val template: String, val templateKey: String, val answer: String, val answerNorm: String, val validText: String, val validNorm: String)

  val prepared = mutableListOf<Prepared>()
  val validNormSet = mutableSetOf<String>()
  for ((prompt, rawAnswer) in entries) {
    val answer = rawAnswer.trim()
    val template = extractProverbTemplate(prompt)
    if (answer.isBlank() || !template.contains("______")) continue
    val validText = template.replace("______", answer).trim()
    val validNorm = normalize(validText)
    if (validNorm.isBlank() || !validNormSet.add(validNorm)) continue
    prepared.add(
      Prepared(
        template = template,
        templateKey = normalize(template),
        answer = answer,
        answerNorm = normalize(answer),
        validText = validText,
        validNorm = validNorm
      )
    )
  }
  if (prepared.isEmpty()) return emptyList()

  val result = mutableListOf<FallingPhraseItem>()
  val usedNorms = mutableSetOf<String>()

  for (p in prepared) {
    usedNorms.add(p.validNorm)
    result.add(
      FallingPhraseItem(
        text = p.validText,
        isValid = true,
        labelHint = "مثل صحيح",
        register = "فصحى",
        tier = 1,
        templateKey = p.templateKey
      )
    )
  }

  val n = prepared.size
  for (i in 0 until n) {
    val p = prepared[i]
    val startIdx = (i * 7 + 13) % n
    for (offset in 0 until n) {
      val other = prepared[(startIdx + offset) % n]
      if (other.answerNorm == p.answerNorm) continue
      val wrongText = p.template.replace("______", other.answer).trim()
      val wrongNorm = normalize(wrongText)
      if (wrongNorm.isBlank() || wrongNorm in validNormSet || wrongNorm in usedNorms) continue
      usedNorms.add(wrongNorm)
      result.add(
        FallingPhraseItem(
          text = wrongText,
          isValid = false,
          labelHint = "مثل محرّف",
          register = "فصحى",
          tier = 1,
          templateKey = p.templateKey
        )
      )
      break
    }
  }
  return result
}

/**
 * Deduplicates by normalized text, shuffles with [rng], and orders greedily so
 * no two consecutive items share the same non-empty `templateKey`.
 */
fun buildNonRepeatingProverbRainRound(
  items: List<FallingPhraseItem>,
  normalize: (String) -> String,
  rng: Random = Random.Default
): List<FallingPhraseItem> {
  val seenNorms = mutableSetOf<String>()
  val unique = items.filter { seenNorms.add(normalize(it.text)) }
  if (unique.size <= 1) return unique

  val shuffled = unique.shuffled(rng).toMutableList()
  val remainingByTemplate = mutableMapOf<String, Int>()
  shuffled.forEach { item ->
    if (item.templateKey.isNotEmpty()) {
      remainingByTemplate[item.templateKey] = (remainingByTemplate[item.templateKey] ?: 0) + 1
    }
  }

  val ordered = mutableListOf<FallingPhraseItem>()
  var prevTemplate = ""
  while (shuffled.isNotEmpty()) {
    var bestIdx = -1
    var bestCount = -1
    for (idx in shuffled.indices) {
      val key = shuffled[idx].templateKey
      if (key.isNotEmpty() && key == prevTemplate) continue
      val count = if (key.isEmpty()) 0 else (remainingByTemplate[key] ?: 0)
      if (count > bestCount) {
        bestCount = count
        bestIdx = idx
      }
    }
    if (bestIdx < 0) bestIdx = 0
    val chosen = shuffled.removeAt(bestIdx)
    if (chosen.templateKey.isNotEmpty()) {
      remainingByTemplate[chosen.templateKey] = ((remainingByTemplate[chosen.templateKey] ?: 1) - 1).coerceAtLeast(0)
    }
    prevTemplate = chosen.templateKey
    ordered.add(chosen)
  }
  return ordered
}
