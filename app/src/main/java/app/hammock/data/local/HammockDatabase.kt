package app.hammock.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * A movie and a show can share a TMDB number, so a title is now unique by type as well. Only the
 * index changes: no row is touched, and the stricter old index means none can conflict.
 */
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP INDEX IF EXISTS `index_media_items_source_externalId`")
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_media_items_source_externalId_type` " +
                "ON `media_items` (`source`, `externalId`, `type`)"
        )
    }
}

/**
 * Schema history is exported to app/schemas. After the first release, every version bump needs a
 * real Migration (and a migration test); destructive migration is never used in release builds.
 */
@Database(
    entities = [
        MediaItemEntity::class,
        ListEntity::class,
        ListItemCrossRef::class,
        ProgressEntity::class,
        TvEpisodeEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class HammockDatabase : RoomDatabase() {
    abstract fun mediaItemDao(): MediaItemDao
    abstract fun listDao(): ListDao
    abstract fun progressDao(): ProgressDao
    abstract fun tvEpisodeDao(): TvEpisodeDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val NAME = "hammock.db"

        /** Every migration, oldest first. */
        val MIGRATIONS = arrayOf(MIGRATION_1_2)
    }
}
