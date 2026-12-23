package app.hammock.data.remote.igdb

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class IgdbGameDto(
    val id: Long,
    val name: String? = null,
    val cover: IgdbCoverDto? = null,
    /** Unix seconds. */
    @SerialName("first_release_date") val firstReleaseDate: Long? = null,
    val genres: List<IgdbNamedDto> = emptyList(),
    val summary: String? = null,
    /** Platform ids; see [igdbIds]. */
    val platforms: List<Long> = emptyList(),
    @SerialName("total_rating_count") val ratingCount: Int = 0,
    /** Follows before release. */
    val hypes: Int = 0,
    @SerialName("involved_companies") val involvedCompanies: List<IgdbInvolvedCompanyDto> = emptyList(),
    /** Only when asked for; see [IgdbQueries.similar]. */
    @SerialName("similar_games") val similarGames: List<IgdbGameDto> = emptyList()
)

/** How long players took to finish a game, in seconds: the story alone, and with some extras. */
@Serializable
data class IgdbTimeToBeatDto(val hastily: Long? = null, val normally: Long? = null)

@Serializable
data class IgdbCoverDto(@SerialName("image_id") val imageId: String? = null)

@Serializable
data class IgdbNamedDto(val id: Long = 0, val name: String? = null)

@Serializable
data class IgdbInvolvedCompanyDto(val company: IgdbNamedDto? = null, val developer: Boolean = false)

@Serializable
data class TwitchTokenDto(
    @SerialName("access_token") val accessToken: String,
    /** Seconds until the token expires. */
    @SerialName("expires_in") val expiresIn: Long,
    @SerialName("token_type") val tokenType: String? = null
)
