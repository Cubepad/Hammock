package app.hammock.data.remote.igdb

import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

/** IGDB API v4. Bodies are Apicalypse queries; see [IgdbQueries]. */
interface IgdbApi {
    @POST("games")
    suspend fun games(
        @Header("Client-ID") clientId: String,
        @Header("Authorization") authorization: String,
        @Body query: RequestBody
    ): List<IgdbGameDto>

    @POST("game_time_to_beats")
    suspend fun timesToBeat(
        @Header("Client-ID") clientId: String,
        @Header("Authorization") authorization: String,
        @Body query: RequestBody
    ): List<IgdbTimeToBeatDto>

    companion object {
        const val BASE_URL = "https://api.igdb.com/v4/"
    }
}

/** Twitch client-credentials flow, which issues IGDB app access tokens. */
interface TwitchAuthApi {
    @POST("oauth2/token")
    suspend fun token(
        @Query("client_id") clientId: String,
        @Query("client_secret") clientSecret: String,
        @Query("grant_type") grantType: String = "client_credentials"
    ): TwitchTokenDto

    companion object {
        const val BASE_URL = "https://id.twitch.tv/"
    }
}

object IgdbQueries {
    private const val FIELDS =
        "name,cover.image_id,first_release_date,genres.name,summary,platforms,total_rating_count,hypes," +
            "involved_companies.company.name,involved_companies.developer"

    /** Games matching [text], on at least one of [platformIds] when there are any. */
    fun search(text: String, platformIds: List<Long> = emptyList(), limit: Int = 20): String {
        val where = if (platformIds.isEmpty()) "" else " where platforms = (${platformIds.joinToString(",")});"
        return "search \"${escape(text)}\"; fields $FIELDS;$where limit $limit;"
    }

    fun byId(id: Long): String = "fields $FIELDS; where id = $id; limit 1;"

    fun timeToBeat(id: Long): String = "fields hastily,normally; where game_id = $id; limit 1;"

    /** The games IGDB lists as similar to [id], each with enough to show and save it. */
    fun similar(id: Long): String =
        "fields ${FIELDS.split(',').joinToString(",") { "similar_games.$it" }}; where id = $id; limit 1;"

    /**
     * Games released between [sinceEpochSeconds] and [nowEpochSeconds], most anticipated first
     * (IGDB's "hypes" count follows before release). Editions and ports are left out.
     */
    fun popular(sinceEpochSeconds: Long, nowEpochSeconds: Long, limit: Int = 20): String =
        "fields $FIELDS; where first_release_date > $sinceEpochSeconds & first_release_date < $nowEpochSeconds" +
            " & cover != null & version_parent = null; sort hypes desc; limit $limit;"

    /** Apicalypse strings are double-quoted; strip characters that would end the string or statement. */
    internal fun escape(text: String): String = text.replace("\\", " ").replace("\"", " ").replace(";", " ").trim()
}
