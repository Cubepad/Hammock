package app.hammock.data.remote.openlibrary

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** Open Library. No key; requests carry a descriptive User-Agent (see the network module). */
interface OpenLibraryApi {
    @GET("search.json")
    suspend fun search(
        @Query("q") query: String,
        @Query("fields") fields: String = SEARCH_FIELDS,
        @Query("limit") limit: Int = 20
    ): OpenLibrarySearchDto

    /** Works people are reading and saving this week; each entry has the search fields. */
    @GET("trending/weekly.json")
    suspend fun trendingWeekly(@Query("limit") limit: Int = 20): OpenLibraryTrendingDto

    @GET("works/{id}.json")
    suspend fun work(@Path("id") workId: String): OpenLibraryWorkDto

    companion object {
        const val BASE_URL = "https://openlibrary.org/"
        const val SEARCH_FIELDS =
            "key,title,author_name,first_publish_year,cover_i,isbn,number_of_pages_median,readinglog_count"
    }
}
