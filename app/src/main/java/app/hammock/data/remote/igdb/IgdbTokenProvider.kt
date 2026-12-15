package app.hammock.data.remote.igdb

import app.hammock.data.remote.ApiCredentials
import app.hammock.data.remote.NetworkResult
import app.hammock.data.remote.httpFailure
import java.io.IOException
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

/**
 * Hands out the IGDB app access token. A token is fetched only when none is stored, the stored one
 * has expired, or IGDB rejected it with 401. Concurrent callers share one fetch.
 */
@Singleton
class IgdbTokenProvider @Inject constructor(
    private val authApi: TwitchAuthApi,
    private val store: IgdbTokenStore,
    private val credentials: ApiCredentials,
    private val clock: Clock
) {
    private val mutex = Mutex()

    suspend fun token(): NetworkResult<String> = mutex.withLock {
        if (!credentials.hasIgdb) return NetworkResult.AuthError
        store.read()?.takeIf { it.isValid() }?.let { return NetworkResult.Success(it.accessToken) }
        fetch()
    }

    /** Call after IGDB answered 401 to [rejected]. Another caller may already have refreshed it. */
    suspend fun refresh(rejected: String): NetworkResult<String> = mutex.withLock {
        if (!credentials.hasIgdb) return NetworkResult.AuthError
        store.read()?.takeIf { it.accessToken != rejected && it.isValid() }
            ?.let { return NetworkResult.Success(it.accessToken) }
        store.write(null)
        fetch()
    }

    private fun StoredToken.isValid() = expiresAt.isAfter(clock.instant().plus(EXPIRY_MARGIN))

    private suspend fun fetch(): NetworkResult<String> = try {
        val dto = authApi.token(credentials.igdbClientId, credentials.igdbClientSecret)
        store.write(StoredToken(dto.accessToken, clock.instant().plusSeconds(dto.expiresIn)))
        NetworkResult.Success(dto.accessToken)
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        // Twitch answers 400 for a wrong client id and 403 for a wrong secret.
        if (e.code() in 400..403) NetworkResult.AuthError else httpFailure(e.code())
    } catch (e: IOException) {
        NetworkResult.NetworkError
    } catch (e: SerializationException) {
        NetworkResult.NetworkError
    }

    private companion object {
        val EXPIRY_MARGIN: Duration = Duration.ofMinutes(1)
    }
}
