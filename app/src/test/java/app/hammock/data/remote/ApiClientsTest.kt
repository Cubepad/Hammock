package app.hammock.data.remote

import app.hammock.data.remote.igdb.IgdbApi
import app.hammock.data.remote.igdb.IgdbRemoteDataSource
import app.hammock.data.remote.igdb.IgdbTokenProvider
import app.hammock.data.remote.igdb.StoredToken
import app.hammock.data.remote.igdb.TwitchAuthApi
import app.hammock.data.remote.openlibrary.OpenLibraryApi
import app.hammock.data.remote.openlibrary.OpenLibraryRemoteDataSource
import app.hammock.data.remote.tmdb.TmdbApi
import app.hammock.data.remote.tmdb.TmdbRemoteDataSource
import app.hammock.di.NetworkModule
import app.hammock.domain.model.GamePlatform
import app.hammock.domain.model.Maker
import app.hammock.domain.model.MakerKind
import app.hammock.domain.model.MediaType
import app.hammock.testutil.InMemoryTokenStore
import app.hammock.testutil.MutableClock
import java.time.Duration
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Each client against a local MockWebServer: request shape, headers and typed failures. */
class ApiClientsTest {
    private lateinit var server: MockWebServer
    private val json = NetworkModule.networkJson
    private val credentials = ApiCredentials("tmdb-token", "igdb-client", "igdb-secret", "me@example.com")

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() = server.close()

    private fun ok(body: String) = MockResponse.Builder().code(200).body(body).build()
    private fun status(code: Int) = MockResponse.Builder().code(code).body("{}").build()

    private fun client(vararg interceptors: okhttp3.Interceptor) =
        OkHttpClient.Builder().apply { interceptors.forEach { addInterceptor(it) } }.build()

    private fun tmdb(creds: ApiCredentials = credentials) = TmdbRemoteDataSource(
        NetworkModule.retrofit(
            server.url("/3/").toString(),
            client(BearerTokenInterceptor(creds.tmdbReadAccessToken)),
            json
        )
            .create(TmdbApi::class.java),
        creds
    )

    // region TMDB

    @Test
    fun tmdbSearchSendsBearerTokenAndParses() = runTest {
        server.enqueue(ok(Fixtures.TMDB_MULTI))
        val result = tmdb().search("matrix")
        assertEquals(2, (result as NetworkResult.Success).data.size)
        val request = server.takeRequest()
        assertEquals("/3/search/multi", request.url.encodedPath)
        assertEquals("matrix", request.url.queryParameter("query"))
        assertEquals("false", request.url.queryParameter("include_adult"))
        assertEquals("Bearer tmdb-token", request.headers["Authorization"])
    }

    @Test
    fun tmdbTrendingAsksForOneKindThisWeek() = runTest {
        server.enqueue(ok(Fixtures.TMDB_MULTI))
        server.enqueue(ok(Fixtures.TMDB_MULTI))
        assertTrue(tmdb().trending(tv = false) is NetworkResult.Success)
        assertTrue(tmdb().trending(tv = true) is NetworkResult.Success)
        assertEquals("/3/trending/movie/week", server.takeRequest().url.encodedPath)
        assertEquals("/3/trending/tv/week", server.takeRequest().url.encodedPath)
    }

    @Test
    fun tmdbExtrasBringTheScoreAndRecommendationsInOneCall() = runTest {
        server.enqueue(ok(Fixtures.TMDB_MOVIE_EXTRAS))
        val extras = (tmdb().extras("603", tv = false) as NetworkResult.Success).data
        assertEquals(8.267, requireNotNull(extras.score), 0.0)
        assertEquals(listOf("The Matrix Reloaded", "Barely Seen"), extras.similar.map { it.title })
        // One vote isn't a rating.
        assertEquals(listOf(7.1, null), extras.similar.map { it.score })
        val url = server.takeRequest().url
        assertEquals("/3/movie/603", url.encodedPath)
        assertEquals("recommendations", url.queryParameter("append_to_response"))
        server.enqueue(ok(Fixtures.TMDB_TV))
        assertTrue(tmdb().extras("95396", tv = true) is NetworkResult.Success)
        assertEquals("/3/tv/95396", server.takeRequest().url.encodedPath)
    }

    @Test
    fun tmdbExtrasNameTheNetworkAndTheStudioOnce() = runTest {
        server.enqueue(ok(Fixtures.TMDB_TV_MAKERS))
        server.enqueue(ok(Fixtures.TMDB_TV_SAME_MAKER))
        server.enqueue(ok(Fixtures.TMDB_MOVIE))
        assertEquals(
            listOf(Maker(2739, "Disney+", MakerKind.NETWORK), Maker(420, "Marvel Studios", MakerKind.STUDIO)),
            (tmdb().extras("84958", tv = true) as NetworkResult.Success).data.makers
        )
        assertEquals(
            listOf(Maker(3268, "HBO", MakerKind.STUDIO)),
            (tmdb().extras("1", tv = true) as NetworkResult.Success).data.makers
        )
        assertEquals(
            listOf(Maker(79, "Village Roadshow Pictures", MakerKind.STUDIO)),
            (tmdb().extras("603", tv = false) as NetworkResult.Success).data.makers
        )
    }

    @Test
    fun tmdbWorksAskForACompanyOrANetworkAndTypeTheResults() = runTest {
        server.enqueue(ok(Fixtures.TMDB_DISCOVER_TV))
        server.enqueue(ok(Fixtures.TMDB_DISCOVER_TV))
        val works = tmdb().works(Maker(420, "Marvel Studios", MakerKind.STUDIO), tv = true, page = 2)
        with((works as NetworkResult.Success).data) {
            assertEquals(MediaType.TV, titles.single().type)
            assertEquals(41, total)
            assertEquals(2, page)
            assertTrue(hasMore)
        }
        val byStudio = server.takeRequest().url
        assertEquals("/3/discover/tv", byStudio.encodedPath)
        assertEquals("420", byStudio.queryParameter("with_companies"))
        assertEquals(null, byStudio.queryParameter("with_networks"))
        assertEquals("2", byStudio.queryParameter("page"))
        tmdb().works(Maker(2739, "Disney+", MakerKind.NETWORK), tv = true, page = 1)
        val byNetwork = server.takeRequest().url
        assertEquals("2739", byNetwork.queryParameter("with_networks"))
        assertEquals(null, byNetwork.queryParameter("with_companies"))
    }

    @Test
    fun tmdbSeasonPath() = runTest {
        server.enqueue(ok(Fixtures.TMDB_SEASON))
        val result = tmdb().season("95396", 1)
        assertEquals(2, (result as NetworkResult.Success).data.size)
        assertEquals("/3/tv/95396/season/1", server.takeRequest().url.encodedPath)
    }

    @Test
    fun httpStatusesBecomeTypedFailures() = runTest {
        val expected = mapOf(
            401 to NetworkResult.AuthError,
            404 to NetworkResult.NotFound,
            429 to NetworkResult.RateLimited,
            500 to NetworkResult.NetworkError
        )
        expected.forEach { (code, failure) ->
            server.enqueue(status(code))
            assertEquals("HTTP $code", failure, tmdb().movie("603"))
        }
    }

    @Test
    fun malformedJsonIsANetworkError() = runTest {
        server.enqueue(ok("{not json"))
        assertEquals(NetworkResult.NetworkError, tmdb().movie("603"))
    }

    @Test
    fun unreachableServerIsANetworkError() = runTest {
        val source = tmdb()
        server.close()
        assertEquals(NetworkResult.NetworkError, source.search("x"))
    }

    @Test
    fun missingTokenFailsWithoutCallingTheApi() = runTest {
        val result = tmdb(credentials.copy(tmdbReadAccessToken = "")).search("x")
        assertEquals(NetworkResult.AuthError, result)
        assertEquals(0, server.requestCount)
    }

    // endregion

    // region Open Library

    @Test
    fun openLibrarySendsUserAgentAndFields() = runTest {
        server.enqueue(ok(Fixtures.OL_SEARCH))
        val api = NetworkModule.retrofit(
            server.url("/").toString(),
            client(UserAgentInterceptor("1.0", "me@example.com")),
            json
        ).create(OpenLibraryApi::class.java)
        val result = OpenLibraryRemoteDataSource(api).search("lord of the rings")
        assertEquals(2, (result as NetworkResult.Success).data.size)
        val request = server.takeRequest()
        assertEquals("/search.json", request.url.encodedPath)
        assertEquals(OpenLibraryApi.SEARCH_FIELDS, request.url.queryParameter("fields"))
        assertEquals("20", request.url.queryParameter("limit"))
        val agent = requireNotNull(request.headers["User-Agent"])
        assertTrue(agent, agent.startsWith("Hammock/1.0") && agent.contains("me@example.com"))
    }

    @Test
    fun openLibraryTrendingReadsWorks() = runTest {
        server.enqueue(ok(Fixtures.OL_TRENDING))
        val api = NetworkModule.retrofit(server.url("/").toString(), client(), json).create(OpenLibraryApi::class.java)
        val books = (OpenLibraryRemoteDataSource(api).trending() as NetworkResult.Success).data
        assertEquals(listOf("Atomic Habits"), books.map { it.title })
        assertEquals("OL17930368W", books.single().externalId)
        assertEquals("12539702", books.single().imageRef)
        assertEquals("/trending/weekly.json", server.takeRequest().url.encodedPath)
    }

    // endregion

    // region IGDB and the Twitch token

    private val clock = MutableClock()
    private val store = InMemoryTokenStore()

    private fun igdb(creds: ApiCredentials = credentials): IgdbRemoteDataSource {
        val retrofit = NetworkModule.retrofit(server.url("/").toString(), client(), json)
        val provider = IgdbTokenProvider(retrofit.create(TwitchAuthApi::class.java), store, creds, clock)
        return IgdbRemoteDataSource(retrofit.create(IgdbApi::class.java), provider, creds, clock)
    }

    private val tokenJson = """{"access_token":"tok-1","expires_in":5000000,"token_type":"bearer"}"""

    @Test
    fun igdbFetchesTokenOnceThenSendsHeadersAndApicalypse() = runTest {
        server.enqueue(ok(tokenJson))
        server.enqueue(ok(Fixtures.IGDB_GAMES))
        server.enqueue(ok(Fixtures.IGDB_GAMES))
        val source = igdb()
        assertTrue(source.search("zelda") is NetworkResult.Success)
        assertTrue(source.search("zelda") is NetworkResult.Success)

        val tokenRequest = server.takeRequest()
        assertEquals("/oauth2/token", tokenRequest.url.encodedPath)
        assertEquals("POST", tokenRequest.method)
        assertEquals("client_credentials", tokenRequest.url.queryParameter("grant_type"))
        assertEquals("igdb-client", tokenRequest.url.queryParameter("client_id"))

        val games = server.takeRequest()
        assertEquals("/games", games.url.encodedPath)
        assertEquals("igdb-client", games.headers["Client-ID"])
        assertEquals("Bearer tok-1", games.headers["Authorization"])
        val body = requireNotNull(games.body).utf8()
        assertTrue(body, body.startsWith("search \"zelda\"; fields name,cover.image_id"))
        assertEquals("second search reuses the stored token", "/games", server.takeRequest().url.encodedPath)
        assertEquals(3, server.requestCount)
        assertEquals("tok-1", store.token?.accessToken)
    }

    @Test
    fun igdbSearchNarrowsToPlatforms() = runTest {
        server.enqueue(ok(tokenJson))
        server.enqueue(ok(Fixtures.IGDB_GAMES))
        val result = igdb().search("zelda", setOf(GamePlatform.XBOX, GamePlatform.PC)) as NetworkResult.Success
        assertEquals("the Wii U isn't one it offers", setOf(GamePlatform.SWITCH), result.data.first().platforms)
        server.takeRequest()
        val body = requireNotNull(server.takeRequest().body).utf8()
        assertTrue(body, body.endsWith("; where platforms = (6,169,49); limit 20;"))
    }

    @Test
    fun igdbPopularAsksForRecentAwaitedGames() = runTest {
        server.enqueue(ok(tokenJson))
        server.enqueue(ok(Fixtures.IGDB_GAMES))
        assertTrue(igdb().popular() is NetworkResult.Success)
        server.takeRequest()
        val body = requireNotNull(server.takeRequest().body).utf8()
        val now = clock.instant().epochSecond
        assertTrue(body, body.contains("first_release_date < $now"))
        assertTrue(body, body.contains("sort hypes desc"))
        assertTrue(body, body.contains("version_parent = null"))
    }

    @Test
    fun igdbSimilarReadsTheNestedGames() = runTest {
        server.enqueue(ok(tokenJson))
        server.enqueue(ok(Fixtures.IGDB_SIMILAR))
        val games = (igdb().similar("1026") as NetworkResult.Success).data
        assertEquals(listOf("Okami"), games.map { it.title })
        assertEquals("co1", games.single().imageRef)
        server.takeRequest()
        val body = requireNotNull(server.takeRequest().body).utf8()
        assertTrue(body, body.startsWith("fields similar_games.name,similar_games.cover.image_id"))
        assertTrue(body, body.contains("similar_games.involved_companies.developer; where id = 1026;"))
    }

    @Test
    fun igdbRefreshesExpiredToken() = runTest {
        store.token = StoredToken("old", clock.instant().plusSeconds(30))
        server.enqueue(ok(tokenJson))
        server.enqueue(ok("[]"))
        assertTrue(igdb().search("x") is NetworkResult.Success)
        assertEquals("/oauth2/token", server.takeRequest().url.encodedPath)
        assertEquals("Bearer tok-1", server.takeRequest().headers["Authorization"])
    }

    @Test
    fun igdbRefreshesOnceAfter401AndRetries() = runTest {
        store.token = StoredToken("revoked", clock.instant().plus(Duration.ofDays(30)))
        server.enqueue(status(401))
        server.enqueue(ok(tokenJson))
        server.enqueue(ok(Fixtures.IGDB_GAMES))
        val result = igdb().search("zelda")
        assertEquals(1, (result as NetworkResult.Success).data.size)
        assertEquals("Bearer revoked", server.takeRequest().headers["Authorization"])
        assertEquals("/oauth2/token", server.takeRequest().url.encodedPath)
        assertEquals("Bearer tok-1", server.takeRequest().headers["Authorization"])
    }

    @Test
    fun igdbGivesUpAfterSecond401() = runTest {
        store.token = StoredToken("revoked", clock.instant().plus(Duration.ofDays(30)))
        server.enqueue(status(401))
        server.enqueue(ok(tokenJson))
        server.enqueue(status(401))
        assertEquals(NetworkResult.AuthError, igdb().search("zelda"))
        assertEquals(3, server.requestCount)
    }

    @Test
    fun wrongTwitchCredentialsAreAnAuthError() = runTest {
        server.enqueue(MockResponse.Builder().code(400).body("""{"status":400,"message":"invalid client"}""").build())
        assertEquals(NetworkResult.AuthError, igdb().search("x"))
    }

    @Test
    fun missingIgdbKeysFailWithoutCalling() = runTest {
        assertEquals(NetworkResult.AuthError, igdb(credentials.copy(igdbClientSecret = "")).search("x"))
        assertEquals(0, server.requestCount)
    }

    @Test
    fun credentialsNeverPrintSecrets() {
        val text = credentials.toString()
        assertTrue(text, !text.contains("tmdb-token") && !text.contains("igdb-secret"))
    }

    // endregion

    @Test
    fun igdbGameBringsItsLength() = runTest {
        server.enqueue(ok(tokenJson))
        server.enqueue(ok(Fixtures.IGDB_GAMES))
        server.enqueue(ok("""[{"id":2048,"hastily":32400,"normally":51060}]"""))
        val game = (igdb().game("1026") as NetworkResult.Success).data
        assertEquals(851, game.runtimeMinutes)
        server.takeRequest()
        server.takeRequest()
        val lengths = server.takeRequest()
        assertEquals("/game_time_to_beats", lengths.url.encodedPath)
        val body = requireNotNull(lengths.body).utf8()
        assertTrue(body, body.contains("where game_id = 1026;"))
    }

    @Test
    fun igdbGameStillLoadsWithoutALengthThatMakesSense() = runTest {
        server.enqueue(ok(tokenJson))
        // Fortnite: the "quick" run is longer than the normal one.
        server.enqueue(ok(Fixtures.IGDB_GAMES))
        server.enqueue(ok("""[{"id":3641,"hastily":13821428,"normally":1072800}]"""))
        assertNull((igdb().game("1026") as NetworkResult.Success).data.runtimeMinutes)
        server.enqueue(ok(Fixtures.IGDB_GAMES))
        server.enqueue(status(404))
        assertNull((igdb().game("1026") as NetworkResult.Success).data.runtimeMinutes)
    }

    @Test
    fun tmdbExtrasBringTheSeriesInReleaseOrder() = runTest {
        val movie = """{"id":2,"title":"Two","belongs_to_collection":{"id":10,"name":"The Collection"}}"""
        server.enqueue(ok(movie))
        server.enqueue(
            ok(
                """{"id":10,"parts":[{"id":3,"title":"Three","release_date":"2027-12-15"},
                {"id":4,"title":"Undated","release_date":""},
                {"id":2,"title":"Two","release_date":"2020-01-01"}]}"""
            )
        )
        val series = (tmdb().extras("2", tv = false) as NetworkResult.Success).data.series
        assertEquals(listOf("Two", "Three"), series.map { it.title })
        server.takeRequest()
        assertEquals("/3/collection/10", server.takeRequest().url.encodedPath)

        server.enqueue(ok(movie))
        server.enqueue(status(500))
        assertTrue(tmdb().extras("2", tv = false) is NetworkResult.Success)
    }
}
