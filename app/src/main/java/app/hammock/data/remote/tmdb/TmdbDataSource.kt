package app.hammock.data.remote.tmdb

import app.hammock.data.remote.ApiCredentials
import app.hammock.data.remote.NetworkResult
import app.hammock.data.remote.getOrNull
import app.hammock.data.remote.map
import app.hammock.data.remote.safeApiCall
import app.hammock.domain.model.EpisodeMetadata
import app.hammock.domain.model.Maker
import app.hammock.domain.model.MakerKind
import app.hammock.domain.model.MakerWorks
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

    /** The audience score, TMDB's recommendations and the makers of a movie ([tv] false) or show ([tv] true). */
    suspend fun extras(id: String, tv: Boolean): NetworkResult<TitleExtras>

    /** One page of [maker]'s movies ([tv] false) or shows ([tv] true). */
    suspend fun works(maker: Maker, tv: Boolean, page: Int): NetworkResult<MakerWorks>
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
        if (tv) return call { api.tvWithRecommendations(numericId).toExtras() }
        return call {
            val movie = api.movieWithRecommendations(numericId)
            // The series is a second call, made only for movies that have one. Without it the rest still shows.
            val series = movie.collection?.let { safeApiCall { api.collection(it.id).toSeries() }.getOrNull() }
            movie.toExtras().copy(series = series.orEmpty())
        }
    }

    override suspend fun works(maker: Maker, tv: Boolean, page: Int): NetworkResult<MakerWorks> {
        val kind = if (tv) "tv" else "movie"
        return call {
            api.discover(
                kind = kind,
                company = maker.id.takeIf { maker.kind == MakerKind.STUDIO },
                network = maker.id.takeIf { maker.kind == MakerKind.NETWORK },
                page = page
            ).toWorks(kind)
        }
    }

    private suspend fun <T> call(block: suspend () -> T): NetworkResult<T> {
        if (!credentials.hasTmdb) return NetworkResult.AuthError
        return safeApiCall(block)
    }
}
