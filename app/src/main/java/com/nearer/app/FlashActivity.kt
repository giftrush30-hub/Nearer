package com.nearer.app

import android.Manifest
import android.app.role.RoleManager
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class FlashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 20, 38)
        window.navigationBarColor = android.graphics.Color.rgb(8, 20, 38)
        setContent {
            var recipientNumber by remember { mutableStateOf("") }
            var trustedNumber by remember { mutableStateOf(getSharedPreferences(FlashCallScreeningService.PREFS, MODE_PRIVATE).getString(FlashCallScreeningService.KEY_TRUSTED_NUMBER, "") ?: "") }
            var code by remember { mutableIntStateOf(5) }
            var step by remember { mutableIntStateOf(0) }
            var awaitingSignalConfirmation by remember { mutableStateOf(false) }
            var status by remember { mutableStateOf("Enable Flash receiving on this phone before receiving signals.") }
            val roleManager = if (StudioPlatformCompatibility.supportsCallScreeningRole(Build.VERSION.SDK_INT)) getSystemService(RoleManager::class.java) else null
            val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                status = if (StudioPlatformCompatibility.supportsCallScreeningRole(Build.VERSION.SDK_INT) && roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true) "Flash receiver is enabled." else "Call screening was not enabled."
            }
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFFD45A), background = Color(0xFF081426), surface = Color(0xFF142640))) {
                LazyColumn(Modifier.fillMaxSize().background(Color(0xFF081426)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Text("NEARER FLASH  •  LONG-DISTANCE SIGNALS", color = Color(0xFFFFD45A), fontWeight = FontWeight.Bold)
                        Text("A message can travel farther.", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Send simple preset messages through cellular call signals. No mobile data required. Both phones need NeaRer and cellular voice coverage; calls may cost airtime.", color = Color.LightGray)
                        OutlinedTextField(value = recipientNumber, onValueChange = { recipientNumber = it }, label = { Text("Receiver phone number") }, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF142640))) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("RECEIVER SETUP", color = Color(0xFFFFD45A), fontWeight = FontWeight.Bold)
                                Text("Important: every incoming call from this trusted number is silenced and counted as a Flash signal. Use a dedicated number for Flash, not a number you rely on for ordinary calls. Calls from other numbers pass through normally.", color = Color.LightGray)
                                OutlinedTextField(value = trustedNumber, onValueChange = { trustedNumber = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Trusted sender number") })
                                Button(onClick = {
                                    if (trustedNumber.filter(Char::isDigit).length < 10) status = "Enter a valid trusted sender number."
                                    else {
                                        getSharedPreferences(FlashCallScreeningService.PREFS, MODE_PRIVATE).edit()
                                            .putString(FlashCallScreeningService.KEY_TRUSTED_NUMBER, trustedNumber)
                                            .putBoolean(FlashCallScreeningService.KEY_ENABLED, true).apply()
                                        status = "Trusted sender saved."
                                    }
                                }, modifier = Modifier.fillMaxWidth()) { Text("SAVE TRUSTED SENDER") }
                                Button(onClick = {
                                    if (Build.VERSION.SDK_INT >= 29 && roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true)
                                        roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                                    else status = "Android 10 or later is required for call screening."
                                }, modifier = Modifier.fillMaxWidth()) { Text("ENABLE FLASH RECEIVER") }
                                OutlinedButton(onClick = {
                                    getSharedPreferences(FlashCallScreeningService.PREFS, MODE_PRIVATE).edit()
                                        .putBoolean(FlashCallScreeningService.KEY_ENABLED, false).apply()
                                    status = "Flash receiving paused. Ordinary calls will pass through."
                                }, modifier = Modifier.fillMaxWidth()) { Text("PAUSE FLASH RECEIVER") }
                                if (Build.VERSION.SDK_INT >= 33) OutlinedButton(onClick = { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 741) }, modifier = Modifier.fillMaxWidth()) { Text("GRANT NOTIFICATION ACCESS") }
                        Text(status, color = Color.LightGray)
                            }
                        }
                    }
                    items(FlashCallScreeningService.FLASH_CODES.toList()) { item ->
                        val (n, message) = item
                        Button(onClick = { code = n; step = 0; awaitingSignalConfirmation = false }, modifier = Modifier.fillMaxWidth()) { Text("$n  $message") }
                    }
                    item {
                        Text("Selected: ${FlashCallScreeningService.FLASH_CODES[code]}", color = Color.White)
                        Text("Confirmed signals: $step of $code", color = Color.LightGray)
                        LinearProgressIndicator(progress = { step.toFloat() / code }, modifier = Modifier.fillMaxWidth(), color = Color(0xFFFFD45A))
                        Button(onClick = {
                            if (recipientNumber.isNotBlank() && step < code && !awaitingSignalConfirmation) {
                                awaitingSignalConfirmation = true
                                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(recipientNumber))))
                            }
                        }, enabled = recipientNumber.isNotBlank() && step < code && !awaitingSignalConfirmation, modifier = Modifier.fillMaxWidth()) { Text("OPEN DIALER FOR SIGNAL") }
                        if (awaitingSignalConfirmation) {
                            Text("After placing and ending the call, return here and confirm it.", color = Color(0xFFFFD45A))
                            Button(onClick = { step = (step + 1).coerceAtMost(code); awaitingSignalConfirmation = false }, modifier = Modifier.fillMaxWidth()) { Text("CONFIRM CALL PLACED") }
                            OutlinedButton(onClick = { awaitingSignalConfirmation = false }, modifier = Modifier.fillMaxWidth()) { Text("CALL NOT PLACED — TRY AGAIN") }
                        }
                        Text("Each confirmed call is one signal. Finish the code within 2 minutes; wait 2 minutes before sending another message. Calls may cost airtime.", color = Color.LightGray)
                    }
                }
            }
        }
    }
}
