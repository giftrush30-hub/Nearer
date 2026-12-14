package com.nearer.app

internal object NeaRerOnlineSessionPolicy {
    fun shouldAttemptRefresh(
        statusCode: Int?,
        hasBearerToken: Boolean,
        hasRefreshToken: Boolean,
        alreadyRetried: Boolean
    ): Boolean =
        statusCode == 401 && hasBearerToken && hasRefreshToken && !alreadyRetried

    fun shouldClearSession(statusCode: Int?): Boolean =
        statusCode == 400 || statusCode == 401 || statusCode == 403
    /** Local logout must always be available; server revocation needs a live token and network. */
    fun shouldAttemptServerLogout(hasInternet: Boolean, hasAccessToken: Boolean): Boolean =
        hasInternet && hasAccessToken

}
 must always be available; server revocation needs a live token and network. */
    fun shouldAttemptServerLogout(hasInternet: Boolean, hasAccessToken: Boolean): Boolean =
        hasInternet && hasAccessToken
}
