package app.hammock.data.remote.openlibrary

import app.hammock.data.remote.NetworkResult
import app.hammock.data.remote.safeApiCall
import app.hammock.domain.model.MediaMetadata
import javax.inject.Inject

interface OpenLibraryDataSource {
    suspend fun search(query: String): NetworkResult<List<MediaMetadata>>
    suspend fun work(id: String): NetworkResult<MediaMetadata>

    /** Books trending this week. */
    suspend fun trending(): NetworkResult<List<MediaMetadata>>
}

class OpenLibraryRemoteDataSource @Inject constructor(private val api: OpenLibraryApi) : OpenLibraryDataSource {
    override suspend fun search(query: String) = safeApiCall { api.search(query).docs.mapNotNull { it.toMetadata() } }

    override suspend fun work(id: String) = safeApiCall { api.work(id).toMetadata() }

    override suspend fun trending() = safeApiCall { api.trendingWeekly().works.mapNotNull { it.toMetadata() } }
}
