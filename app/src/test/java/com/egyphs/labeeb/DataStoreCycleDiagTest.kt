package com.egyphs.labeeb

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.egyphs.labeeb.data.local.PreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DataStoreCycleDiagTest {
  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun repeatSetMainEditResetMain() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = PreferencesManager(context)
    for (i in 1..12) {
      println("DIAG iteration=$i")
      Dispatchers.setMain(UnconfinedTestDispatcher())
      try {
        runBlocking {
          prefs.setLastPlayedDisplay(i, 585)
          println("DIAG edit done i=$i")
          val p = prefs.preferencesFlow.first { true }
          println("DIAG read done i=$i display=${p.lastPlayedLevelDisplay}")
        }
      } finally {
        Dispatchers.resetMain()
      }
    }
  }
}
