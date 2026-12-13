package com.nearer.app

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val MAX_CHAT_BACKUP_FILE_BYTES = EncryptedBackupArchive.MAX_ARCHIVE_BYTES

@Composable
internal fun NeaRerBackupRestoreScreen(onBack: () -> Unit, onRestoreCompleted: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var recoveryPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var selectedBackup by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("Your backup is encrypted before it is saved to your phone.") }
    var noticeIsError by remember { mutableStateOf(false) }

    val saveBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destination ->
        if (destination == null) {
            notice = "Backup was not saved."
            noticeIsError = true
        } else {
            val password = recoveryPassword.toCharArray()
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val archive = NeaRerChatBackup.create(context.applicationContext, password)
                        try {
                            val output = context.contentResolver.openOutputStream(destination, "w")
                                ?: throw IllegalStateException("Android could not open the selected save location.")
                            output.use { it.write(archive); it.flush() }
                        } finally {
                            archive.fill(0)
                        }
                    }
                    notice = "Encrypted chat backup saved successfully."
                    noticeIsError = false
                } catch (error: Exception) {
                    notice = error.message?.takeIf { it.isNotBlank() } ?: "NeaRer could not save this backup."
                    noticeIsError = true
                } finally {
                    password.fill('\u0000')
                    recoveryPassword = ""
                    confirmPassword = ""
                    busy = false
                }
            }
        }
    }

    val chooseBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        selectedBackup = uri
        if (uri == null) {
            notice = "No backup file selected."
            noticeIsError = true
        } else {
            notice = "Backup selected. Enter its recovery password, then restore."
            noticeIsError = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(Midnight).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)
            ) { Text("Back") }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("BACKUP & RESTORE", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text("Keep your chats safe", color = White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Panel
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CHAT HISTORY BACKUP", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Create an encrypted file you can keep on this phone or move to another one.", color = White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("This version saves chat messages only. It does not include photos, videos, voice notes, contacts, account details or app settings.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }

        OutlinedTextField(
            value = recoveryPassword,
            onValueChange = { recoveryPassword = it.take(128) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Recovery password") },
            supportingText = { Text("Use 10–128 characters. You will need this exact password to restore.") }
        )
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it.take(128) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Confirm recovery password") }
        )

        Button(
            onClick = { saveBackup.launch("NeaRer-chat-backup.nearerbackup") },
            enabled = !busy && recoveryPassword.length in 10..128 && recoveryPassword == confirmPassword,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
        ) { Text("Save encrypted backup", fontWeight = FontWeight.Bold) }

        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Panel) {
            Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("RESTORE CHAT HISTORY", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(
                    selectedBackup?.lastPathSegment?.substringAfterLast('/') ?: "Choose a NeaRer backup file from your phone.",
                    color = Muted,
                    fontSize = 11.sp
                )
                Button(
                    onClick = { chooseBackup.launch(arrayOf("application/octet-stream", "application/*", "*/*")) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263D5C), contentColor = White)
                ) { Text("Choose backup file") }
                Button(
                    onClick = {
                        val source = selectedBackup ?: return@Button
                        val password = recoveryPassword.toCharArray()
                        busy = true
                        scope.launch {
                            try {
                                val result = withContext(Dispatchers.IO) {
                                    val archive = context.contentResolver.openInputStream(source)?.use { input ->
                                        val buffer = ByteArray(8192)
                                        val bytes = ByteArrayOutputStream()
                                        var total = 0
                                        while (true) {
                                            val count = input.read(buffer)
                                            if (count < 0) break
                                            total += count
                                            require(total <= MAX_CHAT_BACKUP_FILE_BYTES) { "This backup file is too large." }
                                            bytes.write(buffer, 0, count)
                                        }
                                        bytes.toByteArray()
                                    } ?: throw IllegalStateException("NeaRer could not read the selected backup file.")
                                    try {
                                        NeaRerChatBackup.restore(context.applicationContext, archive, password)
                                    } finally {
                                        archive.fill(0)
                                    }
                                }
                                onRestoreCompleted()
                                notice = "Restored ${result.restoredCount} backed-up messages. Your existing chats were kept; total saved messages: ${result.totalCount}."
                                noticeIsError = false
                                selectedBackup = null
                            } catch (error: Exception) {
                                notice = error.message?.takeIf { it.isNotBlank() } ?: "NeaRer could not restore this backup."
                                noticeIsError = true
                            } finally {
                                password.fill('\u0000')
                                recoveryPassword = ""
                                confirmPassword = ""
                                busy = false
                            }
                        }
                    },
                    enabled = !busy && selectedBackup != null && recoveryPassword.length in 10..128,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                ) { Text("Restore and merge chats", fontWeight = FontWeight.Bold) }
                Text("Restore adds backed-up messages to this phone. Existing messages win if the same message is already here.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }

        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = if (noticeIsError) Color(0xFF4A2934) else Color(0xFF173B3A)) {
            Text(notice, modifier = Modifier.padding(13.dp), color = if (noticeIsError) White else Mint, fontSize = 11.sp, lineHeight = 16.sp)
        }

        if (busy) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = Gold, modifier = Modifier.padding(4.dp))
                Spacer(Modifier.height(1.dp))
                Text(" Securing your chat history…", color = Muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
