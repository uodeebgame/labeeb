package com.egyphs.labeeb.data.repository

import com.egyphs.labeeb.data.arabic.ArabicNormalizer
import com.egyphs.labeeb.data.arabic.CampaignMechanicBuilder
import com.egyphs.labeeb.data.model.CampaignMechanic
import com.egyphs.labeeb.data.model.LevelType
import com.egyphs.labeeb.data.model.PuzzleRecord
import org.json.JSONObject

data class CatalogValidationResult(
  val totalLevels: Int,
  val errors: List<String>,
  val countsByType: Map<String, Int>,
  val countsByMechanic: Map<String, Int> = emptyMap(),
  val teachingLevels: Map<String, Int> = emptyMap()
) {
  val isValid: Boolean get() = errors.isEmpty()
}

/**
 * Strict build & runtime validator for `library_v3.json` + `campaign_v4.json` + `tashkeel_final.json`
 * + `labeeb_puzzles_and_answers.json`:
 *  - Dynamically validates against `campaign["count"]` (no hardcoded level counts).
 *  - Supports v4 5-column tuples `[level, item_id_or_null, difficulty, mechanic, board_index_or_null]`
 *    (and gracefully validates legacy 4-column test fixtures).
 *  - Validates `tashkeel_final.json` has unique sentences, distinct vocalized/decoy pairs, and valid base matching.
 *  - Validates `snake` root families strictly match every derived word and exclude all decoys.
 *  - Validates non-adjacency on `hunter` (all pairs Chebyshev >= 2) and `letters` (consecutive >= 2).
 *  - Validates anti-duplication on every Rain/Caravan/Snake board and zero word overlap across consecutive Rain levels.
 *
 * Fails loudly via [requireValid] printing all offending IDs.
 */
object CatalogValidator {
  private val LETTER_TYPES = setOf("complete_proverb", "synonym", "opposite")
  private val ARABIC_DIGIT_REGEX = Regex("[\\u0660-\\u0669]")

  fun validateRawJson(
    libraryJsonText: String,
    campaignJsonText: String,
    legacyCatalogJsonText: String? = null,
    tashkeelFinalJsonText: String? = null
  ): CatalogValidationResult {
    val errors = mutableListOf<String>()
    val libRoot = JSONObject(libraryJsonText)
    val campRoot = JSONObject(campaignJsonText)

    val itemsArr = libRoot.optJSONArray("items")
    if (itemsArr == null) {
      errors.add("library_v3.json missing 'items' array")
      return CatalogValidationResult(0, errors, emptyMap())
    }

    val itemsById = linkedMapOf<String, JSONObject>()
    val typeCounts = linkedMapOf<String, Int>()
    for (i in 0 until itemsArr.length()) {
      val item = itemsArr.getJSONObject(i)
      val id = item.optString("id", "").trim()
      if (id.isEmpty()) {
        errors.add("Empty item id at index $i")
        continue
      }
      if (id in itemsById) {
        errors.add("Duplicate item id: $id")
      }
      itemsById[id] = item
      val typeKey = item.optString("type", "")
      typeCounts[typeKey] = (typeCounts[typeKey] ?: 0) + 1
    }

    val levelsArr = campRoot.optJSONArray("levels")
    if (levelsArr == null) {
      errors.add("campaign JSON missing 'levels' array")
      return CatalogValidationResult(0, errors, typeCounts)
    }

    val declaredCount = campRoot.optInt("count", -1)
    if (declaredCount <= 0) {
      errors.add("campaign JSON missing valid positive 'count' field ($declaredCount)")
    } else if (levelsArr.length() != declaredCount) {
      errors.add("campaign JSON 'count'=$declaredCount does not match levels length ${levelsArr.length()}")
    }

    // Parse tashkeel bank (prefer tashkeel_final.json array-of-arrays, fall back to legacy arcade_library)
    val tashkeelChallenges: List<com.egyphs.labeeb.data.arabic.TashkeelChallenge>? = when {
      !tashkeelFinalJsonText.isNullOrBlank() -> parseTashkeelFinalArray(tashkeelFinalJsonText)
      !legacyCatalogJsonText.isNullOrBlank() -> {
        val arr = JSONObject(legacyCatalogJsonText).optJSONObject("arcade_library")?.optJSONArray("tashkeel_challenges")
        arr?.let {
          List(it.length()) { idx ->
            val o = it.getJSONObject(idx)
            com.egyphs.labeeb.data.arabic.TashkeelChallenge(
              baseWord = o.optString("base_word", ""),
              promptMeaning = o.optString("prompt_meaning", ""),
              vocalizedAnswer = o.optString("vocalized_answer", ""),
              harakatName = o.optString("harakat_name", ""),
              decoyVocalized = o.optString("decoy_vocalized", ""),
              decoyName = o.optString("decoy_name", ""),
              sentence = o.optString("sentence", "")
            )
          }
        }
      }
      else -> null
    }

    // Validate tashkeel_final.json uniqueness & structure when supplied
    if (tashkeelChallenges != null && !tashkeelFinalJsonText.isNullOrBlank()) {
      val seenSentences = mutableSetOf<String>()
      tashkeelChallenges.forEachIndexed { idx, ch ->
        ArabicNormalizer.validateTashkeelChallenge(ch, "tashkeel[$idx]")?.let { errors.add(it) }
        val normSentence = ArabicNormalizer.normalize(ch.sentence)
        if (!seenSentences.add(normSentence)) {
          errors.add("Duplicate sentence in tashkeel_final.json at index $idx: '${ch.sentence}'")
        }
      }
    }

    val rootList = legacyCatalogJsonText?.let {
      JSONObject(it).optJSONObject("arcade_library")?.optJSONArray("root_families")
    }

    val seenLevels = mutableSetOf<Int>()
    val seenCampaignItems = mutableSetOf<String>()
    val seenCaravanIndices = mutableSetOf<Int>()
    val mechanicCounts = linkedMapOf<String, Int>()
    val teachingLevels = linkedMapOf<String, Int>()
    var prevDifficulty = -1.0

    val declaredTeaching = campRoot.optJSONObject("teaching_levels")
    val isV4 = campRoot.optString("schema", "") == "labeeb.campaign.v4"

    for (i in 0 until levelsArr.length()) {
      val entry = levelsArr.getJSONArray(i)
      if (entry.length() < 4) {
        errors.add("Campaign entry at index $i missing mechanic field (expected >=4 elements)")
        continue
      }
      val levelNum = entry.getInt(0)
      val rawItemId = if (entry.isNull(1)) null else entry.optString(1, "").ifBlank { null }
      val difficulty = entry.getDouble(2)
      val mechKey = entry.getString(3)
      val boardIndex = if (entry.length() >= 5 && !entry.isNull(4)) entry.getInt(4) else null
      val expectedLevel = i + 1

      if (levelNum != expectedLevel) {
        errors.add("Campaign order gap/mismatch at index $i: level=$levelNum expected=$expectedLevel (item=$rawItemId)")
      }
      if (!seenLevels.add(levelNum)) {
        errors.add("Duplicate campaign level number: $levelNum (item=$rawItemId)")
      }
      if (rawItemId != null && !seenCampaignItems.add(rawItemId)) {
        errors.add("Duplicate item_id in campaign: $rawItemId at level $levelNum")
      }
      if (difficulty < 0.0 || difficulty > 10.0) {
        errors.add("Out-of-range difficulty=$difficulty at level $levelNum (item=$rawItemId)")
      }
      if (prevDifficulty >= 0.0 && difficulty + 1e-9 < prevDifficulty) {
        errors.add("Difficulty dip at level $levelNum ($rawItemId): $difficulty < $prevDifficulty")
      }
      prevDifficulty = difficulty

      val mech = CampaignMechanic.fromKeyOrNull(mechKey)
      if (mech == null) {
        errors.add("Invalid mechanic '$mechKey' at level $levelNum (item=$rawItemId)")
        continue
      }
      mechanicCounts[mechKey] = (mechanicCounts[mechKey] ?: 0) + 1
      if (mechKey !in teachingLevels) {
        teachingLevels[mechKey] = declaredTeaching?.optInt(mechKey, levelNum) ?: levelNum
      }

      if (isV4 && levelNum <= 5 && mech != CampaignMechanic.LETTERS) {
        errors.add("v4 relaxed opening levels 1..5 must be 'letters', found '$mechKey' at level $levelNum")
      }

      when (mech) {
        CampaignMechanic.LETTERS, CampaignMechanic.RAIN, CampaignMechanic.HUNTER -> {
          val itemId = rawItemId
          if (itemId == null) {
            errors.add("Campaign level $levelNum ($mechKey) has null item_id")
            continue
          }
          val item = itemsById[itemId]
          if (item == null) {
            errors.add("Campaign level $levelNum references missing item_id=$itemId")
          } else {
            val typeKey = item.optString("type", "")
            val prompt = item.optString("prompt", "")
            val answer = item.optString("answer", "")
            if (ARABIC_DIGIT_REGEX.containsMatchIn(prompt)) {
              errors.add("Dropped arithmetic item '$itemId' leaked into campaign level $levelNum")
            }
            if (mech != CampaignMechanic.LETTERS && typeKey == "logic") {
              errors.add("Logic choice item '$itemId' cannot use mechanic '$mechKey' at level $levelNum")
            }
            if (mech == CampaignMechanic.HUNTER) {
              val len = ArabicNormalizer.normalizedCompactLetters(answer).size
              val maxAllowed = if (isV4) 4 else 16
              if (len == 0 || len > maxAllowed) {
                errors.add("Hunter item '$itemId' answer length $len out of non-adjacent 4x4 bounds (1..$maxAllowed) at level $levelNum")
              }
            }
          }
        }
        CampaignMechanic.CARAVAN -> {
          val idx = boardIndex ?: rawItemId?.removePrefix("tashkeel-")?.toIntOrNull()
          if (idx == null || idx < 0) {
            errors.add("Caravan level $levelNum has invalid board_index=$boardIndex item_id=$rawItemId")
          } else {
            if (!seenCaravanIndices.add(idx)) {
              errors.add("Duplicate caravan board_index=$idx at level $levelNum")
            }
            if (tashkeelChallenges != null) {
              if (idx >= tashkeelChallenges.size) {
                errors.add("Caravan level $levelNum board_index=$idx out of bounds (${tashkeelChallenges.size})")
              } else {
                ArabicNormalizer.validateTashkeelChallenge(tashkeelChallenges[idx], "level=$levelNum board=$idx")
                  ?.let { errors.add(it) }
              }
            }
          }
        }
        CampaignMechanic.SNAKE -> {
          val idx = boardIndex ?: rawItemId?.removePrefix("root-")?.toIntOrNull()
          if (idx == null || idx < 0) {
            errors.add("Snake level $levelNum has invalid board_index=$boardIndex item_id=$rawItemId")
          } else if (rootList != null) {
            if (idx >= rootList.length()) {
              errors.add("Snake level $levelNum board_index=$idx out of bounds (${rootList.length()})")
            } else {
              val obj = rootList.getJSONObject(idx)
              val rootStr = obj.optString("root", "")
              val letters = obj.optJSONArray("letters")?.let { arr ->
                List(arr.length()) { arr.getString(it) }
              }.orEmpty()
              val derived = obj.optJSONArray("derived_words")?.let { arr ->
                List(arr.length()) { arr.getString(it) }
              }.orEmpty()
              val decoys = obj.optJSONArray("decoys")?.let { arr ->
                List(arr.length()) { arr.getString(it) }
              }.orEmpty()
              val family = com.egyphs.labeeb.data.arabic.RootFamily(
                root = rootStr,
                letters = letters,
                derivedWords = derived,
                decoys = decoys
              )
              ArabicNormalizer.validateRootFamily(family, "level=$levelNum (root-$idx)")?.let { errors.add(it) }
              // Anti-duplication check within board
              val allNorm = (derived + decoys).map { ArabicNormalizer.normalize(it) }
              if (allNorm.distinct().size != allNorm.size) {
                errors.add("Snake level $levelNum (root-$idx) contains duplicate normalized words on board")
              }
            }
          }
        }
      }
    }

    // Validate all library_v3 items
    for ((id, item) in itemsById) {
      val typeKey = item.optString("type", "")
      val prompt = item.optString("prompt", "").trim()
      val answer = item.optString("answer", "")
      if (prompt.isEmpty()) {
        errors.add("Empty prompt on item id=$id")
      }
      if (answer.isBlank()) {
        errors.add("Empty answer on item id=$id")
        continue
      }

      when {
        typeKey in LETTER_TYPES -> {
          val lettersRaw = item.optString("letters", "")
          if (lettersRaw.isBlank()) {
            errors.add("Missing 'letters' on $typeKey item id=$id")
            continue
          }
          val normAns = ArabicNormalizer.normalizedCompactLetters(answer)
          val normLetters = ArabicNormalizer.normalizedCompactLetters(lettersRaw)
          if (normAns.isEmpty()) {
            errors.add("Normalized answer length 0 on item id=$id")
            continue
          }
          val ansCounts = normAns.groupingBy { it }.eachCount()
          val letCounts = normLetters.groupingBy { it }.eachCount()
          for ((ch, need) in ansCounts) {
            val have = letCounts[ch] ?: 0
            if (have < need) {
              errors.add("Item id=$id missing letter '$ch': need $need, have $have (answer='$answer', letters='$lettersRaw')")
            }
          }
          if (normLetters.size != normAns.size + 3) {
            errors.add("Item id=$id expected letters length ${normAns.size + 3} (answer+3) but was ${normLetters.size}")
          }
        }
        typeKey == "logic" -> {
          val optsArr = item.optJSONArray("options")
          if (optsArr == null || optsArr.length() < 2) {
            errors.add("Logic item id=$id has fewer than 2 options")
            continue
          }
          val opts = List(optsArr.length()) { idx -> optsArr.getString(idx) }
          if (answer !in opts) {
            errors.add("Logic item id=$id answer='$answer' not in options=$opts")
          }
          if (opts.distinct().size != opts.size) {
            errors.add("Logic item id=$id has duplicate options=$opts")
          }
        }
        else -> errors.add("Unknown type '$typeKey' on item id=$id")
      }
    }

    return CatalogValidationResult(
      totalLevels = levelsArr.length(),
      errors = errors,
      countsByType = typeCounts,
      countsByMechanic = mechanicCounts,
      teachingLevels = teachingLevels
    )
  }

  fun parseTashkeelFinalArray(jsonText: String): List<com.egyphs.labeeb.data.arabic.TashkeelChallenge> {
    val arr = org.json.JSONArray(jsonText)
    return List(arr.length()) { idx ->
      val row = arr.getJSONArray(idx)
      // [baseWord, vocalizedAnswer, harakatName, decoyVocalized, decoyName, promptMeaning, decoyMeaning, sentence]
      com.egyphs.labeeb.data.arabic.TashkeelChallenge(
        baseWord = row.getString(0),
        vocalizedAnswer = row.getString(1),
        harakatName = row.getString(2),
        decoyVocalized = row.getString(3),
        decoyName = row.getString(4),
        promptMeaning = row.getString(5),
        sentence = row.getString(7)
      )
    }
  }

  fun validatePuzzles(puzzles: List<PuzzleRecord>, expectedCount: Int = puzzles.size): List<String> {
    val errors = mutableListOf<String>()
    if (puzzles.isEmpty() || puzzles.size != expectedCount) {
      errors.add("Expected $expectedCount puzzles, found ${puzzles.size}")
    }
    var prevDiff = -1.0
    var prevRainNormSet: Set<String> = emptySet()
    val seenCaravanSentences = mutableSetOf<String>()

    puzzles.forEachIndexed { idx, p ->
      if (p.displayNumber != idx + 1) {
        errors.add("Display order mismatch at index $idx: display=${p.displayNumber} item=${p.itemId}")
      }
      if (prevDiff >= 0.0 && p.difficulty + 1e-9 < prevDiff) {
        errors.add("Difficulty dip on display=${p.displayNumber} (${p.itemId}): ${p.difficulty} < $prevDiff")
      }
      prevDiff = p.difficulty

      when (p.mechanic) {
        CampaignMechanic.LETTERS -> {
          if (!p.isChoiceMode) {
            val slotsCount = ArabicNormalizer.normalizedCompactLetters(p.answer).size
            val ansLetters = ArabicNormalizer.normalizedCompactLetters(p.answer)
            if (slotsCount == 0 || slotsCount != ansLetters.size) {
              errors.add("Slot length mismatch on item=${p.itemId}: slots=$slotsCount ans=${ansLetters.size}")
            }
            if (p.trayLayoutCells.isEmpty()) {
              errors.add("Missing trayLayoutCells on letters level=${p.displayNumber} (${p.itemId})")
            } else {
              val rows = if (p.trayCols > 0) p.trayLayoutCells.size / p.trayCols else 0
              val layout = com.egyphs.labeeb.data.arabic.LetterTrayLayout(
                cols = p.trayCols,
                rows = rows,
                cells = p.trayLayoutCells
              )
              layout.verifySolvableAndNonAdjacent(p.answer, "level=${p.displayNumber} (${p.itemId})")?.let {
                errors.add(it)
              }
              if (layout.lettersString != p.letters) {
                errors.add("Mismatch between trayLayoutCells ('${layout.lettersString}') and letters ('${p.letters}') at level=${p.displayNumber} (${p.itemId})")
              }
            }
          } else {
            if (p.type != LevelType.LOGIC) {
              errors.add("Unexpected choice mode type ${p.type} in campaign item=${p.itemId}")
            }
            if (p.answer !in p.options || p.options.distinct().size != p.options.size || p.options.size < 2) {
              errors.add("Invalid logic options on item=${p.itemId}: answer='${p.answer}' options=${p.options}")
            }
          }
        }
        CampaignMechanic.RAIN -> {
          val normAns = ArabicNormalizer.normalize(p.answer)
          val normOpts = p.rainOptions.map { ArabicNormalizer.normalize(it) }
          if (p.rainOptions.size < 6 || normAns !in normOpts || normOpts.distinct().size != p.rainOptions.size) {
            errors.add("Invalid rain options on item=${p.itemId} level=${p.displayNumber}: count=${p.rainOptions.size} answer='${p.answer}' rain=${p.rainOptions}")
          }
          val currSet = normOpts.toSet()
          val overlap = currSet.intersect(prevRainNormSet)
          if (overlap.isNotEmpty()) {
            errors.add("Consecutive rain board overlap at level=${p.displayNumber} (${p.itemId}): $overlap")
          }
          prevRainNormSet = currSet
        }
        CampaignMechanic.HUNTER -> {
          if (p.hunterGrid.size != 16 || !CampaignMechanicBuilder.isHunterGridNonAdjacent(p.answer, p.hunterGrid)) {
            errors.add("Hunter grid violates non-adjacency on item=${p.itemId} level=${p.displayNumber} answer='${p.answer}'")
          }
        }
        CampaignMechanic.CARAVAN -> {
          val ch = p.tashkeelChallenge
          if (ch == null) {
            errors.add("Missing TashkeelChallenge on caravan item=${p.itemId} level=${p.displayNumber}")
          } else {
            ArabicNormalizer.validateTashkeelChallenge(ch, "level=${p.displayNumber} (${p.itemId})")?.let { errors.add(it) }
            val normSent = ArabicNormalizer.normalize(ch.sentence)
            if (!seenCaravanSentences.add(normSent)) {
              errors.add("Duplicate caravan sentence at level=${p.displayNumber} (${p.itemId}): '${ch.sentence}'")
            }
          }
        }
        CampaignMechanic.SNAKE -> {
          val rf = p.rootFamily
          if (rf == null) {
            errors.add("Missing RootFamily on snake item=${p.itemId} level=${p.displayNumber}")
          } else {
            ArabicNormalizer.validateRootFamily(rf, "level=${p.displayNumber} (${p.itemId})")?.let { errors.add(it) }
            val allNorm = (rf.derivedWords + rf.decoys).map { ArabicNormalizer.normalize(it) }
            if (allNorm.distinct().size != allNorm.size) {
              errors.add("Duplicate words on snake board level=${p.displayNumber} (${p.itemId})")
            }
          }
        }
      }
    }
    return errors
  }

  fun requireValid(
    libraryJsonText: String,
    campaignJsonText: String,
    legacyCatalogJsonText: String? = null,
    tashkeelFinalJsonText: String? = null
  ): CatalogValidationResult {
    val result = validateRawJson(libraryJsonText, campaignJsonText, legacyCatalogJsonText, tashkeelFinalJsonText)
    check(result.isValid) {
      "LABEEB v4 Catalog validation failed (${result.errors.size} errors):\n" +
        result.errors.joinToString("\n")
    }
    return result
  }
}
