package com.nearer.app

import android.content.Context

internal object ChatLocalPrivacyStore {
    private const val PREFS = "nearer_chat_privacy"
    fun profileVisibility(context: Context): ChatPrivacyPolicy.ProfileVisibility {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return ChatPrivacyPolicy.ProfileVisibility(
            photo = visibility(prefs.getString("photo_visibility", null)),
            about = visibility(prefs.getString("about_visibility", null))
        )
    }
    fun saveProfileVisibility(context: Context, value: ChatPrivacyPolicy.ProfileVisibility): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("photo_visibility", value.photo.name).putString("about_visibility", value.about.name).commit()
    fun canShareProfileField(context: Context, field: ChatPrivacyPolicy.ProfileField, ownerPeerId: String?,
        viewerPeerId: String?, identityVerified: Boolean, trustedPeerIds: Set<String>, blockedPeerIds: Set<String>): Boolean =
        ChatPrivacyPolicy.canShareProfileField(field, profileVisibility(context), ownerPeerId, viewerPeerId,
            identityVerified, trustedPeerIds, blockedPeerIds)
    fun profileAbout(context: Context): String = ChatPrivacyPolicy.normalizeAbout(
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("profile_about", null))
    fun saveProfileAbout(context: Context, value: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("profile_about", ChatPrivacyPolicy.normalizeAbout(value)).commit()
    private fun visibility(raw: String?): ChatPrivacyPolicy.Visibility =
        runCatching { ChatPrivacyPolicy.Visibility.valueOf(raw.orEmpty()) }.getOrDefault(ChatPrivacyPolicy.Visibility.CONTACTS)
}
