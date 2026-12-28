import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
  alias(libs.plugins.play.publisher)
}

android {
  namespace = "com.egyphs.labeeb"
  compileSdk = 36

  defaultConfig {
    // Migration note: override applicationId to "com.mohammadallam.algzfmthl"
    // only when publishing an update to the legacy Play Console listing.
    applicationId = "com.egyphs.labeeb"
    minSdk = 24
    targetSdk = 36
    // Monotonic versionCode: CI release builds override strictly above highest Play Console build.
    versionCode = 210
    versionName = "2.1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
  }
  val localEnvProps = Properties().apply {
    val f = rootProject.file(".env")
    if (f.exists()) f.inputStream().use { load(it) }
  }
  fun envOrLocal(key: String): String =
    System.getenv(key) ?: localEnvProps.getProperty(key) ?: ""

  val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
  val testAdmobRewardedUnitId = "ca-app-pub-3940256099942544/5224354917"

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath =
        System.getenv("KEYSTORE_PATH")
          ?: keystoreProps.getProperty("storeFile")?.let { rootProject.file(it).path }
          ?: "${rootDir}/upload-keystore.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD") ?: keystoreProps.getProperty("storePassword")
      keyAlias = System.getenv("KEY_ALIAS") ?: keystoreProps.getProperty("keyAlias") ?: "upload"
      keyPassword = System.getenv("KEY_PASSWORD") ?: keystoreProps.getProperty("keyPassword")
    }
    create("debugConfig") {
      // Prefer the AI Studio project keystore when present; otherwise use the standard
      // Android SDK user debug keystore so debug builds succeed on clean checkouts/CI.
      val localDebugKeystore = rootProject.file("debug.keystore")
      val defaultDebugKeystore = file("${System.getProperty("user.home")}/.android/debug.keystore")
      storeFile = if (localDebugKeystore.exists()) localDebugKeystore else defaultDebugKeystore
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      buildConfigField("boolean", "IS_TEST_ADS", "false")
      val releaseAppId = envOrLocal("ADMOB_APP_ID")
      val releaseRewardedUnitId = envOrLocal("ADMOB_REWARDED_UNIT_ID")
      buildConfigField("String", "ADMOB_APP_ID", "\"$releaseAppId\"")
      buildConfigField("String", "ADMOB_REWARDED_UNIT_ID", "\"$releaseRewardedUnitId\"")
      manifestPlaceholders["ADMOB_APP_ID"] = releaseAppId
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      buildConfigField("boolean", "IS_TEST_ADS", "true")
      // Official Google Mobile Ads test IDs (safe for debug/CI/pre-launch).
      buildConfigField("String", "ADMOB_APP_ID", "\"$testAdmobAppId\"")
      buildConfigField("String", "ADMOB_REWARDED_UNIT_ID", "\"$testAdmobRewardedUnitId\"")
      manifestPlaceholders["ADMOB_APP_ID"] = testAdmobAppId
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
  // Generated with proper quoting from env/.env in buildTypes above.
  ignoreList.add("ADMOB_APP_ID")
  ignoreList.add("ADMOB_REWARDED_UNIT_ID")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.IGNORE }

// Google Play Publisher: upload AAB + sync listing metadata.
// Credentials come from env/secret; nothing secret is committed.
// Only contact the Play API when actually publishing; local assembleRelease/bundleRelease
// must succeed offline (and in CI verification jobs without Play credentials).
val isPublishingToPlay = gradle.startParameter.taskNames.any {
  it.contains("publish", ignoreCase = true)
}
play {
  val creds = rootProject.file(System.getenv("GOOGLE_APPLICATION_CREDENTIALS") ?: "play-service-account.json")
  defaultToAppBundles.set(true)
  track.set("internal")
  releaseStatus.set(com.github.triplet.gradle.androidpublisher.ReleaseStatus.COMPLETED)
  if (isPublishingToPlay && creds.exists()) {
    serviceAccountCredentials.set(creds)
    resolutionStrategy.set(com.github.triplet.gradle.androidpublisher.ResolutionStrategy.AUTO)
  } else {
    resolutionStrategy.set(com.github.triplet.gradle.androidpublisher.ResolutionStrategy.IGNORE)
  }
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.play.services.ads)
  implementation(libs.billing.ktx)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}

tasks.register("validateLabeebCatalog") {
  val libFile = file("src/main/assets/library_v3.json")
  val campFile = file("src/main/assets/campaign_v4.json")
  val tashkeelFile = file("src/main/assets/tashkeel_final.json")
  val legacyFile = file("src/main/assets/labeeb_puzzles_and_answers.json")
  inputs.files(libFile, campFile, tashkeelFile, legacyFile)
  doLast {
    if (!libFile.exists() || !campFile.exists() || !tashkeelFile.exists() || !legacyFile.exists()) {
      throw GradleException("Missing library_v3.json, campaign_v4.json, tashkeel_final.json, or labeeb_puzzles_and_answers.json in app/src/main/assets/")
    }
    fun stripMarks(raw: String): String =
      raw.replace(Regex("[\\u0640\\u200B-\\u200F\\uFEFF]"), "").trim()
    fun normalizeArabic(raw: String): String {
      val stripped = raw.replace(Regex("[\\u064B-\\u065F\\u0670\\u0640\\u200B-\\u200F\\uFEFF]"), "").trim()
      val sb = StringBuilder(stripped.length)
      for (ch in stripped) {
        when (ch) {
          'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
          'ى' -> sb.append('ي')
          'ة' -> sb.append('ه')
          'ؤ' -> sb.append('و')
          'ئ' -> sb.append('ي')
          else -> if (!ch.isWhitespace()) sb.append(ch)
        }
      }
      return sb.toString()
    }
    val slurper = groovy.json.JsonSlurper()
    @Suppress("UNCHECKED_CAST")
    val lib = slurper.parseText(libFile.readText(Charsets.UTF_8)) as Map<String, Any?>
    @Suppress("UNCHECKED_CAST")
    val camp = slurper.parseText(campFile.readText(Charsets.UTF_8)) as Map<String, Any?>
    @Suppress("UNCHECKED_CAST")
    val tashkeelRows = slurper.parseText(tashkeelFile.readText(Charsets.UTF_8)) as List<List<Any?>>
    @Suppress("UNCHECKED_CAST")
    val legacy = slurper.parseText(legacyFile.readText(Charsets.UTF_8)) as Map<String, Any?>
    @Suppress("UNCHECKED_CAST")
    val items = lib["items"] as? List<Map<String, Any?>> ?: emptyList()
    @Suppress("UNCHECKED_CAST")
    val levels = camp["levels"] as? List<List<Any?>> ?: emptyList()
    @Suppress("UNCHECKED_CAST")
    val arcadeLib = legacy["arcade_library"] as? Map<String, Any?> ?: emptyMap()
    @Suppress("UNCHECKED_CAST")
    val rootPool = arcadeLib["root_families"] as? List<Map<String, Any?>> ?: emptyList()

    val errors = mutableListOf<String>()
    val itemsById = linkedMapOf<String, Map<String, Any?>>()
    var wrdCount = 0
    for ((idx, item) in items.withIndex()) {
      val id = item["id"]?.toString()?.trim().orEmpty()
      if (id.isEmpty()) {
        errors.add("Empty item id at index $idx")
        continue
      }
      if (itemsById.containsKey(id)) errors.add("Duplicate item id: $id")
      if (id.startsWith("wrd-")) wrdCount++
      itemsById[id] = item
    }
    if (wrdCount < 400) errors.add("Expected >= 400 wrd-* items for Rain distractor pool, found $wrdCount")

    // Validate tashkeel_final.json
    val seenSentences = mutableSetOf<String>()
    for ((idx, row) in tashkeelRows.withIndex()) {
      if (row.size < 8) {
        errors.add("tashkeel_final.json row $idx has ${row.size} columns (expected 8)")
        continue
      }
      val base = row[0]?.toString().orEmpty()
      val voc = row[1]?.toString().orEmpty()
      val dec = row[3]?.toString().orEmpty()
      val sentence = row[7]?.toString().orEmpty()
      val normBase = normalizeArabic(base)
      val normVoc = normalizeArabic(voc)
      val normDec = normalizeArabic(dec)
      val normSent = normalizeArabic(sentence)
      if (base.isBlank() || voc.isBlank() || dec.isBlank() || sentence.isBlank()) {
        errors.add("tashkeel_final.json row $idx has blank required field")
      } else if (stripMarks(voc) == stripMarks(dec)) {
        errors.add("tashkeel_final.json row $idx identical vocalized/decoy '$voc'")
      } else if (normBase != normVoc) {
        errors.add("tashkeel_final.json row $idx base '$base' mismatches answer '$voc'")
      } else if (normDec != normBase && !(normDec.length >= 2 && normBase.length >= 2 && normDec.take(2) == normBase.take(2))) {
        errors.add("tashkeel_final.json row $idx incompatible decoy '$dec' for base '$base'")
      }
      if (!seenSentences.add(normSent)) {
        errors.add("tashkeel_final.json duplicate sentence at row $idx: '$sentence'")
      }
    }

    val declaredCount = (camp["count"] as? Number)?.toInt() ?: -1
    if (declaredCount <= 0) errors.add("Invalid campaign count: $declaredCount")
    if (levels.size != declaredCount) errors.add("Campaign levels size ${levels.size} != declared count $declaredCount")

    val validMechanics = setOf("letters", "rain", "hunter", "caravan", "snake")
    val arabicDigitRegex = Regex("[\\u0660-\\u0669]")
    val seenLevels = mutableSetOf<Int>()
    val seenItems = mutableSetOf<String>()
    val seenCaravanBoards = mutableSetOf<Int>()
    val mechCounts = linkedMapOf<String, Int>()
    var prevDiff = -1.0

    for ((idx, entry) in levels.withIndex()) {
      if (entry.size < 5) {
        errors.add("Campaign v4 level index $idx expected 5 columns, got ${entry.size}")
        continue
      }
      val lvl = (entry[0] as Number).toInt()
      val iid = entry[1]?.toString()
      val diff = (entry[2] as Number).toDouble()
      val mech = entry[3].toString()
      val boardIdx = (entry[4] as? Number)?.toInt()

      if (lvl != idx + 1) errors.add("Campaign order gap/mismatch at index $idx: got $lvl expected ${idx + 1} (id=$iid)")
      if (!seenLevels.add(lvl)) errors.add("Duplicate level number: $lvl (id=$iid)")
      if (iid != null && !seenItems.add(iid)) errors.add("Duplicate campaign item_id: $iid at level $lvl")
      if (diff < 0.0 || diff > 10.0) errors.add("Out-of-range difficulty $diff at level $lvl ($iid)")
      if (prevDiff >= 0.0 && diff + 1e-9 < prevDiff) errors.add("Difficulty dip at level $lvl ($iid): $diff < $prevDiff")
      prevDiff = diff

      if (mech !in validMechanics) {
        errors.add("Invalid mechanic '$mech' at level $lvl ($iid)")
        continue
      }
      mechCounts[mech] = (mechCounts[mech] ?: 0) + 1
      if (lvl <= 5 && mech != "letters") errors.add("Relaxed opening level $lvl <= 5 must use 'letters', got '$mech'")

      when (mech) {
        "letters", "rain", "hunter" -> {
          val item = if (iid != null) itemsById[iid] else null
          if (item == null) {
            errors.add("Level $lvl references missing/null item_id=$iid")
          } else {
            val prompt = item["prompt"]?.toString().orEmpty()
            val answer = item["answer"]?.toString().orEmpty()
            val type = item["type"]?.toString().orEmpty()
            if (arabicDigitRegex.containsMatchIn(prompt)) {
              errors.add("Dropped arithmetic item $iid leaked into campaign level $lvl")
            }
            if (mech != "letters" && type == "logic") {
              errors.add("Logic choice item $iid cannot use mechanic '$mech' at level $lvl")
            }
            if (mech == "hunter") {
              val len = normalizeArabic(answer).length
              if (len == 0 || len > 4) errors.add("Hunter answer len $len out of non-adjacent 4x4 bounds (1..4) on $iid at level $lvl")
            }
          }
        }
        "caravan" -> {
          if (boardIdx == null || boardIdx !in tashkeelRows.indices) {
            errors.add("Caravan level $lvl invalid board_index=$boardIdx")
          } else if (!seenCaravanBoards.add(boardIdx)) {
            errors.add("Caravan duplicate board_index=$boardIdx at level $lvl")
          }
        }
        "snake" -> {
          if (boardIdx == null || boardIdx !in rootPool.indices) {
            errors.add("Snake level $lvl invalid board_index=$boardIdx")
          } else {
            val rf = rootPool[boardIdx]
            val rootStr = rf["root"]?.toString().orEmpty()
            @Suppress("UNCHECKED_CAST")
            val letters = (rf["letters"] as? List<Any?>)?.map { it.toString() }.orEmpty()
            @Suppress("UNCHECKED_CAST")
            val derived = (rf["derived_words"] as? List<Any?>)?.map { it.toString() }.orEmpty()
            @Suppress("UNCHECKED_CAST")
            val decoys = (rf["decoys"] as? List<Any?>)?.map { it.toString() }.orEmpty()
            val cleanRoot = normalizeArabic(rootStr.replace("-", ""))
            val cleanLetters = letters.joinToString("") { normalizeArabic(it) }
            if (letters.size < 3 || cleanRoot != cleanLetters) {
              errors.add("Snake level $lvl (root-$boardIdx) root '$rootStr' mismatches letters=$letters")
            }
            fun isDerived(word: String): Boolean {
              val stripped = word.replace(Regex("[\\u064B-\\u065F\\u0670\\u0640\\u200B-\\u200F\\uFEFF\\s]"), "")
              var rIdx = 0
              for (wc in stripped) {
                if (rIdx >= letters.size) break
                val rc = letters[rIdx].firstOrNull() ?: continue
                val nwc = normalizeArabic(wc.toString()).firstOrNull()
                val nrc = normalizeArabic(rc.toString()).firstOrNull()
                val match = (nwc == nrc) ||
                  (rc in "أإآااءؤئ" && wc in "أإآااءؤئ") ||
                  (rIdx > 0 && rc in "وياى" && wc in "وياى")
                if (match) rIdx++
              }
              return rIdx == letters.size
            }
            val allNorm = (derived + decoys).map { normalizeArabic(it) }
            if (allNorm.distinct().size != allNorm.size) {
              errors.add("Snake level $lvl (root-$boardIdx) contains duplicate words on board")
            }
            if (derived.size < 3 || decoys.isEmpty() || derived.any { it in decoys }) {
              errors.add("Snake board $boardIdx invalid derived/decoys")
            }
            val badDerived = derived.filterNot { isDerived(it) }
            if (badDerived.isNotEmpty()) {
              errors.add("Snake level $lvl (root-$boardIdx, root=$rootStr) has non-matching derived_words: $badDerived")
            }
            val badDecoys = decoys.filter { isDerived(it) }
            if (badDecoys.isNotEmpty()) {
              errors.add("Snake level $lvl (root-$boardIdx, root=$rootStr) has decoy matching root: $badDecoys")
            }
          }
        }
      }
    }

    for ((id, item) in itemsById) {
      val type = item["type"]?.toString().orEmpty()
      val prompt = item["prompt"]?.toString().orEmpty()
      val answer = item["answer"]?.toString().orEmpty()
      if (prompt.isBlank() || answer.isBlank()) {
        errors.add("Empty prompt or answer on id=$id")
        continue
      }
      when (type) {
        "complete_proverb", "synonym", "opposite" -> {
          val normAns = normalizeArabic(answer)
          val normLet = normalizeArabic(item["letters"]?.toString().orEmpty())
          if (normAns.isEmpty()) {
            errors.add("Normalized answer length 0 on id=$id")
            continue
          }
          val ansCounts = normAns.groupingBy { it }.eachCount()
          val letCounts = normLet.groupingBy { it }.eachCount()
          for ((ch, need) in ansCounts) {
            val have = letCounts[ch] ?: 0
            if (have < need) errors.add("Missing letter '$ch' on id=$id (need $need, have $have)")
          }
          if (normLet.length != normAns.length + 3) {
            errors.add("Letters length ${normLet.length} != answer+3 (${normAns.length + 3}) on id=$id")
          }
        }
        "logic" -> {
          @Suppress("UNCHECKED_CAST")
          val opts = (item["options"] as? List<Any?>)?.map { it.toString() }.orEmpty()
          if (answer !in opts || opts.distinct().size != opts.size || opts.size < 2) {
            errors.add("Invalid logic options on id=$id: answer=$answer options=$opts")
          }
        }
        else -> errors.add("Unknown type '$type' on id=$id")
      }
    }

    if (errors.isNotEmpty()) {
      throw GradleException("validateLabeebCatalog FAILED (${errors.size} errors):\n" + errors.joinToString("\n"))
    }
    logger.lifecycle("validateLabeebCatalog v4 PASS: ${levels.size}/${declaredCount} verified campaign levels across mechanics $mechCounts (library=${itemsById.size}, wrd=$wrdCount, tashkeel=${tashkeelRows.size}).")
  }
}

tasks.named("preBuild") {
  dependsOn("validateLabeebCatalog")
}

