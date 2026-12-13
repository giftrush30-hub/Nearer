package com.nearer.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal object GiftRushRegistrationPolicy {
    private val usernamePattern = Regex("^[A-Za-z0-9_]{3,30}$")
    private val emailPattern = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    fun isValidUsername(value: String): Boolean = usernamePattern.matches(value.trim())
    fun isValidEmail(value: String): Boolean = emailPattern.matches(value.trim())

    fun canSubmit(
        fullName: String,
        username: String,
        email: String,
        password: String,
        confirmPassword: String,
        role: String,
        termsAccepted: Boolean,
        rulesAccepted: Boolean,
        ageConfirmed: Boolean
    ): Boolean =
        fullName.trim().length in 2..80 &&
            isValidUsername(username) &&
            isValidEmail(email) &&
            password.length in 10..128 &&
            password == confirmPassword &&
            role in setOf("MEMBER", "HELPER", "INFLUENCER") &&
            termsAccepted && rulesAccepted && ageConfirmed
}

/** Uses GiftRush's existing public registration route; no second account store is created. */
internal object GiftRushRegistrationApi {
    suspend fun register(
        fullName: String,
        username: String,
        email: String,
        phone: String,
        country: String,
        password: String,
        role: String,
        termsAccepted: Boolean,
        rulesAccepted: Boolean,
        ageConfirmed: Boolean,
        referralCode: String
    ): JSONObject = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val body = JSONObject()
            .put("fullName", fullName.trim())
            .put("username", username.trim())
            .put("email", email.trim())
            .put("phone", phone.trim())
            .put("country", country)
            .put("password", password)
            .put("role", role)
            .put("termsAccepted", termsAccepted)
            .put("rulesAccepted", rulesAccepted)
            .put("ageConfirmed", ageConfirmed)
            .put("referralCode", referralCode.trim())
        val connection = (URL("https://giftrushglobal.vercel.app/api/auth/register").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body.toString()) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val response = runCatching { JSONObject(responseText) }.getOrElse { JSONObject() }
            if (status !in 200..299) {
                val message = response.optString("error").ifBlank { "Registration could not be completed (HTTP $status)." }
                throw GiftRushOnlineException(message, status)
            }
            response
        } finally {
            connection.disconnect()
        }
    }
}

@Composable
internal fun GiftRushOnlineRegistrationDialog(
    onDismiss: () -> Unit,
    onRegistered: (GiftRushOnlineApi.OnlineAccount?, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var referralCode by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("Nigeria") }
    var role by remember { mutableStateOf("MEMBER") }
    var termsAccepted by remember { mutableStateOf(false) }
    var rulesAccepted by remember { mutableStateOf(false) }
    var ageConfirmed by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Create your NeaRer account") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Create an online account with GiftRush. Your NeaRer offline profile and Nearby features remain available independently.")
                OutlinedTextField(fullName, { fullName = it.take(80) }, label = { Text("Full name") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    username, { username = it.lowercase().filter { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '_' }.take(30) },
                    label = { Text("Username") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(email, { email = it.trim().take(254) }, label = { Text("Email address") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(phone, { phone = it.take(30) }, label = { Text("Phone / WhatsApp (optional)") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(country, { country = it.take(60) }, label = { Text("Country") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(referralCode, { referralCode = it.trim().uppercase().take(40) }, label = { Text("Referral code (optional)") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                Text("Choose your account type")
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("MEMBER", "HELPER", "INFLUENCER").forEach { option ->
                        FilterChip(
                            selected = role == option,
                            onClick = { role = option },
                            label = { Text(option.lowercase().replaceFirstChar { it.uppercase() }) },
                            enabled = !busy
                        )
                    }
                }
                OutlinedTextField(
                    value = password, onValueChange = { password = it.take(128) },
                    label = { Text("Password (at least 10 characters)") },
                    singleLine = true, enabled = !busy,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }, enabled = !busy) {
                            EyeVisibilityIcon(visible = showPassword)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPassword, onValueChange = { confirmPassword = it.take(128) },
                    label = { Text("Confirm password") },
                    singleLine = true, enabled = !busy,
                    visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showConfirmPassword = !showConfirmPassword }, enabled = !busy) {
                            EyeVisibilityIcon(visible = showConfirmPassword)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(termsAccepted, { termsAccepted = it }, enabled = !busy)
                    Text("I accept the Terms of Service and Community Rules.")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(rulesAccepted, { rulesAccepted = it }, enabled = !busy)
                    Text("I agree not to use bots, create fake accounts, or share private sign-in codes.")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(ageConfirmed, { ageConfirmed = it }, enabled = !busy)
                    Text("I confirm I meet jurisdiction age requirements.")
                }
                if (error.isNotBlank()) Text(error)
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && GiftRushRegistrationPolicy.canSubmit(
                    fullName, username, email, password, confirmPassword, role,
                    termsAccepted, rulesAccepted, ageConfirmed
                ),
                onClick = {
                    val validUsername = GiftRushRegistrationPolicy.isValidUsername(username)
                    if (!validUsername) {
                        error = "Username must be 3–30 letters, numbers or underscores."
                        return@Button
                    }
                    if (password != confirmPassword) {
                        error = "Your passwords do not match."
                        return@Button
                    }
                    busy = true
                    error = ""
                    scope.launch {
                        try {
                            val result = GiftRushRegistrationApi.register(
                                fullName, username, email, phone, country, password, role,
                                termsAccepted, rulesAccepted, ageConfirmed, referralCode
                            )
                            val requiresVerification = result.optBoolean("requiresEmailVerification")
                            if (requiresVerification) {
                                onRegistered(null, "Account created. Check your email to verify it, then return to Log In.")
                            } else {
                                val account = GiftRushOnlineApi.login(email, password)
                                onRegistered(account, "Your NeaRer account has been created and connected.")
                            }
                        } catch (failure: Exception) {
                            error = failure.message ?: "Could not create your account. Please try again."
                        } finally {
                            busy = false
                            password = ""
                            confirmPassword = ""
                        }
                    }
                }
            ) { Text(if (busy) "Creating account…" else "Create account") }
        },
        dismissButton = {
            TextButton(onClick = { if (!busy) onDismiss() }, enabled = !busy) { Text("Cancel") }
        }
    )
}


@Composable
internal fun EyeVisibilityIcon(visible: Boolean) {
    Canvas(modifier = Modifier.size(20.dp).padding(1.dp)) {
        val w = size.width
        val h = size.height
        val eye = Path().apply {
            moveTo(w * 0.08f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.02f, w * 0.92f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.98f, w * 0.08f, h * 0.5f)
        }
        drawPath(eye, color = androidx.compose.ui.graphics.Color.Gray, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(
            color = androidx.compose.ui.graphics.Color.Gray,
            radius = h * 0.14f,
            center = Offset(w * 0.5f, h * 0.5f)
        )
        if (visible) {
            drawLine(
                color = androidx.compose.ui.graphics.Color.Gray,
                start = Offset(w * 0.12f, h * 0.88f),
                end = Offset(w * 0.88f, h * 0.12f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
