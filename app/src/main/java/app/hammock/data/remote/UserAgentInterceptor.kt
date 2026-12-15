package app.hammock.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/** Open Library asks clients to identify themselves with an app name and a contact address. */
class UserAgentInterceptor(appVersion: String, contactEmail: String) : Interceptor {
    private val userAgent = buildString {
        append("Hammock/").append(appVersion).append(" (Android; personal media tracker")
        if (contactEmail.isNotBlank()) append("; ").append(contactEmail)
        append(')')
    }

    override fun intercept(chain: Interceptor.Chain): Response =
        chain.proceed(chain.request().newBuilder().header("User-Agent", userAgent).build())
}

/** Adds the TMDB v4 read access token. */
class BearerTokenInterceptor(private val token: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response =
        chain.proceed(chain.request().newBuilder().header("Authorization", "Bearer $token").build())
}
