package app.hammock.data.remote.igdb

import app.hammock.data.remote.ApiCredentials
import app.hammock.data.remote.NetworkResult
import app.hammock.data.remote.getOrNull
import app.hammock.data.remote.safeApiCall
import app.hammock.domain.model.GamePlatform
import app.hammock.domain.model.MediaMetadata
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

interface IgdbDataSource {
    /** Games matching [query], on any of [platforms] when there are some. */
    suspend fun search(query: String, platforms: Set<GamePlatform> = emptySet()): NetworkResult<List<MediaMetadata>>
    suspend fun game(id: String): NetworkResult<MediaMetadata>

    /** Recent releases people have been waiting for. */
    suspend fun popular(): NetworkResult<List<MediaMetadata>>

    /** Games like this one. */
    suspend fun similar(id: String): NetworkResult<List<MediaMetadata>>
}

class IgdbRemoteDataSource @Inject constructor(
    private val api: IgdbApi,
    private val tokens: IgdbTokenProvider,
    private val credentials: ApiCredentials,
    private val clock: Clock
) : IgdbDataSource {

    override suspend fun search(query: String, platforms: Set<GamePlatform>): NetworkResult<List<MediaMetadata>> {
        val body = IgdbQueries.search(query, platforms.sorted().flatMap { it.igdbIds })
        return withToken { auth -> games(auth, body).mapNotNull { it.toMetadata() } }
    }

    override suspend fun popular(): NetworkResult<List<MediaMetadata>> {
        val now = clock.instant()
        val query = IgdbQueries.popular(now.minus(POPULAR_WINDOW).epochSecond, now.epochSecond)
        return withToken { auth -> games(auth, query).mapNotNull { it.toMetadata() } }
    }

    override suspend fun game(id: String): NetworkResult<MediaMetadata> {
        val numericId = id.toLongOrNull() ?: return NetworkResult.NotFound
        val result =
            withToken { auth -> games(auth, IgdbQueries.byId(numericId)).firstNotNullOfOrNull { it.toMetadata() } }
        return when (result) {
            is NetworkResult.Success -> result.data?.let {
                NetworkResult.Success(it.copy(runtimeMinutes = minutesToBeat(numericId)))
            } ?: NetworkResult.NotFound

            is NetworkResult.Failure -> result
        }
    }

    /** An extra on top of the details: when it can't be fetched the game simply goes without. */
    private suspend fun minutesToBeat(id: Long): Int? = withToken { auth ->
        api.timesToBeat(credentials.igdbClientId, auth, IgdbQueries.timeToBeat(id).toRequestBody(TEXT))
            .firstNotNullOfOrNull { it.toMinutes() }
    }.getOrNull()

    override suspend fun similar(id: String): NetworkResult<List<MediaMetadata>> {
        val numericId = id.toLongOrNull() ?: return NetworkResult.NotFound
        return withToken { auth ->
            games(auth, IgdbQueries.similar(numericId)).flatMap { it.similarGames }.mapNotNull { it.toMetadata() }
        }
    }

    private suspend fun games(authorization: String, query: String) =
        api.games(credentials.igdbClientId, authorization, query.toRequestBody(TEXT))

    /** Runs [block] with a valid token, refreshing it once if IGDB answers 401. */
    private suspend fun <T> withToken(block: suspend (authorization: String) -> T): NetworkResult<T> {
        val token = when (val t = tokens.token()) {
            is NetworkResult.Success -> t.data
            is NetworkResult.Failure -> return t
        }
        val first = safeApiCall { block("Bearer $token") }
        if (first != NetworkResult.AuthError) return first
        val fresh = when (val t = tokens.refresh(token)) {
            is NetworkResult.Success -> t.data
            is NetworkResult.Failure -> return t
        }
        return safeApiCall { block("Bearer $fresh") }
    }

    private companion object {
        val TEXT = "text/plain".toMediaType()
        val POPULAR_WINDOW: Duration = Duration.ofDays(120)
    }
}
