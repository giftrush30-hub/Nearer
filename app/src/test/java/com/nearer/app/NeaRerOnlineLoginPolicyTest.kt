package com.nearer.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NeaRerOnlineLoginPolicyTest {
    @Test
    fun acceptsExistingServerLoginWithoutRefreshToken() {
        val parsed = NeaRerOnlineLoginPolicy.parse(
            JSONObject("""{"token":"access-123","user":{"id":"member-1","username":"ada"}}""")
        )
        assertNotNull(parsed)
        assertEquals("access-123", parsed!!.accessToken)
        assertEquals("", parsed.refreshToken)
        assertEquals("member-1", parsed.userId)
        assertEquals("ada", parsed.username)
    }

    @Test
    fun retainsRefreshTokenWhenServerProvidesIt() {
        val parsed = NeaRerOnlineLoginPolicy.parse(
            JSONObject("""{"token":"access-123","refreshToken":"refresh-456","user":{"id":"member-1"}}""")
        )
        assertNotNull(parsed)
        assertEquals("refresh-456", parsed!!.refreshToken)
    }

    @Test
    fun acceptsAccessTokenNamingVariant() {
        val parsed = NeaRerOnlineLoginPolicy.parse(
            JSONObject("""{"accessToken":"access-123","refresh_token":"refresh-456","user":{"id":"member-1","full_name":"Ada"}}""")
        )
        assertNotNull(parsed)
        assertEquals("access-123", parsed!!.accessToken)
        assertEquals("refresh-456", parsed.refreshToken)
        assertEquals("Ada", parsed.displayName)
    }

    @Test
    fun rejectsResponsesWithoutAccessTokenOrMemberIdentity() {
        assertNull(NeaRerOnlineLoginPolicy.parse(JSONObject("""{"user":{"id":"member-1"}}""")))
        assertNull(NeaRerOnlineLoginPolicy.parse(JSONObject("""{"token":"access-123","user":{}}""")))
        assertNull(NeaRerOnlineLoginPolicy.parse(JSONObject("""{"token":"access-123"}""")))
    }
}
