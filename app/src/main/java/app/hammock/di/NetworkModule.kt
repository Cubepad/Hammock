package app.hammock.di

import app.hammock.BuildConfig
import app.hammock.data.remote.ApiCredentials
import app.hammock.data.remote.BearerTokenInterceptor
import app.hammock.data.remote.UserAgentInterceptor
import app.hammock.data.remote.igdb.IgdbApi
import app.hammock.data.remote.igdb.MinIntervalInterceptor
import app.hammock.data.remote.igdb.TwitchAuthApi
import app.hammock.data.remote.openlibrary.OpenLibraryApi
import app.hammock.data.remote.tmdb.TmdbApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun json(): Json = networkJson

    @Provides
    @Singleton
    fun credentials(): ApiCredentials = ApiCredentials(
        tmdbReadAccessToken = BuildConfig.TMDB_READ_ACCESS_TOKEN,
        igdbClientId = BuildConfig.IGDB_CLIENT_ID,
        igdbClientSecret = BuildConfig.IGDB_CLIENT_SECRET,
        contactEmail = BuildConfig.OPEN_LIBRARY_CONTACT_EMAIL
    )

    /** Shared base client (connection pool, timeouts). No logging interceptor: headers carry secrets. */
    @Provides
    @Singleton
    fun okHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun tmdbApi(base: OkHttpClient, json: Json, credentials: ApiCredentials): TmdbApi =
        retrofit(
            TmdbApi.BASE_URL,
            base.newBuilder().addInterceptor(BearerTokenInterceptor(credentials.tmdbReadAccessToken)).build(),
            json
        )
            .create(TmdbApi::class.java)

    @Provides
    @Singleton
    fun igdbApi(base: OkHttpClient, json: Json): IgdbApi = retrofit(
        IgdbApi.BASE_URL,
        base.newBuilder().addInterceptor(MinIntervalInterceptor(MinIntervalInterceptor.IGDB_INTERVAL_NANOS)).build(),
        json
    ).create(IgdbApi::class.java)

    @Provides
    @Singleton
    fun twitchAuthApi(base: OkHttpClient, json: Json): TwitchAuthApi =
        retrofit(TwitchAuthApi.BASE_URL, base, json).create(TwitchAuthApi::class.java)

    @Provides
    @Singleton
    fun openLibraryApi(base: OkHttpClient, json: Json, credentials: ApiCredentials): OpenLibraryApi = retrofit(
        OpenLibraryApi.BASE_URL,
        base.newBuilder().addInterceptor(
            UserAgentInterceptor(BuildConfig.VERSION_NAME, credentials.contactEmail)
        ).build(),
        json
    ).create(OpenLibraryApi::class.java)

    fun retrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val networkJson = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }
}
