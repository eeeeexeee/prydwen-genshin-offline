package com.prydwen.genshin.offline.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tier_list_entries")
data class TierListEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: String,
    val tier: String,
    val role: String,
    val slug: String,
    val name: String,
    val element: String,
    val rarity: Int,
    val weapon: String,
    val constellation: String,
    val tagsCsv: String,
    val isNew: Boolean,
    val imageUrl: String,
    val updatedAt: Long,
    val bossKey: String = "",
    val bossName: String = ""
)

data class BossSummaryRow(
    val bossKey: String,
    val bossName: String,
    val entryCount: Int,
    val updatedAt: Long
)

@Entity(tableName = "character_details")
data class CharacterDetailEntity(
    @PrimaryKey val slug: String,
    val name: String,
    val title: String,
    val element: String,
    val weapon: String,
    val rarity: Int,
    val constellationName: String,
    val birthday: String,
    val organization: String,
    val releaseDate: String,
    val lastUpdatedText: String,
    val imageUrl: String,
    val profileJson: String,
    val reviewJson: String,
    val buildJson: String,
    val statisticsJson: String,
    val teamsJson: String,
    val fetchedAt: Long,
    val isBundledSnapshot: Boolean
)

@Entity(tableName = "sync_meta")
data class SyncMetaEntity(
    @PrimaryKey val key: String,
    val lastUpdatedMillis: Long,
    val displayDate: String,
    val patchVersion: String,
    val isBundledSnapshot: Boolean,
    val lastError: String? = null
)

@Dao
interface PrydwenDao {
    @Query("SELECT * FROM tier_list_entries WHERE mode = :mode")
    fun observeTierList(mode: String): Flow<List<TierListEntryEntity>>

    @Query("SELECT * FROM tier_list_entries WHERE mode = :mode AND bossKey = :bossKey")
    fun observeTierListForBoss(mode: String, bossKey: String): Flow<List<TierListEntryEntity>>

    @Query("SELECT bossKey, bossName, COUNT(*) AS entryCount, MAX(updatedAt) AS updatedAt FROM tier_list_entries WHERE mode = 'stygian_onslaught' AND bossKey != '' GROUP BY bossKey ORDER BY updatedAt ASC")
    fun observeStygianBossSummaries(): Flow<List<BossSummaryRow>>

    @Query("SELECT * FROM tier_list_entries WHERE mode = :mode")
    suspend fun getTierList(mode: String): List<TierListEntryEntity>

    @Query("SELECT * FROM tier_list_entries WHERE slug = :slug")
    suspend fun getTierEntriesForSlug(slug: String): List<TierListEntryEntity>

    @Query("SELECT * FROM tier_list_entries WHERE mode = 'overall'")
    suspend fun getAllOverallEntries(): List<TierListEntryEntity>

    @Query("SELECT * FROM tier_list_entries WHERE imageUrl != ''")
    suspend fun getEntriesWithImages(): List<TierListEntryEntity>

    @Query("DELETE FROM tier_list_entries WHERE mode = :mode")
    suspend fun clearMode(mode: String)

    @Query("DELETE FROM tier_list_entries WHERE mode = :mode AND bossKey = :bossKey")
    suspend fun clearModeAndBoss(mode: String, bossKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTierEntries(entries: List<TierListEntryEntity>)

    @Query("SELECT COUNT(*) FROM tier_list_entries")
    suspend fun countTierEntries(): Int

    @Query("SELECT COUNT(*) FROM character_details")
    suspend fun countCharacters(): Int

    @Query("DELETE FROM character_details WHERE isBundledSnapshot = 0")
    suspend fun clearSyncedCharacters()

    @Query("SELECT * FROM character_details WHERE slug = :slug LIMIT 1")
    fun observeCharacter(slug: String): Flow<CharacterDetailEntity?>

    @Query("SELECT * FROM character_details WHERE slug = :slug LIMIT 1")
    suspend fun getCharacter(slug: String): CharacterDetailEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCharacter(entity: CharacterDetailEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCharacters(entities: List<CharacterDetailEntity>)

    @Query("SELECT * FROM sync_meta WHERE `key` = :key LIMIT 1")
    fun observeSyncMeta(key: String): Flow<SyncMetaEntity?>

    @Query("SELECT * FROM sync_meta WHERE `key` = :key LIMIT 1")
    suspend fun getSyncMeta(key: String): SyncMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncMeta(meta: SyncMetaEntity)
}

@Database(
    entities = [
        TierListEntryEntity::class,
        CharacterDetailEntity::class,
        SyncMetaEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class PrydwenDatabase : RoomDatabase() {
    abstract fun dao(): PrydwenDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tier_list_entries ADD COLUMN bossKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tier_list_entries ADD COLUMN bossName TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var INSTANCE: PrydwenDatabase? = null

        fun getInstance(context: Context): PrydwenDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PrydwenDatabase::class.java,
                    "prydwen_genshin_offline.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
