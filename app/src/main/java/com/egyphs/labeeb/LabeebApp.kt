package com.egyphs.labeeb

import android.app.Application
import androidx.room.Room
import com.egyphs.labeeb.audio.FeedbackManager
import com.egyphs.labeeb.data.billing.NetworkConnectivity
import com.egyphs.labeeb.data.billing.OfflineBillingClientAdapter
import com.egyphs.labeeb.data.billing.RewardedAdGate
import com.egyphs.labeeb.data.local.LabeebDatabase
import com.egyphs.labeeb.data.local.PreferencesManager
import com.egyphs.labeeb.data.repository.ExtractedPuzzleSeeder
import com.egyphs.labeeb.data.repository.GameRepository

class AppContainer(application: Application) {
  private val database: LabeebDatabase = Room.databaseBuilder(
    application,
    LabeebDatabase::class.java,
    "labeeb_diwan.db"
  ).addMigrations(LabeebDatabase.MIGRATION_1_2, LabeebDatabase.MIGRATION_2_3).build()

  val preferencesManager = PreferencesManager(application)
  val feedbackManager = FeedbackManager(application)
  val repository = GameRepository(
    dao = database.labeebDao(),
    prefs = preferencesManager,
    seeder = ExtractedPuzzleSeeder(application),
    adGate = RewardedAdGate(),
    billingAdapter = OfflineBillingClientAdapter { NetworkConnectivity.isOnline(application) },
    isOnlineProvider = { NetworkConnectivity.isOnline(application) }
  )
}

class LabeebApp : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
  }
}
