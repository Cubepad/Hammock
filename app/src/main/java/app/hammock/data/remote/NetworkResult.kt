package app.hammock.data.remote

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

/** Every network call returns one of these; callers never see a raw exception. */
sealed interface NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>

    sealed interface Failure : NetworkResult<Nothing>

    /** No connection, timeout, server error or a response that could not be read. */
    data object NetworkError : Failure

    data object NotFound : Failure

    data object RateLimited : Failure

    /** Missing or rejected credentials. */
    data object AuthError : Failure
}

inline fun <T, R> NetworkResult<T>.map(transform: (T) -> R): NetworkResult<R> = when (this) {
    is NetworkResult.Success -> NetworkResult.Success(transform(data))
    is NetworkResult.Failure -> this
}

fun <T> NetworkResult<T>.getOrNull(): T? = (this as? NetworkResult.Success)?.data

/** Runs [block] and turns HTTP, I/O and parsing failures into a typed [NetworkResult.Failure]. */
suspend fun <T> safeApiCall(block: suspend () -> T): NetworkResult<T> = try {
    NetworkResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: HttpException) {
    httpFailure(e.code())
} catch (e: IOException) {
    NetworkResult.NetworkError
} catch (e: SerializationException) {
    NetworkResult.NetworkError
} catch (e: IllegalArgumentException) {
    // kotlinx.serialization reports some malformed JSON this way.
    NetworkResult.NetworkError
}

fun httpFailure(code: Int): NetworkResult.Failure = when (code) {
    401, 403 -> NetworkResult.AuthError
    404 -> NetworkResult.NotFound
    429 -> NetworkResult.RateLimited
    else -> NetworkResult.NetworkError
}
