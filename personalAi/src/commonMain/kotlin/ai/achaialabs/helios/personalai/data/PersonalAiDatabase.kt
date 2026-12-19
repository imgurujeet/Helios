package ai.achaialabs.helios.personalai.data

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.Upsert
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow

/**
 * Personal AI keeps its own database ("helios_personal_ai.db"), separate from
 * the prompt library cache, so personal data never mixes with (or is wiped by)
 * library cache migrations, and can be deleted on its own.
 */
@Database(
    entities = [ContextItemEntity::class, PersonalAiSettingsEntity::class],
    version = 1,
    exportSchema = true
)
@ConstructedBy(PersonalAiDatabaseConstructor::class)
abstract class PersonalAiDatabase : RoomDatabase() {
    abstract fun contextDao(): ContextDao
    abstract fun settingsDao(): SettingsDao
}

@Suppress("KotlinNoActualForExpect")
expect object PersonalAiDatabaseConstructor : RoomDatabaseConstructor<PersonalAiDatabase> {
    override fun initialize(): PersonalAiDatabase
}

const val PERSONAL_AI_DB_NAME = "helios_personal_ai.db"

fun buildPersonalAiDatabase(builder: RoomDatabase.Builder<PersonalAiDatabase>): PersonalAiDatabase =
    builder
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

@Entity(tableName = "context_items")
data class ContextItemEntity(
    @PrimaryKey val id: String,
    val category: String,
    val label: String,
    val value: String,
    val source: String,
    val enabled: Boolean,
    val pendingReview: Boolean,
    val updatedAt: Long,
    val deleted: Boolean,
    val syncedAt: Long?
)

/** Single row (id = 0). Sets are stored as comma-separated enum names. */
@Entity(tableName = "settings")
data class PersonalAiSettingsEntity(
    @PrimaryKey val id: Int = 0,
    val engineMode: String,
    val autoUpdate: Boolean,
    val cloudBackup: Boolean,
    val onlineConsentGiven: Boolean,
    val disabledCategories: String,
    val connectedSources: String,
    val lastSourceRefresh: Long,
    val lastCloudPull: Long
)

@Dao
interface ContextDao {
    @Query("SELECT * FROM context_items WHERE deleted = 0 ORDER BY pendingReview DESC, updatedAt DESC")
    fun observeVisible(): Flow<List<ContextItemEntity>>

    @Query("SELECT * FROM context_items WHERE deleted = 0")
    suspend fun getVisible(): List<ContextItemEntity>

    @Query("SELECT * FROM context_items WHERE id = :id")
    suspend fun get(id: String): ContextItemEntity?

    @Query("SELECT * FROM context_items WHERE syncedAt IS NULL OR syncedAt < updatedAt")
    suspend fun getUnsynced(): List<ContextItemEntity>

    @Upsert
    suspend fun upsert(items: List<ContextItemEntity>)

    @Query("UPDATE context_items SET syncedAt = :syncedAt WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>, syncedAt: Long)

    /** Removes tombstones once the cloud knows about them (or when backup is off). */
    @Query("DELETE FROM context_items WHERE deleted = 1 AND (syncedAt IS NOT NULL AND syncedAt >= updatedAt)")
    suspend fun purgeSyncedTombstones()

    @Query("DELETE FROM context_items WHERE deleted = 1")
    suspend fun purgeAllTombstones()

    @Query("DELETE FROM context_items")
    suspend fun deleteAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 0")
    fun observe(): Flow<PersonalAiSettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = 0")
    suspend fun get(): PersonalAiSettingsEntity?

    @Upsert
    suspend fun upsert(settings: PersonalAiSettingsEntity)
}
