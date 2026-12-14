package com.nearer.app

import org.json.JSONObject

internal data class NeaRerLoginCredentials(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val displayName: String,
    val username: String
)

/**
 * Keeps the established login response compatible: the existing API always
 * supplies an access token and member, while refresh tokens are optional.
 * When a refresh token is supplied it is persisted and rotated normally.
 */
internal object NeaRerOnlineLoginPolicy {
    fun parse(response: JSONObject): NeaRerLoginCredentials? {
        val accessToken = response.optString("token")
            .ifBlank { response.optString("accessToken") }
            .trim()
        val refreshToken = response.optString("refreshToken")
            .ifBlank { response.optString("refresh_token") }
            .trim()
        val user = response.optJSONObject("user") ?: return null
        val userId = user.optString("id").trim()
        if (accessToken.isBlank() || userId.isBlank()) return null
        return NeaRerLoginCredentials(
            accessToken = accessToken,
            refreshToken = refreshToken,
            userId = userId,
            displayName = user.optString("fullName")
                .ifBlank { user.optString("full_name") }
                .ifBlank { "NeaRer member" },
            username = user.optString("username")
        )
    }
}
