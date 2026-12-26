package com.egyphs.labeeb.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "level_progress")
data class LevelProgressEntity(
  @PrimaryKey val levelId: Int,
  val solved: Boolean = false,
  val stars: Int = 0,
  val bestHintCount: Int = 0,
  val attempts: Int = 0,
  val solvedAt: Long = 0L,
  val solvedByLabeeb: Boolean = false,
  val inProgressJson: String = ""
)

@Entity(tableName = "daily_completions")
data class DailyCompletionEntity(
  @PrimaryKey val dateKey: String,
  val levelId: Int,
  val rewardEarned: Int,
  val completedAt: Long
)

@Entity(tableName = "milestone_claims")
data class MilestoneClaimEntity(
  @PrimaryKey val milestoneNumber: Int,
  val bonusCoins: Int,
  val claimedAt: Long
)

@Entity(tableName = "arcade_scores")
data class ArcadeScoreEntity(
  @PrimaryKey val modeId: String,
  val highScore: Int = 0,
  val bestStreak: Int = 0,
  val gamesPlayed: Int = 0,
  val lastPlayedAt: Long = 0L
)

@Dao
interface LabeebDao {
  @Query("SELECT * FROM level_progress")
  fun observeAllProgress(): Flow<List<LevelProgressEntity>>

  @Query("SELECT * FROM level_progress WHERE levelId = :levelId")
  suspend fun getProgress(levelId: Int): LevelProgressEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProgress(entity: LevelProgressEntity)

  @Query("UPDATE level_progress SET inProgressJson = :json WHERE levelId = :levelId")
  suspend fun updateInProgressJson(levelId: Int, json: String)

  @Query("SELECT * FROM daily_completions ORDER BY completedAt DESC")
  fun observeDailyCompletions(): Flow<List<DailyCompletionEntity>>

  @Query("SELECT * FROM daily_completions WHERE dateKey = :dateKey")
  suspend fun getDailyCompletion(dateKey: String): DailyCompletionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDailyCompletion(entity: DailyCompletionEntity)

  @Query("SELECT * FROM milestone_claims")
  fun observeMilestoneClaims(): Flow<List<MilestoneClaimEntity>>

  @Query("SELECT * FROM milestone_claims WHERE milestoneNumber = :milestone")
  suspend fun getMilestoneClaim(milestone: Int): MilestoneClaimEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertMilestoneClaim(entity: MilestoneClaimEntity): Long

  @Query("SELECT * FROM arcade_scores")
  fun observeArcadeScores(): Flow<List<ArcadeScoreEntity>>

  @Query("SELECT * FROM arcade_scores WHERE modeId = :modeId")
  suspend fun getArcadeScore(modeId: String): ArcadeScoreEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertArcadeScore(entity: ArcadeScoreEntity)
}

@Database(
  entities = [
    LevelProgressEntity::class,
    DailyCompletionEntity::class,
    MilestoneClaimEntity::class,
    ArcadeScoreEntity::class
  ],
  version = 3,
  exportSchema = false
)
abstract class LabeebDatabase : RoomDatabase() {
  abstract fun labeebDao(): LabeebDao

  companion object {
    /**
     * Non-destructive migration 1 -> 2: preserves every player's solved levels, stars,
     * attempts, daily completions, milestone chests, and arcade high scores while adding
     * assisted-solve tracking (`solvedByLabeeb`) and saved in-progress state (`inProgressJson`).
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE level_progress ADD COLUMN solvedByLabeeb INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE level_progress ADD COLUMN inProgressJson TEXT NOT NULL DEFAULT ''")
      }
    }

    /**
     * Non-destructive migration 2 -> 3 (P0):
     * Maps the old 180 campaign levels onto the new 737-level campaign by exact position `N`
     * (accounting for the v2 `id -> display_number` bijection so level position N keeps its
     * completion, stars, attempts, assisted-solve status, and saved progress for new level N,
     * while levels 181..737 start fresh). Daily completions, milestone claims, and all arcade
     * score rows (including hidden modes) are preserved untouched.
     */
    private val V2_ID_TO_DISPLAY_SQL = """
      CASE levelId
        WHEN 32 THEN 50 WHEN 33 THEN 32 WHEN 34 THEN 33 WHEN 35 THEN 34 WHEN 36 THEN 35
        WHEN 37 THEN 36 WHEN 38 THEN 37 WHEN 39 THEN 38 WHEN 40 THEN 39 WHEN 41 THEN 40
        WHEN 42 THEN 41 WHEN 43 THEN 42 WHEN 44 THEN 43 WHEN 45 THEN 44 WHEN 46 THEN 45
        WHEN 47 THEN 46 WHEN 48 THEN 47 WHEN 49 THEN 48 WHEN 50 THEN 73 WHEN 51 THEN 49
        WHEN 52 THEN 51 WHEN 53 THEN 52 WHEN 54 THEN 53 WHEN 55 THEN 54 WHEN 56 THEN 55
        WHEN 57 THEN 56 WHEN 58 THEN 57 WHEN 59 THEN 58 WHEN 60 THEN 59 WHEN 61 THEN 70
        WHEN 62 THEN 60 WHEN 63 THEN 61 WHEN 64 THEN 62 WHEN 65 THEN 63 WHEN 66 THEN 64
        WHEN 67 THEN 65 WHEN 68 THEN 66 WHEN 69 THEN 67 WHEN 70 THEN 68 WHEN 72 THEN 69
        WHEN 73 THEN 72 WHEN 78 THEN 95 WHEN 79 THEN 78 WHEN 80 THEN 98 WHEN 81 THEN 79
        WHEN 82 THEN 80 WHEN 83 THEN 81 WHEN 84 THEN 82 WHEN 85 THEN 123 WHEN 86 THEN 83
        WHEN 87 THEN 84 WHEN 88 THEN 85 WHEN 89 THEN 86 WHEN 90 THEN 87 WHEN 91 THEN 109
        WHEN 92 THEN 99 WHEN 93 THEN 88 WHEN 94 THEN 96 WHEN 95 THEN 89 WHEN 96 THEN 90
        WHEN 97 THEN 91 WHEN 98 THEN 92 WHEN 99 THEN 93 WHEN 100 THEN 94 WHEN 101 THEN 97
        WHEN 102 THEN 100 WHEN 103 THEN 101 WHEN 104 THEN 102 WHEN 105 THEN 103 WHEN 106 THEN 104
        WHEN 107 THEN 105 WHEN 108 THEN 121 WHEN 109 THEN 106 WHEN 110 THEN 107 WHEN 111 THEN 108
        WHEN 112 THEN 110 WHEN 113 THEN 111 WHEN 114 THEN 112 WHEN 115 THEN 113 WHEN 116 THEN 114
        WHEN 117 THEN 148 WHEN 118 THEN 115 WHEN 119 THEN 116 WHEN 120 THEN 117 WHEN 121 THEN 118
        WHEN 122 THEN 119 WHEN 123 THEN 120 WHEN 124 THEN 122 WHEN 125 THEN 141 WHEN 126 THEN 124
        WHEN 127 THEN 125 WHEN 128 THEN 126 WHEN 129 THEN 127 WHEN 130 THEN 147 WHEN 131 THEN 128
        WHEN 132 THEN 129 WHEN 133 THEN 130 WHEN 134 THEN 131 WHEN 135 THEN 132 WHEN 136 THEN 133
        WHEN 137 THEN 134 WHEN 138 THEN 135 WHEN 139 THEN 136 WHEN 140 THEN 137 WHEN 141 THEN 152
        WHEN 142 THEN 138 WHEN 143 THEN 139 WHEN 144 THEN 140 WHEN 145 THEN 142 WHEN 146 THEN 143
        WHEN 147 THEN 144 WHEN 148 THEN 145 WHEN 149 THEN 146 WHEN 150 THEN 149 WHEN 151 THEN 150
        WHEN 152 THEN 173 WHEN 153 THEN 151 WHEN 154 THEN 153 WHEN 155 THEN 154 WHEN 156 THEN 155
        WHEN 157 THEN 156 WHEN 158 THEN 157 WHEN 159 THEN 158 WHEN 160 THEN 159 WHEN 161 THEN 160
        WHEN 162 THEN 161 WHEN 163 THEN 162 WHEN 164 THEN 163 WHEN 165 THEN 164 WHEN 166 THEN 165
        WHEN 167 THEN 166 WHEN 168 THEN 167 WHEN 169 THEN 168 WHEN 170 THEN 169 WHEN 171 THEN 170
        WHEN 172 THEN 171 WHEN 173 THEN 172 WHEN 176 THEN 177 WHEN 177 THEN 176
        ELSE levelId
      END
    """.trimIndent()

    val MIGRATION_2_3 = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS level_progress_v3 (
            levelId INTEGER NOT NULL PRIMARY KEY,
            solved INTEGER NOT NULL,
            stars INTEGER NOT NULL,
            bestHintCount INTEGER NOT NULL,
            attempts INTEGER NOT NULL,
            solvedAt INTEGER NOT NULL,
            solvedByLabeeb INTEGER NOT NULL DEFAULT 0,
            inProgressJson TEXT NOT NULL DEFAULT ''
          )
          """.trimIndent()
        )
        db.execSQL(
          """
          INSERT OR REPLACE INTO level_progress_v3
            (levelId, solved, stars, bestHintCount, attempts, solvedAt, solvedByLabeeb, inProgressJson)
          SELECT
            $V2_ID_TO_DISPLAY_SQL,
            solved, stars, bestHintCount, attempts, solvedAt, solvedByLabeeb, inProgressJson
          FROM level_progress
          WHERE levelId BETWEEN 1 AND 180
          """.trimIndent()
        )
        db.execSQL("DROP TABLE level_progress")
        db.execSQL("ALTER TABLE level_progress_v3 RENAME TO level_progress")
        db.execSQL("UPDATE daily_completions SET levelId = $V2_ID_TO_DISPLAY_SQL WHERE levelId BETWEEN 1 AND 180")
      }
    }
  }
}
