package app.hammock.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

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
    version = 1,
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
    }
}
