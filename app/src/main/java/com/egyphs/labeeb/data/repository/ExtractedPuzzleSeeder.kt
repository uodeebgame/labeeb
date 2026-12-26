package com.egyphs.labeeb.data.repository

import android.content.Context
import com.egyphs.labeeb.data.arabic.AntonymStonePair
import com.egyphs.labeeb.data.arabic.ArabicArcadeBanks
import com.egyphs.labeeb.data.arabic.ArabicNormalizer
import com.egyphs.labeeb.data.arabic.ArcadeLibraryData
import com.egyphs.labeeb.data.arabic.CollapseTarget
import com.egyphs.labeeb.data.arabic.FallingPhraseItem
import com.egyphs.labeeb.data.arabic.RootFamily
import com.egyphs.labeeb.data.arabic.TashkeelChallenge
import com.egyphs.labeeb.data.arabic.TrainCarPrompt
import com.egyphs.labeeb.data.model.DifficultyTier
import com.egyphs.labeeb.data.model.EconomyConfig
import com.egyphs.labeeb.data.model.EndlessPack
import com.egyphs.labeeb.data.model.LevelType
import com.egyphs.labeeb.data.model.PuzzleRecord
import com.egyphs.labeeb.data.model.buildProverbRainFromLibrary
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class ManifestSummary(
  val totalLevels: Int,
  val extractedCount: Int,
  val resolvedLegacyQaCount: Int,
  val needsReviewCount: Int,
  val qaByLevelId: Map<Int, Pair<String, String>>
)

/**
 * Single-source-of-truth v4 loader:
 *  - Campaign (`campaign_v4.json`, 585 levels, explicit mechanic & board_index) + `library_v3.json`
 *  - Tashkeel bank (`tashkeel_final.json`, 25 unique entries) for both Campaign Caravan & Arcade
 *  - Root families from `labeeb_puzzles_and_answers.json` for Snake boards
 *  - `campaign_v3.json` & `game_data_2c6795.json` kept untouched as backup assets
 */
class ExtractedPuzzleSeeder(private val context: Context) {

  private var cachedLegacyText: String? = null
  private var cachedLegacyRootJson: JSONObject? = null
  private var cachedLibraryText: String? = null
  private var cachedCampaignText: String? = null
  private var cachedTashkeelText: String? = null

  private fun readLegacyCatalogText(): String {
    cachedLegacyText?.let { return it }
    return context.assets.open("labeeb_puzzles_and_answers.json").bufferedReader().use { it.readText() }.also {
      cachedLegacyText = it
    }
  }

  private fun readLegacyCatalogJson(): JSONObject {
    cachedLegacyRootJson?.let { return it }
    return JSONObject(readLegacyCatalogText()).also { cachedLegacyRootJson = it }
  }

  private fun readLibraryText(): String {
    cachedLibraryText?.let { return it }
    return context.assets.open("library_v3.json").bufferedReader().use { it.readText() }.also {
      cachedLibraryText = it
    }
  }

  private fun readCampaignText(): String {
    cachedCampaignText?.let { return it }
    return context.assets.open("campaign_v4.json").bufferedReader().use { it.readText() }.also {
      cachedCampaignText = it
    }
  }

  private fun readTashkeelFinalText(): String {
    cachedTashkeelText?.let { return it }
    return context.assets.open("tashkeel_final.json").bufferedReader().use { it.readText() }.also {
      cachedTashkeelText = it
    }
  }

  fun loadManifest(): ManifestSummary {
    val campRoot = JSONObject(readCampaignText())
    val count = campRoot.optInt("count", 0)
    return ManifestSummary(
      totalLevels = count,
      extractedCount = count,
      resolvedLegacyQaCount = count,
      needsReviewCount = 0,
      qaByLevelId = emptyMap()
    )
  }

  fun loadEconomyConfig(): EconomyConfig {
    return runCatching {
      val game = readLegacyCatalogJson().getJSONObject("game")
      val shop = game.optJSONObject("shop")
      EconomyConfig(
        initialCoins = game.optInt("initialCoins", 60),
        rewardCoins = game.optInt("rewardCoins", 15),
        streakBonusCoins = 5,
        milestoneChestCoins = 50,
        milestoneInterval = 10,
        tilesInRow = game.optInt("tilesInRow", 5),
        givenLetters = game.optInt("givenLetters", 18),
        rewardedAdCoins = shop?.optInt("freeCoinsWatchVideo", 30) ?: 30
      )
    }.getOrElse { EconomyConfig() }
  }

  fun loadAlphabet(): String = CLEAN_ARABIC_ALPHABET

  fun loadPuzzles(@Suppress("UNUSED_PARAMETER") manifest: ManifestSummary = loadManifest()): List<PuzzleRecord> {
    val libraryText = readLibraryText()
    val campaignText = readCampaignText()
    val legacyText = readLegacyCatalogText()
    val tashkeelText = readTashkeelFinalText()

    // Loud fail if library_v3.json, campaign_v4.json, tashkeel_final.json, or root families fail any integrity rule
    CatalogValidator.requireValid(libraryText, campaignText, legacyText, tashkeelText)

    val libRoot = JSONObject(libraryText)
    val campRoot = JSONObject(campaignText)
    val itemsArr = libRoot.getJSONArray("items")
    val levelsArr = campRoot.getJSONArray("levels")
    val totalLevels = campRoot.getInt("count")
    val chapters = com.egyphs.labeeb.data.model.diwanChapters(totalLevels)
    val arcadeLib = loadArcadeLibrary()

    // Parse explicit teaching_levels & relaxed_letter_levels from campaign_v4.json
    val teachingLevelNumbers = mutableSetOf<Int>()
    campRoot.optJSONObject("teaching_levels")?.let { tl ->
      tl.keys().forEach { key ->
        teachingLevelNumbers.add(tl.optInt(key, -1))
      }
    }
    val relaxedLevels = mutableSetOf<Int>()
    campRoot.optJSONArray("relaxed_letter_levels")?.let { arr ->
      for (i in 0 until arr.length()) relaxedLevels.add(arr.getInt(i))
    }

    // Build ALL 403 `wrd-*` vocabulary answers pool for Proverb Rain distractors
    val itemsById = HashMap<String, JSONObject>(itemsArr.length())
    val wrdDistractorPool = ArrayList<String>(420)
    for (i in 0 until itemsArr.length()) {
      val obj = itemsArr.getJSONObject(i)
      val id = obj.getString("id")
      itemsById[id] = obj
      if (id.startsWith("wrd-")) {
        val ans = obj.optString("answer", "").trim()
        if (ans.isNotEmpty()) wrdDistractorPool.add(ans)
      }
    }

    // Pre-compute each Rain level's next Rain answer so a board never picks the upcoming answer as a distractor
    val nextRainAnswerNormByIdx = HashMap<Int, Set<String>>()
    var upcomingRainNorm: String? = null
    for (i in levelsArr.length() - 1 downTo 0) {
      val tuple = levelsArr.getJSONArray(i)
      val mechanic = com.egyphs.labeeb.data.model.CampaignMechanic.fromKey(tuple.getString(3))
      if (mechanic == com.egyphs.labeeb.data.model.CampaignMechanic.RAIN) {
        val rawItemId = if (tuple.isNull(1)) null else tuple.optString(1, "").ifBlank { null }
        if (upcomingRainNorm != null) {
          nextRainAnswerNormByIdx[i] = setOf(upcomingRainNorm)
        }
        val ans = rawItemId?.let { itemsById[it]?.optString("answer", "") }.orEmpty()
        upcomingRainNorm = com.egyphs.labeeb.data.arabic.ArabicNormalizer.normalize(ans).takeIf { it.isNotBlank() }
      }
    }

    var prevRainNormWords: Set<String> = emptySet()
    val list = ArrayList<PuzzleRecord>(levelsArr.length())
    for (i in 0 until levelsArr.length()) {
      val tuple = levelsArr.getJSONArray(i)
      val levelNumber = tuple.getInt(0)
      val rawItemId = if (tuple.isNull(1)) null else tuple.optString(1, "").ifBlank { null }
      val difficulty = tuple.getDouble(2)
      val mechanic = com.egyphs.labeeb.data.model.CampaignMechanic.fromKey(tuple.getString(3))
      val boardIdx = if (tuple.length() >= 5 && !tuple.isNull(4)) tuple.getInt(4) else null
      val isTeaching = levelNumber in teachingLevelNumbers
      val isRelaxed = levelNumber in relaxedLevels

      val tier = DifficultyTier.fromCurve(difficulty)
      val chapterId = chapters.firstOrNull { levelNumber in it.startDisplay..it.endDisplay }?.id ?: chapters.last().id

      when (mechanic) {
        com.egyphs.labeeb.data.model.CampaignMechanic.CARAVAN -> {
          val poolIdx = boardIdx ?: rawItemId?.removePrefix("tashkeel-")?.toInt() ?: 0
          val itemId = rawItemId ?: "tashkeel-$poolIdx"
          val ch = arcadeLib.tashkeelChallenges[poolIdx]
          val sentence = ch.sentence.ifBlank {
            ArabicArcadeBanks.defaultSentenceFor(ch.baseWord, ch.vocalizedAnswer, ch.promptMeaning)
          }
          val swapped = (levelNumber % 2) == 1
          val opts = if (swapped) listOf(ch.decoyVocalized, ch.vocalizedAnswer) else listOf(ch.vocalizedAnswer, ch.decoyVocalized)
          list.add(
            PuzzleRecord(
              id = levelNumber,
              displayNumber = levelNumber,
              chapterId = chapterId,
              difficultyTier = tier.level,
              type = LevelType.COMPLETE_PROVERB,
              question = "قافلة التشكيل",
              promptText = sentence,
              blankTemplate = sentence,
              answer = ch.vocalizedAnswer,
              options = opts,
              distractors = listOf(ch.decoyVocalized),
              root = ch.baseWord,
              tashkeel = ch.vocalizedAnswer,
              register = "فصحى",
              hikma = "المعنى المطلوب لـ «${ch.baseWord}»: ${ch.promptMeaning} — الضبط الصحيح «${ch.vocalizedAnswer}» (${ch.harakatName}).",
              isEchoPair = false,
              imageKey = itemId,
              itemId = itemId,
              category = "قافلة التشكيل",
              difficulty = difficulty,
              mechanic = mechanic,
              isTeachingLevel = isTeaching,
              tashkeelChallenge = ch,
              isRelaxedLevel = isRelaxed
            )
          )
        }
        com.egyphs.labeeb.data.model.CampaignMechanic.SNAKE -> {
          val poolIdx = boardIdx ?: rawItemId?.removePrefix("root-")?.toInt() ?: 0
          val itemId = rawItemId ?: "root-$poolIdx"
          val rf = arcadeLib.rootFamilies[poolIdx]
          val answerText = rf.derivedWords.joinToString("، ")
          list.add(
            PuzzleRecord(
              id = levelNumber,
              displayNumber = levelNumber,
              chapterId = chapterId,
              difficultyTier = tier.level,
              type = LevelType.SYNONYM,
              question = "ثعبان الجذور",
              promptText = "اختر المشتقات المنتمية إلى الجذر: ${rf.letters.joinToString(" - ")}",
              blankTemplate = "جذر: ${rf.letters.joinToString(" - ")}",
              answer = answerText,
              options = (rf.derivedWords + rf.decoys).distinct(),
              distractors = rf.decoys,
              root = rf.root,
              tashkeel = rf.root,
              register = "فصحى",
              hikma = "مشتقات الجذر (${rf.root}): $answerText.",
              isEchoPair = false,
              imageKey = itemId,
              itemId = itemId,
              category = "ثعبان الجذور",
              difficulty = difficulty,
              mechanic = mechanic,
              isTeachingLevel = isTeaching,
              rootFamily = rf,
              isRelaxedLevel = isRelaxed
            )
          )
        }
        else -> {
          val itemId = rawItemId ?: error("Missing item_id for $mechanic at level $levelNumber")
          val item = itemsById.getValue(itemId)
          val typeKey = item.getString("type")
          val type = LevelType.fromKey(typeKey)
          val category = item.optString("category", type.badgeAr)
          val prompt = item.getString("prompt")
          val answer = item.getString("answer")
          val rawLetters = item.optString("letters", "")
          val trayLayout = if (mechanic == com.egyphs.labeeb.data.model.CampaignMechanic.LETTERS && type != LevelType.LOGIC && rawLetters.isNotBlank()) {
            com.egyphs.labeeb.data.arabic.LetterBankBuilder.buildNonAdjacentTrayLayout(
              answer = answer,
              rawLetters = rawLetters,
              seed = levelNumber * 53 + 29
            )
          } else null
          val letters = trayLayout?.lettersString ?: rawLetters
          val options = item.optJSONArray("options").toStringList()

          val questionLabel = when (mechanic) {
            com.egyphs.labeeb.data.model.CampaignMechanic.RAIN -> "مطر الأمثال"
            com.egyphs.labeeb.data.model.CampaignMechanic.HUNTER -> "صائد الجذور"
            com.egyphs.labeeb.data.model.CampaignMechanic.LETTERS -> when (type) {
              LevelType.COMPLETE_PROVERB -> "أكمل المثل"
              LevelType.SYNONYM -> "هات المرادف"
              LevelType.OPPOSITE -> "هات العكس"
              LevelType.LOGIC -> "لغز ذكاء"
              else -> category
            }
            com.egyphs.labeeb.data.model.CampaignMechanic.CARAVAN,
            com.egyphs.labeeb.data.model.CampaignMechanic.SNAKE -> category
          }

          val rainOpts = if (mechanic == com.egyphs.labeeb.data.model.CampaignMechanic.RAIN) {
            val forbidden = prevRainNormWords + nextRainAnswerNormByIdx[i].orEmpty()
            com.egyphs.labeeb.data.arabic.CampaignMechanicBuilder.buildRainOptions(
              answer = answer,
              distractorPool = wrdDistractorPool,
              seed = levelNumber * 31 + 17,
              count = 6,
              forbiddenNormalized = forbidden
            ).also { opts ->
              prevRainNormWords = opts.map { com.egyphs.labeeb.data.arabic.ArabicNormalizer.normalize(it) }.toSet()
            }
          } else emptyList()

          val hunterGrid = if (mechanic == com.egyphs.labeeb.data.model.CampaignMechanic.HUNTER) {
            com.egyphs.labeeb.data.arabic.CampaignMechanicBuilder.buildHunterGrid(
              answer = answer,
              seed = levelNumber * 43 + 19
            )
          } else emptyList()

          list.add(
            PuzzleRecord(
              id = levelNumber,
              displayNumber = levelNumber,
              chapterId = chapterId,
              difficultyTier = tier.level,
              type = type,
              question = questionLabel,
              promptText = prompt,
              blankTemplate = prompt,
              answer = answer,
              options = options,
              distractors = if (type == LevelType.LOGIC) options.filter { it != answer } else emptyList(),
              root = "",
              tashkeel = answer,
              register = category,
              hikma = "الحل الصحيح: $answer — واصل التحدّي في ديوان لبيب.",
              isEchoPair = false,
              imageKey = itemId,
              qaStatus = "resolved",
              expectedDriveFile = "",
              itemId = itemId,
              category = category,
              letters = letters,
              difficulty = difficulty,
              mechanic = mechanic,
              isTeachingLevel = isTeaching,
              rainOptions = rainOpts,
              hunterGrid = hunterGrid,
              isRelaxedLevel = isRelaxed,
              trayCols = trayLayout?.cols ?: 5,
              trayLayoutCells = trayLayout?.cells.orEmpty()
            )
          )
        }
      }
    }

    val puzzleErrors = CatalogValidator.validatePuzzles(list, totalLevels)
    check(puzzleErrors.isEmpty()) {
      "Loaded puzzles failed validation:\n" + puzzleErrors.joinToString("\n")
    }
    return list
  }

  private fun loadProverbRainFromLibrary(): List<FallingPhraseItem> {
    return runCatching {
      val itemsArr = JSONObject(readLibraryText()).optJSONArray("items") ?: return emptyList()
      val entries = mutableListOf<Pair<String, String>>()
      for (i in 0 until itemsArr.length()) {
        val obj = itemsArr.optJSONObject(i) ?: continue
        if (obj.optString("type", "") != "complete_proverb") continue
        val prompt = obj.optString("prompt", "")
        val answer = obj.optString("answer", "")
        if (prompt.contains("______") && answer.isNotBlank()) {
          entries.add(prompt to answer)
        }
      }
      buildProverbRainFromLibrary(entries, ArabicNormalizer::normalize)
    }.getOrElse { emptyList() }
  }

  fun loadArcadeLibrary(): ArcadeLibraryData {
    val tashkeel = runCatching {
      CatalogValidator.parseTashkeelFinalArray(readTashkeelFinalText())
    }.getOrElse { emptyList() }.ifEmpty { ArabicArcadeBanks.TASHKEEL_CHALLENGES }

    val legacyLib = runCatching {
      readLegacyCatalogJson().optJSONObject("arcade_library")
    }.getOrNull()

    val proverbRain = loadProverbRainFromLibrary()
      .ifEmpty {
        legacyLib?.optJSONArray("proverb_rain").mapObjects { o ->
          FallingPhraseItem(
            text = o.getString("text"),
            isValid = o.getBoolean("is_valid"),
            labelHint = o.optString("label_hint", ""),
            register = o.optString("register", "فصحى"),
            tier = o.optInt("tier", 1)
          )
        }.orEmpty()
      }
      .ifEmpty { ArabicArcadeBanks.PROVERB_RAIN_ITEMS }

    if (legacyLib == null) {
      return ArabicArcadeBanks.DEFAULT_LIBRARY.copy(
        proverbRain = proverbRain,
        tashkeelChallenges = tashkeel
      )
    }

    return runCatching {
      val rootFamilies = legacyLib.optJSONArray("root_families").mapObjects { o ->
        RootFamily(
          root = o.getString("root"),
          letters = o.optJSONArray("letters").toStringList(),
          derivedWords = o.optJSONArray("derived_words").toStringList(),
          decoys = o.optJSONArray("decoys").toStringList()
        )
      }.ifEmpty { ArabicArcadeBanks.ROOT_FAMILIES }

      val collapseTargets = legacyLib.optJSONArray("collapse_targets").mapObjects { o ->
        CollapseTarget(
          word = o.getString("word"),
          nonJoinCount = o.optInt("non_join_count", 0),
          note = o.optString("note", "")
        )
      }.ifEmpty { ArabicArcadeBanks.COLLAPSE_TARGETS }

      val trainCars = legacyLib.optJSONArray("train_cars").mapObjects { o ->
        TrainCarPrompt(
          phrase = o.getString("phrase"),
          register = o.getString("register"),
          isIntruder = o.optBoolean("is_intruder", false)
        )
      }.ifEmpty { ArabicArcadeBanks.TRAIN_CARS }

      val antonymPairs = legacyLib.optJSONArray("antonym_pairs").mapObjects { o ->
        AntonymStonePair(
          wordA = o.getString("word_a"),
          wordB = o.getString("word_b"),
          rootHint = o.optString("root_hint", "")
        )
      }.ifEmpty { ArabicArcadeBanks.ANTONYM_PAIRS }

      ArcadeLibraryData(
        proverbRain = proverbRain,
        rootFamilies = rootFamilies,
        collapseTargets = collapseTargets,
        tashkeelChallenges = tashkeel,
        trainCars = trainCars,
        antonymPairs = antonymPairs
      )
    }.getOrElse {
      ArabicArcadeBanks.DEFAULT_LIBRARY.copy(
        proverbRain = proverbRain,
        tashkeelChallenges = tashkeel
      )
    }
  }

  fun loadEndlessPacks(): List<EndlessPack> {
    return runCatching {
      val arr = readLegacyCatalogJson().optJSONArray("endless_packs") ?: return emptyList()
      arr.mapObjects { pk ->
        val packTier = pk.optInt("tier", 3)
        val items = pk.optJSONArray("items").mapObjectsIndexed { idx, obj ->
          val answer = obj.getString("answer")
          val distractors = obj.optJSONArray("distractors").toStringList()
          val rawOptions = obj.optJSONArray("options").toStringList()
          val resolvedOptions = rawOptions.ifEmpty { if (distractors.isNotEmpty()) listOf(answer) + distractors else emptyList() }
          val resolvedType = LevelType.fromKey(obj.optString("type", "complete_proverb"))
          val isChoice = resolvedType == LevelType.LOGIC || resolvedOptions.size >= 2
          val trayLayout = if (!isChoice) {
            com.egyphs.labeeb.data.arabic.LetterBankBuilder.buildNonAdjacentTrayLayout(
              answer = answer,
              rawLetters = obj.optString("letters", ""),
              seed = obj.getInt("id") * 53 + 29
            )
          } else null
          PuzzleRecord(
            id = obj.getInt("id"),
            displayNumber = idx + 1,
            chapterId = 4,
            difficultyTier = packTier,
            type = resolvedType,
            question = pk.optString("title_ar", "تحدي الإتقان"),
            promptText = obj.optString("prompt_text", ""),
            blankTemplate = obj.optString("blank_template", obj.optString("prompt_text", "")),
            answer = answer,
            options = resolvedOptions,
            distractors = distractors,
            root = obj.optString("root", ""),
            tashkeel = obj.optString("tashkeel", ""),
            register = obj.optString("register", "فصحى"),
            hikma = obj.optString("hikma", "حكمةٌ عربيةٌ أصيلة."),
            isEchoPair = false,
            imageKey = pk.optString("pack_id", "endless"),
            qaStatus = "resolved",
            letters = trayLayout?.lettersString.orEmpty(),
            trayCols = trayLayout?.cols ?: 5,
            trayLayoutCells = trayLayout?.cells.orEmpty()
          )
        }
        EndlessPack(
          packId = pk.getString("pack_id"),
          titleAr = pk.getString("title_ar"),
          subtitleAr = pk.optString("subtitle_ar", ""),
          tier = packTier,
          items = items
        )
      }
    }.getOrElse { emptyList() }
  }

  companion object {
    const val DEFAULT_ALPHABET = "أاآبتثجحخدذرزسشصضطظعغفقكلمنهويئىؤةء"
    const val CLEAN_ARABIC_ALPHABET = "ابتثجحخدذرزسشصضطظعغفقكلمنهويء"
  }
}

private fun JSONArray?.toStringList(): List<String> {
  if (this == null) return emptyList()
  return buildList(length()) {
    for (i in 0 until length()) add(getString(i))
  }
}

private fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
  if (this == null) return emptyList()
  return buildList(length()) {
    for (i in 0 until length()) add(transform(getJSONObject(i)))
  }
}

private fun <T> JSONArray?.mapObjectsIndexed(transform: (Int, JSONObject) -> T): List<T> {
  if (this == null) return emptyList()
  return buildList(length()) {
    for (i in 0 until length()) add(transform(i, getJSONObject(i)))
  }
}

object DailyPuzzlePicker {
  fun todayKey(): String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)

  fun yesterdayKey(): String = LocalDate.now().minusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE)

  fun pickForDate(dateKey: String, puzzles: List<PuzzleRecord>): PuzzleRecord? {
    if (puzzles.isEmpty()) return null
    val proverbs = puzzles.filter {
      it.type == LevelType.COMPLETE_PROVERB &&
        it.mechanic == com.egyphs.labeeb.data.model.CampaignMechanic.LETTERS &&
        !it.isEchoPair
    }
    val pool = proverbs.ifEmpty { puzzles }
    val hash = dateKey.fold(17) { acc, ch -> acc * 31 + ch.code }.let { kotlin.math.abs(it) }
    return pool[hash % pool.size]
  }

  fun rewardForStreak(nextStreak: Int): Int = when {
    nextStreak <= 1 -> 20
    nextStreak == 2 -> 30
    else -> 50
  }
}
