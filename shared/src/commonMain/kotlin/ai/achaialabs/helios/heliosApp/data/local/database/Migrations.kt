package ai.achaialabs.helios.heliosApp.data.local.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * 14 -> 15: video guides + cache timestamps.
 *
 * A real migration (instead of the destructive fallback) keeps the signed-in user row,
 * liked/bookmarked prompts and the offline cache when people update the app.
 * Existing rows get cachedAt = 0, so the first cache cleanup treats them as stale
 * unless they are pinned (in a feed, liked or bookmarked).
 */
val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `prompts` ADD COLUMN `videoGuide` TEXT")
        connection.execSQL("ALTER TABLE `prompts` ADD COLUMN `cachedAt` INTEGER NOT NULL DEFAULT 0")
    }
}

/** 15 -> 16: carousel slides / design variants (`prompt_set` JSON). */
val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `prompts` ADD COLUMN `promptSet` TEXT")
    }
}

val ALL_MIGRATIONS = arrayOf(MIGRATION_14_15, MIGRATION_15_16)
