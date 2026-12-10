package com.nearer.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
internal fun GiftRushOnlineAccountCard(onlineMode: Boolean) {
    val context = LocalContext.current
    val sessionStore = remember(context) { NeaRerOnlineSessionStore(context) }
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(sessionStore.readToken()) }
    var accountLabel by remember { mutableStateOf("GiftRush account") }
    var showLogin by remember { mutableStateOf(false) }
    var identity by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }

    LaunchedEffect(onlineMode, token) {
        if (!onlineMode || token.isNullOrBlank()) return@LaunchedEffect
        if (!hasValidatedInternet(context)) {
            notice = "No internet connection yet. Your account stays saved on this phone."
            return@LaunchedEffect
        }
        busy = true
        try {
            val response = GiftRushOnlineApi.getMyAccount(token!!)
            val user = response.optJSONObject("user")
            accountLabel = user?.optString("username")
                ?.takeIf { !it.isNullOrBlank() }
                ?: user?.optString("fullName")?.takeIf { !it.isNullOrBlank() }
                ?: "GiftRush account connected"
            notice = "Your GiftRush account is ready for online services."
        } catch (error: Exception) {
            val status = (error as? GiftRushOnlineException)?.statusCode
            if (status == 401 || status == 403) {
                sessionStore.clear()
                token = null
                accountLabel = "GiftRush account"
                notice = "Your saved session has expired. Connect your account again."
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
                "GIFT RUSH ONLINE ACCOUNT",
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
                    !onlineMode -> "Optional. Switch to Online when you want to connect your GiftRush account and use internet-powered services."
                    token.isNullOrBlank() -> "Use your existing GiftRush login to access supported online services. Your NeaRer local profile remains separate."
                    else -> "Your account session is stored securely on this phone. Your nearby chats and files are not uploaded automatically."
                },
                color = NeaRerPalette.TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
            if (onlineMode) {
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
                        ) { Text("Connect account", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    } else {
                        TextButton(
                            onClick = {
                                sessionStore.clear()
                                token = null
                                accountLabel = "GiftRush account"
                                notice = "GiftRush account disconnected from this phone."
                            },
                            enabled = !busy
                        ) { Text("Disconnect account", color = NeaRerPalette.Gold) }
                    }
                }
            }
            if (notice.isNotBlank()) {
                Text(notice, color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }
    }

    if (showLogin) {
        AlertDialog(
            onDismissRequest = { if (!busy) showLogin = false },
            title = { Text("Connect GiftRush account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "This is optional. Your GiftRush account unlocks online services; it does not replace your NeaRer ID.",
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
                        label = { Text("GiftRush password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !busy
                    )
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
                                val account = GiftRushOnlineApi.login(identity, password)
                                sessionStore.saveToken(account.accessToken)
                                token = account.accessToken
                                accountLabel = account.username.ifBlank { account.displayName }
                                password = ""
                                identity = ""
                                showLogin = false
                                notice = "GiftRush account connected successfully."
                            } catch (error: Exception) {
                                notice = error.message ?: "Could not connect this account."
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text(if (busy) "Connecting…" else "Connect") }
            },
            dismissButton = {
                TextButton(onClick = { if (!busy) showLogin = false }) { Text("Cancel") }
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
