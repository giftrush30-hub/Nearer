package com.nearer.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
internal fun NeaRerOnlineAccountCard(onlineMode: Boolean) {
    val context = LocalContext.current
    val sessionStore = remember(context) { NeaRerOnlineSessionStore(context) }
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(sessionStore.readToken()) }
    var accountLabel by remember { mutableStateOf("Your account") }
    var showLogin by remember { mutableStateOf(false) }
    var showRegistration by remember { mutableStateOf(false) }
    var showRecovery by remember { mutableStateOf(false) }
    var recoveryEmail by remember { mutableStateOf("") }
    var identity by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var notifications by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var unreadCount by remember { mutableStateOf(0) }
    var showNotifications by remember { mutableStateOf(false) }

    suspend fun refreshNotifications() {
        val activeToken = token ?: return
        try {
            val response = NeaRerOnlineApi.getNotifications(activeToken, page = 1, limit = 20)
            val rows = response.optJSONArray("notifications")
            notifications = buildList {
                if (rows != null) for (index in 0 until rows.length()) rows.optJSONObject(index)?.let(::add)
            }
            unreadCount = response.optInt("unreadCount", notifications.count { !it.optBoolean("read", false) })
        } catch (error: Exception) {
            notice = error.message ?: "Could not load online notifications."
        }
    }

    LaunchedEffect(onlineMode, token) {
        if (!onlineMode || token.isNullOrBlank()) return@LaunchedEffect
        if (!hasValidatedInternet(context)) {
            notice = "Turn on mobile data or connect to Wi-Fi. Your account stays saved on this phone."
            return@LaunchedEffect
        }
        busy = true
        try {
            val response = NeaRerOnlineApi.getMyAccount(token!!)
            val user = response.optJSONObject("user")
            accountLabel = user?.optString("username")
                ?.takeIf { !it.isNullOrBlank() }
                ?: user?.optString("fullName")?.takeIf { !it.isNullOrBlank() }
                ?: "Your account is connected"
            notice = "Your account is ready for NeaRer online services."
            refreshNotifications()
        } catch (error: Exception) {
            val status = (error as? NeaRerOnlineException)?.statusCode
            if (status == 401 || status == 403) {
                sessionStore.clear()
                token = null
                accountLabel = "Your account"
                notice = "Your saved session has expired. Log in to NeaRer again."
            } else {
                notice = error.message ?: "Could not verify the saved account right now."
            }
        } finally {
            busy = false
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(
                "NEARER ONLINE ACCOUNT",
                color = NeaRerPalette.Gold,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
            Text(
                if (token.isNullOrBlank()) "Connect your existing account" else accountLabel,
                color = NeaRerPalette.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                when {
                    !NeaRerOnlineApi.isConfigured -> "Online account features are being prepared for NeaRer. Nearby chats and sharing continue to work."
                    !onlineMode -> "You can register or sign in at any time. Internet is needed to verify your account; Nearby chats remain offline."
                    token.isNullOrBlank() -> "Use your existing account login to access supported online services. Your NeaRer local profile remains separate."
                    else -> "Your account session is stored securely on this phone. Your nearby chats and files are not uploaded automatically."
                },
                color = NeaRerPalette.TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
            if (onlineMode && !NeaRerOnlineApi.isConfigured) {
                Text(
                    "Online account connection will appear when NeaRer’s secure service is ready. Your offline features are unaffected.",
                    color = NeaRerPalette.Gold,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
            if (onlineMode && token.isNullOrBlank() && NeaRerOnlineApi.isConfigured && !hasValidatedInternet(context)) {
                Text(
                    "Turn on mobile data or connect to Wi-Fi for online services. Nearby chats and sharing still work locally.",
                    color = NeaRerPalette.Gold,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
            if (onlineMode && !token.isNullOrBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        scope.launch {
                            busy = true
                            refreshNotifications()
                            showNotifications = true
                            busy = false
                        }
                    }, enabled = !busy) {
                        Text("Notifications · $unreadCount unread", color = NeaRerPalette.Gold)
                    }
                }
            }
            // Account access is always available from Chats settings, even while
            // the app is in Offline mode. Only network requests require internet.
            if (NeaRerOnlineApi.isConfigured) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (token.isNullOrBlank()) {
                        Button(
                            onClick = {
                                notice = ""
                                showLogin = true
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(13.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeaRerPalette.Gold,
                                contentColor = NeaRerPalette.Midnight
                            )
                        ) { Text("Log in", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        TextButton(
                            onClick = {
                                notice = ""
                                showRegistration = true
                            },
                            enabled = !busy
                        ) { Text("Create account", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    } else {
                        TextButton(
                            onClick = {
                                if (busy) return@TextButton
                                busy = true
                                scope.launch {
                                    val hadInternet = hasValidatedInternet(context)
                                    val serverSignOut = if (NeaRerOnlineSessionPolicy.shouldAttemptServerLogout(hadInternet, !token.isNullOrBlank())) {
                                        runCatching { NeaRerOnlineApi.logout(token.orEmpty()) }.isSuccess
                                    } else {
                                        false
                                    }
                                    sessionStore.clear()
                                    token = null
                                    accountLabel = "Your account"
                                    notice = if (serverSignOut) {
                                        "You are logged out. You can log in again whenever you want."
                                    } else {
                                        "You are logged out on this phone. Connect to the internet to complete server sign-out if needed."
                                    }
                                    busy = false
                                }
                            },
                            enabled = !busy
                        ) { Text("Log out", color = NeaRerPalette.Gold) }
                    }
                }
            }
            if (notice.isNotBlank()) {
                Text(notice, color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }
    }

    if (showNotifications) {
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            title = { Text("NeaRer notifications") },
            text = {
                Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("$unreadCount unread notifications", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                    if (notifications.isEmpty()) {
                        Text("You are all caught up. New online updates will appear here.", color = NeaRerPalette.TextMuted, fontSize = 12.sp)
                    } else {
                        notifications.take(12).forEach { item ->
                            val read = item.optBoolean("read", item.optBoolean("isRead", false))
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable(enabled = !read && !busy) {
                                    val id = item.optString("id")
                                    if (id.isNotBlank()) scope.launch {
                                        busy = true
                                        try {
                                            NeaRerOnlineApi.markNotificationRead(token.orEmpty(), id)
                                            refreshNotifications()
                                        } catch (error: Exception) {
                                            notice = error.message ?: "Could not update this notification."
                                        } finally { busy = false }
                                    }
                                },
                                color = if (read) NeaRerPalette.Panel else NeaRerPalette.RaisedPanel,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NeaRerPalette.Border)
                            ) {
                                Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(item.optString("title", "NeaRer update"), color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text(item.optString("message"), color = NeaRerPalette.TextMuted, fontSize = 10.sp, maxLines = 3)
                                    if (!read) Text("Tap to mark as read", color = NeaRerPalette.Gold, fontSize = 9.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && unreadCount > 0,
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                NeaRerOnlineApi.markAllNotificationsRead(token.orEmpty())
                                refreshNotifications()
                            } catch (error: Exception) {
                                notice = error.message ?: "Could not mark notifications as read."
                            } finally { busy = false }
                        }
                    }
                ) { Text("Mark all read") }
            },
            dismissButton = {
                TextButton(onClick = { showNotifications = false }) { Text("Close") }
            }
        )
    }

    if (showLogin) {
        AlertDialog(
            onDismissRequest = { if (!busy) showLogin = false },
            title = { Text("Log in to NeaRer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "This is optional. Your online account unlocks online services; it does not replace your NeaRer ID.",
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = identity,
                        onValueChange = { identity = it },
                        label = { Text("Email or username") },
                        singleLine = true,
                        enabled = !busy
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Account password") },
                        visualTransformation = if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showLoginPassword = !showLoginPassword }, enabled = !busy) {
                                Text(if (showLoginPassword) "👁 Hide" else "👁 Show")
                            }
                        },
                        singleLine = true,
                        enabled = !busy
                    )
                    TextButton(
                        onClick = {
                            recoveryEmail = identity.takeIf { it.contains("@") }.orEmpty()
                            showLogin = false
                            showRecovery = true
                            notice = ""
                        },
                        enabled = !busy
                    ) { Text("Forgot password?", color = NeaRerPalette.Gold, fontSize = 11.sp) }
                    if (!hasValidatedInternet(context)) {
                        Text("Switch on mobile data or connect to Wi-Fi before signing in.", fontSize = 11.sp, color = NeaRerPalette.Gold)
                    }
                    if (notice.isNotBlank()) Text(notice, fontSize = 11.sp, color = NeaRerPalette.TextMuted)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && identity.isNotBlank() && password.isNotBlank(),
                    onClick = {
                        if (!hasValidatedInternet(context)) {
                            notice = "Please connect to the internet first."
                            return@TextButton
                        }
                        busy = true
                        notice = ""
                        scope.launch {
                            try {
                                val account = NeaRerOnlineApi.login(identity, password)
                                withContext(Dispatchers.IO) {
                                    sessionStore.saveSession(account.accessToken, account.refreshToken)
                                }
                                token = account.accessToken
                                accountLabel = account.username.ifBlank { account.displayName }
                                password = ""
                                identity = ""
                                showLogin = false
                                notice = "You are logged in successfully."
                            } catch (error: Exception) {
                                notice = error.message ?: "Could not log in. Check your details and try again."
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text(if (busy) "Signing in…" else "Log in") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        if (!busy) {
                            showLogin = false
                            showRegistration = true
                            notice = ""
                        }
                    }, enabled = !busy) { Text("Create account", color = NeaRerPalette.Gold) }
                    TextButton(onClick = { if (!busy) showLogin = false }) { Text("Cancel") }
                }
            }
        )
    }

    if (showRegistration) {
        NeaRerOnlineRegistrationDialog(
            onDismiss = { showRegistration = false },
            onRegistered = { account, message ->
                showRegistration = false
                notice = message
                if (account != null) {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            sessionStore.saveSession(account.accessToken, account.refreshToken)
                        }
                        token = account.accessToken
                        accountLabel = account.username.ifBlank { account.displayName }
                    }
                }
            }
        )
    }

    if (showRecovery) {
        AlertDialog(
            onDismissRequest = { if (!busy) showRecovery = false },
            title = { Text("Reset your NeaRer password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(
                        "Enter the email address linked to your NeaRer online account. If it exists, we'll send a secure reset link. Follow the link, then return here to sign in.",
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    OutlinedTextField(
                        value = recoveryEmail,
                        onValueChange = { recoveryEmail = it.trim().take(254) },
                        label = { Text("NeaRer account email") },
                        singleLine = true,
                        enabled = !busy
                    )
                    if (!hasValidatedInternet(context)) {
                        Text("Connect to mobile data or Wi-Fi to request a reset link.", color = NeaRerPalette.Gold, fontSize = 11.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && recoveryEmail.contains("@"),
                    onClick = {
                        if (!hasValidatedInternet(context)) {
                            notice = "Please connect to the internet first."
                            return@TextButton
                        }
                        scope.launch {
                            busy = true
                            notice = ""
                            try {
                                notice = NeaRerOnlineApi.requestPasswordReset(recoveryEmail)
                                showRecovery = false
                                showLogin = true
                            } catch (error: Exception) {
                                notice = error.message ?: "Could not request a password reset."
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text(if (busy) "Sending…" else "Send reset link") }
            },
            dismissButton = {
                TextButton(onClick = { if (!busy) showRecovery = false }) { Text("Cancel") }
            }
        )
    }
}

private fun hasValidatedInternet(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
