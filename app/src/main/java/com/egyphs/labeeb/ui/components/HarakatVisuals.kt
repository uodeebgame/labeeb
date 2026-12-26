package com.egyphs.labeeb.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egyphs.labeeb.ui.theme.ArabicLineHeightStyle
import com.egyphs.labeeb.ui.theme.ArabicPlatformTextStyle
import com.egyphs.labeeb.ui.theme.NotoSansArabicFontFamily

/**
 * Distinct, neutral colors keyed strictly by Arabic diacritic TYPE (never right vs wrong),
 * so players can read the vocalization clearly without leaking the answer before tapping.
 */
enum class HarakaType(val displayGlyph: String, val color: Color, val labelAr: String) {
  FATHA(displayGlyph = "ـَ", color = Color(0xFFE67E22), labelAr = "فتحة"),
  DAMMA(displayGlyph = "ـُ", color = Color(0xFF2980B9), labelAr = "ضمة"),
  KASRA(displayGlyph = "ـِ", color = Color(0xFF8E44AD), labelAr = "كسرة"),
  SUKUN(displayGlyph = "ـْ", color = Color(0xFF16A085), labelAr = "سكون"),
  SHADDA(displayGlyph = "ـّ", color = Color(0xFFC0392B), labelAr = "شدّة");

  companion object {
    fun fromChar(ch: Char): HarakaType? = when (ch) {
      '\u064E', '\u064B' -> FATHA   // fat-ha / tanween fat-h
      '\u064F', '\u064C' -> DAMMA   // damma / tanween damm
      '\u0650', '\u064D' -> KASRA   // kasra / tanween kasr
      '\u0652' -> SUKUN             // sukun
      '\u0651' -> SHADDA            // shadda
      else -> null
    }

    fun fromLabel(label: String): HarakaType? = when {
      label.contains("شد") -> SHADDA
      label.contains("كس") -> KASRA
      label.contains("ضم") -> DAMMA
      label.contains("سك") -> SUKUN
      label.contains("فت") -> FATHA
      else -> null
    }

    /**
     * Picks the distinguishing diacritic between [word] and [otherWord] so both Caravan cards
     * clearly show their own haraka circle badge (strictly based on diacritic type).
     */
    fun distinguishingFor(word: String, otherWord: String, fallbackLabel: String): HarakaType? {
      val marks = word.mapNotNull { fromChar(it) }
      val otherMarks = otherWord.mapNotNull { fromChar(it) }
      val firstDiff = marks.zip(otherMarks).firstOrNull { (a, b) -> a != b }?.first
      if (firstDiff != null) return firstDiff
      val extra = marks.firstOrNull { it !in otherMarks }
      return extra ?: fromLabel(fallbackLabel) ?: marks.firstOrNull()
    }
  }
}

/**
 * Renders an Arabic vocalized word with bold glyphs and diacritic marks colored strictly
 * by their diacritic type (or [revealedMarkColor] after the player taps).
 */
fun buildStyledHarakatWord(
  text: String,
  baseColor: Color,
  isRevealed: Boolean,
  revealedMarkColor: Color
): AnnotatedString = buildAnnotatedString {
  text.forEach { ch ->
    val haraka = HarakaType.fromChar(ch)
    val isOtherMark = (ch in '\u064B'..'\u065F') || ch == '\u0670'
    if (haraka != null || isOtherMark) {
      val markColor = if (isRevealed) revealedMarkColor else (haraka?.color ?: baseColor)
      withStyle(
        SpanStyle(
          color = markColor,
          fontWeight = FontWeight.ExtraBold,
          fontSize = 36.sp
        )
      ) {
        append(ch)
      }
    } else {
      withStyle(
        SpanStyle(
          color = baseColor,
          fontWeight = FontWeight.ExtraBold,
          fontSize = 32.sp
        )
      ) {
        append(ch)
      }
    }
  }
}

/**
 * Displays a crisp colored circle badge showing the diacritic glyph (ـَ / ـُ / ـِ / ـْ / ـّ)
 * next to its label underneath a Caravan choice word. Color depends only on haraka type.
 */
@Composable
fun HarakaBadgeRow(
  harakaType: HarakaType?,
  label: String,
  textColor: Color,
  isRevealed: Boolean,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
  ) {
    if (harakaType != null) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .background(if (isRevealed) Color.Black.copy(alpha = 0.28f) else harakaType.color)
          .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = harakaType.displayGlyph,
          style = MaterialTheme.typography.titleMedium.copy(
            fontFamily = NotoSansArabicFontFamily,
            fontSize = 20.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeightStyle = ArabicLineHeightStyle,
            platformStyle = ArabicPlatformTextStyle
          ),
          color = Color.White,
          maxLines = 1
        )
      }
    }
    Surface(
      shape = RoundedCornerShape(50),
      color = if (isRevealed) Color.Black.copy(alpha = 0.22f) else (harakaType?.color?.copy(alpha = 0.16f) ?: Color.Transparent),
      border = if (!isRevealed && harakaType != null) BorderStroke(1.dp, harakaType.color.copy(alpha = 0.65f)) else null
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(
          fontFamily = NotoSansArabicFontFamily,
          fontSize = 14.sp,
          lineHeight = 22.sp,
          fontWeight = FontWeight.Bold,
          lineHeightStyle = ArabicLineHeightStyle,
          platformStyle = ArabicPlatformTextStyle
        ),
        color = textColor,
        maxLines = 1,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
      )
    }
  }
}
