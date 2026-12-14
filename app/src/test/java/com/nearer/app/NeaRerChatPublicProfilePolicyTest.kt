package com.nearer.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class NeaRerChatPublicProfilePolicyTest {
    @Test
    fun parsesOnlyThePublicMemberProfileFields() {
        val response = JSONObject(
            """
            {
              "user": {
                "id": "member-123",
                "full_name": "Ada Member",
                "username": "ada_member",
                "leadership_bio": "I enjoy helping people learn.",
                "country": "Nigeria",
                "profile_photo_url": "https://example.supabase.co/storage/v1/object/public/profile/ada.jpg",
                "email": "private@example.com",
                "phone": "+234000000000",
                "is_verified_founder": false,
                "is_executive_officer": false,
                "is_senior_executive_officer": false,
                "leadership_title": "Private title"
              }
            }
            """.trimIndent()
        )

        val profile = NeaRerChatPublicProfilePolicy.parse(response)

        assertNotNull(profile)
        assertEquals("member-123", profile!!.id)
        assertEquals("Ada Member", profile.displayName)
        assertEquals("ada_member", profile.username)
        assertEquals("I enjoy helping people learn.", profile.bio)
        assertEquals("Nigeria", profile.country)
        assertEquals("https://example.supabase.co/storage/v1/object/public/profile/ada.jpg", profile.profilePhotoUrl)
        assertNull(profile.publicTitle)
    }

    @Test
    fun onlyShowsOfficialTitleForVerifiedLeadership() {
        val response = JSONObject(
            """
            {
              "user": {
                "id": "leader-123",
                "full_name": "NeaRer Leader",
                "username": "leader",
                "is_verified_founder": true,
                "leadership_title": "Founder"
              }
            }
            """.trimIndent()
        )

        assertEquals("Founder", NeaRerChatPublicProfilePolicy.parse(response)?.publicTitle)
    }

    @Test
    fun rejectsMissingIdentityAndNonSecurePhotoUrls() {
        val missingIdentity = JSONObject("""{"user":{"full_name":"No identity"}}""")
        assertNull(NeaRerChatPublicProfilePolicy.parse(missingIdentity))

        val insecurePhoto = JSONObject(
            """
            {
              "user": {
                "id": "member-456",
                "full_name": "Member",
                "profile_photo_url": "http://example.com/photo.jpg"
              }
            }
            """.trimIndent()
        )
        assertNull(NeaRerChatPublicProfilePolicy.parse(insecurePhoto)?.profilePhotoUrl)
    }
}
