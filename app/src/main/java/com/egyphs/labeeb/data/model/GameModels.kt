package com.egyphs.labeeb.data.model

import com.egyphs.labeeb.data.arabic.RootFamily
import com.egyphs.labeeb.data.arabic.TashkeelChallenge

enum class CampaignMechanic(
  val wireKey: String,
  val badgeAr: String,
  val teachingAr: String
) {
  LETTERS(
    wireKey = "letters",
    badgeAr = "حروف الديوان",
    teachingAr = "اضغط على الحروف المناسبة لملء الخانات، ثم اضغط «تأكيد»."
  ),
  RAIN(
    wireKey = "rain",
    badgeAr = "مطر الأمثال",
    teachingAr = "التقط الكلمة الصحيحة التي تُكمل اللغز قبل سقوطها وتجنّب الفخاخ المشتّتة."
  ),
  HUNTER(
    wireKey = "hunter",
    badgeAr = "صائد الجذور",
    teachingAr = "اضغط على حروف الإجابة بالترتيب في أي مكان باللوحة — الحروف مبعثرة وليست متجاورة."
  ),
  CARAVAN(
    wireKey = "caravan",
    badgeAr = "قافلة التشكيل",
    teachingAr = "اقرأ السياق واختر الضبط الصحيح بالحركات قبل وصول القافلة لنهاية المسار."
  ),
  SNAKE(
    wireKey = "snake",
    badgeAr = "ثعبان الجذور",
    teachingAr = "اختر كل الكلمات المشتقة من الجذر المعروض لتشكيل السلسلة الذهبية."
  );

  companion object {
    fun fromKeyOrNull(key: String): CampaignMechanic? =
      entries.firstOrNull { it.wireKey == key }

    fun fromKey(key: String): CampaignMechanic =
      fromKeyOrNull(key) ?: LETTERS
  }
}

enum class LevelType(val wireKey: String, val badgeAr: String) {
  COMPLETE_PROVERB("complete_proverb", "أكمل المثل"),
  SYNONYM("synonym", "مرادف"),
  OPPOSITE("opposite", "مقابل"),
  LOGIC("logic", "ألغاز ذكاء"),
  CHOOSE_3("choose_3", "اختر أ - ب - ج"),
  CHOOSE_4("choose_4", "اختر أ - ب - ج - د");

  companion object {
    fun fromKey(key: String): LevelType = entries.firstOrNull { it.wireKey == key } ?: COMPLETE_PROVERB
  }
}

enum class DifficultyTier(
  val level: Int,
  val titleAr: String,
  val baseCoins: Int,
  val baseXp: Int,
  val arcadeSpeedFactor: Float
) {
  WARMUP(1, "تمهيد", 15, 25, 1.0f),
  ROOTS_TASHKEEL(2, "مفردات وأمثال", 20, 35, 1.15f),
  TRAPS_SPEED(3, "تحدي الفكر", 25, 50, 1.3f),
  MASTERY(4, "إتقان الديوان", 30, 70, 1.45f);

  companion object {
    fun fromInt(value: Int): DifficultyTier =
      entries.firstOrNull { it.level == value } ?: WARMUP

    fun fromCurve(difficulty: Double): DifficultyTier = when {
      difficulty < 2.5 -> WARMUP
      difficulty < 5.0 -> ROOTS_TASHKEEL
      difficulty < 7.5 -> TRAPS_SPEED
      else -> MASTERY
    }
  }
}

enum class ScholarRank(val titleAr: String, val minXp: Int, val nextXp: Int) {
  NOVICE("مبتدئ الديوان", 0, 200),
  SEEKER("باحث الأمثال", 200, 600),
  KEEPER("حافظ الجذور", 600, 1300),
  SAGE("حكيم البيان", 1300, 2500),
  MASTER("أمين الديوان", 2500, 5000);

  companion object {
    fun forXp(xp: Int): ScholarRank = entries.lastOrNull { xp >= it.minXp } ?: NOVICE
    fun progressInRank(xp: Int): Float {
      val rank = forXp(xp)
      if (rank == MASTER) return 1f
      val span = (rank.nextXp - rank.minXp).coerceAtLeast(1)
      return ((xp - rank.minXp).toFloat() / span).coerceIn(0f, 1f)
    }
  }
}

object RewardCurve {
  fun streakBonusCoins(winStreak: Int): Int = when {
    winStreak >= 10 -> 15
    winStreak >= 5 -> 10
    winStreak >= 3 -> 5
    else -> 0
  }

  fun streakXpMultiplier(winStreak: Int): Float = when {
    winStreak >= 10 -> 2.0f
    winStreak >= 5 -> 1.5f
    winStreak >= 3 -> 1.25f
    else -> 1.0f
  }

  fun calculateXp(tier: DifficultyTier, winStreak: Int, hintsUsed: Int): Int {
    val mult = streakXpMultiplier(winStreak)
    val hintFactor = when {
      hintsUsed == 0 -> 1.0f
      hintsUsed == 1 -> 0.85f
      else -> 0.7f
    }
    return (tier.baseXp * mult * hintFactor).toInt().coerceAtLeast(10)
  }

  /** BiDi-safe ratio formatting so RTL layouts render `3 / N` accurately instead of `N / 3`. */
  fun formatRatioLtr(current: Int, total: Int): String = "\u2066$current / $total\u2069"

  fun formatRangeLtr(start: Int, end: Int): String = "\u2066$start–$end\u2069"
}

data class PuzzleRecord(
  val id: Int,
  val displayNumber: Int,
  val chapterId: Int,
  val difficultyTier: Int = 1,
  val type: LevelType,
  val question: String,
  val promptText: String,
  val blankTemplate: String,
  val answer: String,
  val options: List<String>,
  val distractors: List<String>,
  val root: String,
  val tashkeel: String,
  val register: String,
  val hikma: String,
  val isEchoPair: Boolean,
  val imageKey: String,
  val qaStatus: String = "resolved",
  val expectedDriveFile: String = "",
  val itemId: String = "",
  val category: String = "",
  val letters: String = "",
  val difficulty: Double = 0.0,
  val mechanic: CampaignMechanic = CampaignMechanic.LETTERS,
  val isTeachingLevel: Boolean = false,
  val rainOptions: List<String> = emptyList(),
  val hunterGrid: List<String> = emptyList(),
  val tashkeelChallenge: TashkeelChallenge? = null,
  val rootFamily: RootFamily? = null,
  val isRelaxedLevel: Boolean = false,
  val trayCols: Int = 5,
  val trayLayoutCells: List<Char?> = emptyList()
) {
  /** Only `letters`-mechanic `logic` (and legacy `choose_3`/`choose_4`) use 4-choice buttons. */
  val isChoiceMode: Boolean
    get() = mechanic == CampaignMechanic.LETTERS && (
      type == LevelType.LOGIC ||
        type == LevelType.CHOOSE_3 ||
        type == LevelType.CHOOSE_4
      )

  val tierInfo: DifficultyTier
    get() = DifficultyTier.fromInt(difficultyTier)
}

data class EndlessPack(
  val packId: String,
  val titleAr: String,
  val subtitleAr: String,
  val tier: Int,
  val items: List<PuzzleRecord>
)

data class ChapterInfo(
  val id: Int,
  val titleAr: String,
  val subtitleAr: String,
  val startDisplay: Int,
  val endDisplay: Int,
  val tier: DifficultyTier
)

fun diwanChapters(totalLevels: Int): List<ChapterInfo> {
  val safeTotal = totalLevels.coerceAtLeast(4)
  val c1End = (safeTotal / 4).coerceAtLeast(1)
  val c2End = (safeTotal / 2).coerceAtLeast(c1End + 1)
  val c3End = ((safeTotal * 3) / 4).coerceAtLeast(c2End + 1)
  return listOf(
    ChapterInfo(1, "ديوان البداية", "تمهيد: أمثال ومفردات وألغاز متدرجة", 1, c1End, DifficultyTier.WARMUP),
    ChapterInfo(2, "مجلس البيان", "مفردات وأمثال: تنوّع المعاني والتشكيل", c1End + 1, c2End, DifficultyTier.ROOTS_TASHKEEL),
    ChapterInfo(3, "ساحة الفكر", "تحدي الفكر: جذور وأضداد وتراكيب", c2End + 1, c3End, DifficultyTier.TRAPS_SPEED),
    ChapterInfo(4, "خزانة الإتقان", "إتقان الديوان: أعلى تحديات المكتبة", c3End + 1, safeTotal, DifficultyTier.MASTERY)
  )
}

enum class HintTier(
  val titleAr: String,
  val subtitleAr: String,
  val costCoins: Int
) {
  EXPOSE_LETTER("همسة لبيب", "يكشف حرفاً صحيحاً أو يستبعد خياراً خاطئاً", 12),
  REMOVE_WRONG("لبيب يمسح الخطأ", "يزيل الحروف المشتتة من اللوحة", 15),
  SOLVE_QUESTION("حل لبيب الكامل", "يكتب الإجابة ويفتح حكمة لبيب", 30)
}

enum class ArcadeModeId(
  val key: String,
  val titleAr: String,
  val subtitleAr: String,
  val moodAr: String,
  val powerUpPrimaryAr: String,
  val powerUpSecondaryAr: String?,
  val powerUpCost: Int
) {
  PROVERB_RAIN(
    key = "proverb_rain",
    titleAr = "مطر الأمثال",
    subtitleAr = "التقط الأمثال الصحيحة وتجنّب الفخاخ — يظهر الأخضر للصح والأحمر للخطأ عند اللمس.",
    moodAr = "عاصفة الفوانيس",
    powerUpPrimaryAr = "تبطيء الزمن",
    powerUpSecondaryAr = "درع الخطأ",
    powerUpCost = 15
  ),
  ROOT_SNAKE(
    key = "root_snake",
    titleAr = "ثعبان الجذور",
    subtitleAr = "اربط المشتقات المتصلة بالجذر المحدد في سلسلة ذهبية قبل انتهاء الوقت.",
    moodAr = "سلسلة الجذر",
    powerUpPrimaryAr = "مغناطيس الجذر",
    powerUpSecondaryAr = null,
    powerUpCost = 15
  ),
  LETTER_COLLAPSE(
    key = "letter_collapse",
    titleAr = "انهيار الحروف",
    subtitleAr = "انهيار متسلسل وفق قواعد الوصل والقطع.",
    moodAr = "مختبر الجاذبية",
    powerUpPrimaryAr = "مطرقة الكسر",
    powerUpSecondaryAr = "تراجع",
    powerUpCost = 15
  ),
  TASHKEEL_CARAVAN(
    key = "tashkeel_caravan",
    titleAr = "قافلة التشكيل",
    subtitleAr = "اختر التشكيل الصحيح للكلمة داخل الجملة قبل وصول القافلة.",
    moodAr = "إيقاع القافلة",
    powerUpPrimaryAr = "تجميد القافلة",
    powerUpSecondaryAr = null,
    powerUpCost = 15
  ),
  BLENDED_TRAIN(
    key = "blended_train",
    titleAr = "قطار المثل المدمج",
    subtitleAr = "افرز العربات بين العامية والفصحى بسرعة.",
    moodAr = "سباق الفرز",
    powerUpPrimaryAr = "توسيع الرصيف",
    powerUpSecondaryAr = "تحويل المسار",
    powerUpCost = 15
  ),
  ROOT_HUNTER(
    key = "root_hunter",
    titleAr = "صائد الجذور",
    subtitleAr = "صل 3 حروف متجاورة على اللوحة لتكوين جذور عربية صحيحة.",
    moodAr = "لوحة الجذور",
    powerUpPrimaryAr = "مضاعف النقاط",
    powerUpSecondaryAr = "كشف جذر",
    powerUpCost = 20
  );

  companion object {
    /** Four polished, active arcade modes displayed in the hub (hidden modes keep stored DB rows intact). */
    val ACTIVE_MODES: List<ArcadeModeId> = listOf(
      PROVERB_RAIN,
      ROOT_SNAKE,
      TASHKEEL_CARAVAN,
      ROOT_HUNTER
    )
  }
}

enum class LabeebMood(val bubbleAr: String) {
  IDLE("لبيب يفكّر معك..."),
  HINT("لبيب مجهّزلك تلميح!"),
  WIN("عاش! إجابة صح يا بطل"),
  RETRY("غلطت يا بطل، جرّب تاني!"),
  STREAK("سلسلة ذهبية! مكافأة إضافية")
}

data class EconomyConfig(
  val initialCoins: Int = 60,
  val rewardCoins: Int = 15,
  val streakBonusCoins: Int = 5,
  val milestoneChestCoins: Int = 50,
  val milestoneInterval: Int = 10,
  val tilesInRow: Int = 5,
  val givenLetters: Int = 18,
  val rewardedAdCoins: Int = 30
)

enum class PurchaseStatus(val labelAr: String) {
  UNAVAILABLE_OFFLINE("غير متاح حالياً"),
  PENDING("قيد المعالجة"),
  OWNED("مفعّل على جهازك")
}

data class ShopSku(
  val productId: String,
  val titleAr: String,
  val subtitleAr: String,
  val coinsGrant: Int,
  val displayPrice: String,
  val isNonConsumable: Boolean = false,
  val badgeAr: String? = null
)

val SHOP_SKUS = listOf(
  ShopSku("2258798_coins1", "كيس الديوان", "دفعة سريعة للتلميحات", 350, "$0.99"),
  ShopSku("2258798_coins2", "صندوق الحكيم", "توفير رائع للمراحل الصعبة", 750, "$1.99"),
  ShopSku("2258798_coins3", "خزنة لبيب", "خيار اللاعبين الدائمين", 2000, "$3.99", badgeAr = "الأكثر طلباً"),
  ShopSku("2258798_coins4", "كنز الأمثال", "رصيد ضخم لجميع الأوضاع", 4500, "$4.99"),
  ShopSku(
    "2258798_noads",
    "ختم الديوان (بلا إعلانات)",
    "رحلة ألغاز صافية بلا أي فواصل",
    0,
    "$2.99",
    isNonConsumable = true,
    badgeAr = "شراء لمرة واحدة"
  )
)

data class UserPreferences(
  val coins: Int = 60,
  val totalXp: Int = 0,
  val winStreak: Int = 0,
  val dailyStreak: Int = 0,
  val lastDailyDate: String = "",
  val isDarkTheme: Boolean = true,
  val isSfxEnabled: Boolean = true,
  val isReducedMotion: Boolean = false,
  val ftueStep: Int = 0,
  val freeStarterHintUsed: Boolean = false,
  val freeDailyHintsRemaining: Int = 3,
  val lastFreeHintsDate: String = "",
  val adSessionCount: Int = 0,
  val lastAdTimestampMs: Long = 0L,
  val noAdsOwned: Boolean = false,
  val noAdsPending: Boolean = false,
  val lastPlayedLevelDisplay: Int = 1,
  val lastLoginGiftDate: String = "",
  val seenTeachingMechanics: Set<String> = emptySet()
) {
  val scholarRank: ScholarRank
    get() = ScholarRank.forXp(totalXp)

  fun effectiveDailyFreeHints(todayKey: String): Int =
    if (lastFreeHintsDate == todayKey) freeDailyHintsRemaining.coerceIn(0, 3) else 3
}
