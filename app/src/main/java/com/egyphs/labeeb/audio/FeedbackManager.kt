package com.egyphs.labeeb.audio

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Lightweight zero-asset SFX & haptic helper driven by the user's SFX preference.
 * Uses ToneGenerator softly (short non-vocal tones only) so the APK stays lean and works offline.
 * Every audio call is strictly gated by [sfxEnabled].
 */
class FeedbackManager(private val context: Context) {
  private val toneGenerator: ToneGenerator? = runCatching {
    ToneGenerator(AudioManager.STREAM_MUSIC, 34)
  }.getOrNull()

  private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

  private val vibrator: Vibrator? by lazy {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
  }

  fun onTap(sfxEnabled: Boolean) {
    playTone(sfxEnabled, ToneGenerator.TONE_PROP_BEEP, 30)
    vibrate(sfxEnabled, 12L)
  }

  fun onCorrect(sfxEnabled: Boolean) {
    if (sfxEnabled) {
      playTone(true, ToneGenerator.TONE_PROP_ACK, 70)
      mainHandler.postDelayed({ playTone(true, ToneGenerator.TONE_PROP_BEEP2, 95) }, 80L)
    }
    vibrate(sfxEnabled, 24L)
  }

  fun onWrong(sfxEnabled: Boolean) {
    if (sfxEnabled) {
      playTone(true, ToneGenerator.TONE_PROP_NACK, 110)
    }
    vibrate(sfxEnabled, 42L)
  }

  fun onHeartLost(sfxEnabled: Boolean) {
    if (sfxEnabled) {
      playTone(true, ToneGenerator.TONE_PROP_NACK, 180)
      mainHandler.postDelayed({ playTone(true, ToneGenerator.TONE_PROP_BEEP, 120) }, 240L)
    }
    vibrate(sfxEnabled, 30L)
  }

  fun onLevelLose(sfxEnabled: Boolean) {
    if (sfxEnabled) {
      playTone(true, ToneGenerator.TONE_PROP_ACK, 80)
      mainHandler.postDelayed({ playTone(true, ToneGenerator.TONE_PROP_NACK, 80) }, 90L)
      mainHandler.postDelayed({ playTone(true, ToneGenerator.TONE_PROP_BEEP, 220) }, 180L)
    }
    vibrate(sfxEnabled, 60L)
  }

  fun onTick(sfxEnabled: Boolean) {
    playTone(sfxEnabled, ToneGenerator.TONE_PROP_BEEP, 25)
  }

  fun onError(sfxEnabled: Boolean) {
    onWrong(sfxEnabled)
  }

  fun onHint(sfxEnabled: Boolean) {
    playTone(sfxEnabled, ToneGenerator.TONE_PROP_ACK, 85)
    vibrate(sfxEnabled, 22L)
  }

  fun onStar(sfxEnabled: Boolean) {
    playTone(sfxEnabled, ToneGenerator.TONE_PROP_BEEP2, 55)
    vibrate(sfxEnabled, 15L)
  }

  fun onCoin(sfxEnabled: Boolean) {
    playTone(sfxEnabled, ToneGenerator.TONE_PROP_ACK, 42)
  }

  fun onWin(sfxEnabled: Boolean) {
    if (sfxEnabled) {
      playTone(true, ToneGenerator.TONE_PROP_ACK, 80)
      mainHandler.postDelayed({ playTone(true, ToneGenerator.TONE_PROP_BEEP, 75) }, 95L)
      mainHandler.postDelayed({ playTone(true, ToneGenerator.TONE_PROP_BEEP2, 160) }, 190L)
    }
    vibrate(sfxEnabled, 55L)
  }

  private fun playTone(sfxEnabled: Boolean, toneType: Int, durationMs: Int) {
    if (!sfxEnabled) return
    runCatching { toneGenerator?.startTone(toneType, durationMs) }
  }

  private fun vibrate(enabled: Boolean, durationMs: Long) {
    if (!enabled) return
    runCatching {
      val v = vibrator ?: return
      if (!v.hasVibrator()) return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
      } else {
        @Suppress("DEPRECATION")
        v.vibrate(durationMs)
      }
    }
  }
}
