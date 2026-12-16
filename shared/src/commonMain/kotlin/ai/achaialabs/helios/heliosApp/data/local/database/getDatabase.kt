package ai.achaialabs.helios.heliosApp.data.local.database

import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

expect fun getDatabaseBuilder(): RoomDatabase.Builder<PromptDatabase>

fun getDatabase(
    builder: RoomDatabase.Builder<PromptDatabase>
): PromptDatabase {
    return builder
        // Real migrations first; the destructive fallback only covers very old versions.
        .addMigrations(*ALL_MIGRATIONS)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
}