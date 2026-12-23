package app.hammock.data.remote.tmdb

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** TMDB API v3. The v4 read access token is added as a Bearer header by the client's interceptor. */
interface TmdbApi {
    @GET("search/multi")
    suspend fun searchMulti(
        @Query("query") query: String,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("page") page: Int = 1
    ): TmdbPageDto<TmdbMultiResultDto>

    /** This week's trending titles of one kind: "movie" or "tv". */
    @GET("trending/{kind}/week")
    suspend fun trending(@Path("kind") kind: String): TmdbPageDto<TmdbMultiResultDto>

    @GET("movie/{id}")
    suspend fun movie(@Path("id") id: Long): TmdbMovieDto

    @GET("tv/{id}")
    suspend fun tv(@Path("id") id: Long): TmdbTvDto

    /** A movie with TMDB's recommendations for it, in one call. */
    @GET("movie/{id}?append_to_response=recommendations")
    suspend fun movieWithRecommendations(@Path("id") id: Long): TmdbMovieDto

    @GET("tv/{id}?append_to_response=recommendations")
    suspend fun tvWithRecommendations(@Path("id") id: Long): TmdbTvDto

    /** Every movie in a series, such as "The Avengers Collection". */
    @GET("collection/{id}")
    suspend fun collection(@Path("id") id: Long): TmdbCollectionDto

    /** Movies or shows ("movie" or "tv") by a production company or on a network, most popular first. */
    @GET("discover/{kind}?sort_by=popularity.desc")
    suspend fun discover(
        @Path("kind") kind: String,
        @Query("with_companies") company: Long? = null,
        @Query("with_networks") network: Long? = null,
        @Query("page") page: Int = 1
    ): TmdbPageDto<TmdbMultiResultDto>

    @GET("tv/{id}/season/{season}")
    suspend fun season(@Path("id") id: Long, @Path("season") season: Int): TmdbSeasonDto

    companion object {
        const val BASE_URL = "https://api.themoviedb.org/3/"
    }
}
