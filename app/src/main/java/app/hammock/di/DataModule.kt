package app.hammock.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import app.hammock.R
import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.igdb.DataStoreIgdbTokenStore
import app.hammock.data.remote.igdb.IgdbTokenStore
import app.hammock.data.repository.DefaultListNames
import app.hammock.data.repository.RecentSearchStore
import app.hammock.data.repository.RecentSearchesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Qualifier
import javax.inject.Singleton

/** DataStore for network credentials state (the IGDB token), kept apart from user settings. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AuthDataStore

/** DataStore for per-list view settings (filters, sort, layout). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ListPrefsDataStore

/** The dispatcher for CPU work off the main thread (JSON for export and import); tests swap it. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class WorkDispatcher

/** DataStore for app settings: theme, wallpaper colour, release alerts. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SettingsDataStore

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @WorkDispatcher
    fun workDispatcher(): kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default

    @Provides
    @Singleton
    @SettingsDataStore
    fun settingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

    @Provides
    @Singleton
    @ListPrefsDataStore
    fun listPrefsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("list_prefs") }

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): HammockDatabase =
        // No destructive fallback: every schema change after the first release ships a Migration.
        Room.databaseBuilder(context, HammockDatabase::class.java, HammockDatabase.NAME)
            .addMigrations(*HammockDatabase.MIGRATIONS)
            .build()

    @Provides
    @Singleton
    fun clock(): Clock = Clock.systemDefaultZone()

    @Provides
    @Singleton
    @AuthDataStore
    fun authDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("auth") }

    @Provides
    @Singleton
    fun igdbTokenStore(@AuthDataStore dataStore: DataStore<Preferences>): IgdbTokenStore =
        DataStoreIgdbTokenStore(dataStore)

    @Provides
    fun defaultListNames(@ApplicationContext context: Context): DefaultListNames = object : DefaultListNames {
        override val wantTo: String get() = context.getString(R.string.default_list_want_to)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DataSourceModule {
    @Binds
    abstract fun recentSearchStore(impl: RecentSearchesRepository): RecentSearchStore

    @Binds
    abstract fun releaseNotifier(
        impl: app.hammock.data.alerts.AndroidReleaseNotifier
    ): app.hammock.data.alerts.ReleaseNotifier

    @Binds
    abstract fun documentFiles(
        impl: app.hammock.data.backup.ContentResolverDocumentFiles
    ): app.hammock.data.backup.DocumentFiles

    @Binds
    abstract fun tmdb(
        impl: app.hammock.data.remote.tmdb.TmdbRemoteDataSource
    ): app.hammock.data.remote.tmdb.TmdbDataSource

    @Binds
    abstract fun igdb(
        impl: app.hammock.data.remote.igdb.IgdbRemoteDataSource
    ): app.hammock.data.remote.igdb.IgdbDataSource

    @Binds
    abstract fun openLibrary(
        impl: app.hammock.data.remote.openlibrary.OpenLibraryRemoteDataSource
    ): app.hammock.data.remote.openlibrary.OpenLibraryDataSource
}
