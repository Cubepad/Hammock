package app.hammock.data.remote

/** API secrets from BuildConfig (local.properties). Never logged. */
data class ApiCredentials(
    val tmdbReadAccessToken: String,
    val igdbClientId: String,
    val igdbClientSecret: String,
    val contactEmail: String
) {
    val hasTmdb: Boolean get() = tmdbReadAccessToken.isNotBlank()
    val hasIgdb: Boolean get() = igdbClientId.isNotBlank() && igdbClientSecret.isNotBlank()

    override fun toString(): String = "ApiCredentials(tmdb=${mask(hasTmdb)}, igdb=${mask(hasIgdb)})"

    private fun mask(present: Boolean) = if (present) "set" else "missing"
}
