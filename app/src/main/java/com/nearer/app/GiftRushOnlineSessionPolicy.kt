package com.nearer.app

internal object GiftRushOnlineSessionPolicy {
    fun shouldAttemptRefresh(
        statusCode: Int?,
        hasBearerToken: Boolean,
        hasRefreshToken: Boolean,
        alreadyRetried: Boolean
    ): Boolean =
        statusCode == 401 && hasBearerToken && hasRefreshToken && !alreadyRetried

    fun shouldClearSession(statusCode: Int?): Boolean =
        statusCode == 400 || statusCode == 401 || statusCode == 403
}
