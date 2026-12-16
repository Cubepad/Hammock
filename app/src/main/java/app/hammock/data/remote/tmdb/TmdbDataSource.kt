package app.hammock.data.remote.tmdb

import app.hammock.data.remote.ApiCredentials
import app.hammock.data.remote.NetworkResult
import app.hammock.data.remote.map
import app.hammock.data.remote.safeApiCall
import app.hammock.domain.model.EpisodeMetadata
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.TitleExtras
import javax.inject.Inject

interface TmdbDataSource {
    suspend fun search(query: String): NetworkResult<List<MediaMetadata>>
    suspend fun movie(id: String): NetworkResult<MediaMetadata>

    /** This week's trending movies ([tv] false) or shows ([tv] true). */
    suspend fun trending(tv: Boolean): NetworkResult<List<MediaMetadata>>
    suspend fun tv(id: String): NetworkResult<TvShowDetails>
    suspend fun season(id: String, season: Int): NetworkResult<List<EpisodeMetadata>>

    /** The audience score and TMDB's recommendations for a movie ([tv] false) or show ([tv] true). */
    suspend fun extras(id: String, tv: Boolean): NetworkResult<TitleExtras>
}

class TmdbRemoteDataSource @Inject constructor(private val api: TmdbApi, private val credentials: ApiCredentials) :
    TmdbDataSource {

    override suspend fun search(query: String) = call { api.searchMulti(query).results.mapNotNull { it.toMetadata() } }

    override suspend fun trending(tv: Boolean) =
        call { api.trending(if (tv) "tv" else "movie").results.mapNotNull { it.toMetadata() } }

    override suspend fun movie(id: String): NetworkResult<MediaMetadata> {
        val numericId = id.toLongOrNull() ?: return NetworkResult.NotFound
        return call { api.movie(numericId).toMetadata() }
    }

    override suspend fun tv(id: String): NetworkResult<TvShowDetails> {
        val numericId = id.toLongOrNull() ?: return NetworkResult.NotFound
        return call { api.tv(numericId).toDetails() }
    }

    override suspend fun season(id: String, season: Int): NetworkResult<List<EpisodeMetadata>> {
        val numericId = id.toLongOrNull() ?: return NetworkResult.NotFound
        return call { api.season(numericId, season) }.map { it.toEpisodes() }
    }

    override suspend fun extras(id: String, tv: Boolean): NetworkResult<TitleExtras> {
        val numericId = id.toLongOrNull() ?: return NetworkResult.NotFound
        return call {
            if (tv) {
                api.tvWithRecommendations(
                    numericId
                ).toExtras()
            } else {
                api.movieWithRecommendations(numericId).toExtras()
            }
        }
    }

    private suspend fun <T> call(block: suspend () -> T): NetworkResult<T> {
        if (!credentials.hasTmdb) return NetworkResult.AuthError
        return safeApiCall(block)
    }
}
