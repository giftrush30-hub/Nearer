package com.nearer.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun ScannerWorkspaceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var recentActivity by remember { mutableStateOf(ScannerHistoryStore.load(context)) }
    var selectedDepartmentId by remember { mutableStateOf<String?>(null) }
    var showCodeReader by remember { mutableStateOf(false) }
    var showHealthScanner by remember { mutableStateOf(false) }
    var showDocumentCapture by remember { mutableStateOf(false) }
    var showSoundScanner by remember { mutableStateOf(false) }
    var showColorScanner by remember { mutableStateOf(false) }
    var showMotionScanner by remember { mutableStateOf(false) }
    var showMeasureScanner by remember { mutableStateOf(false) }
    var showObservationScanner by remember { mutableStateOf(false) }
    val selected = ScannerCatalog.findDepartment(selectedDepartmentId.orEmpty())
    LaunchedEffect(showDocumentCapture, showSoundScanner, showColorScanner, showCodeReader, showMotionScanner, showMeasureScanner, showObservationScanner) {
        if (!showDocumentCapture && !showSoundScanner && !showColorScanner && !showCodeReader && !showMotionScanner && !showMeasureScanner && !showObservationScanner) {
            recentActivity = ScannerHistoryStore.load(context)
        }
    }
    val transition = rememberInfiniteTransition(label = "scanner-pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanner-pulse-scale"
    )

    Column(
        modifier = Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (selected == null) "NEARER SCANNER" else "SCANNER / ${selected.title.uppercase()}",
                color = NeaRerPalette.Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.3.sp,
                modifier = Modifier.weight(1f)
            )
            Text("OFFLINE-FIRST", color = NeaRerPalette.Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }

        if (showDocumentCapture) {
            ScannerDocumentCaptureScreen(onBack = { showDocumentCapture = false })
        } else if (showSoundScanner) {
            ScannerSoundScreen(onBack = { showSoundScanner = false })
        } else if (showColorScanner) {
            ScannerColorScreen(onBack = { showColorScanner = false }, departmentId = selected?.id ?: "fashion")
        } else if (showCodeReader) {
            ScannerCodeReaderScreen(onBack = { showCodeReader = false })
        } else if (showMotionScanner) {
            ScannerMotionScreen(onBack = { showMotionScanner = false })
        } else if (showMeasureScanner) {
            ScannerMeasureScreen(onBack = { showMeasureScanner = false })
        } else if (showObservationScanner && selected != null) {
            ScannerObservationScreen(departmentId = selected.id, departmentTitle = selected.title, onBack = { showObservationScanner = false })
        } else if (showHealthScanner) {
            ScannerHealthScreen(onBack = { showHealthScanner = false })
        } else if (selected == null) {
            Text("One phone. Many possibilities.", color = NeaRerPalette.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(
                "What would you like to look at today? Choose a scanner and NeaRer will guide you.",
                color = NeaRerPalette.TextMuted,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = NeaRerPalette.Panel
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier.size(92.dp).scale(pulse).background(
                            color = NeaRerPalette.Gold.copy(alpha = 0.10f),
                            shape = CircleShape
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("◎", color = NeaRerPalette.Gold, fontSize = 54.sp, fontWeight = FontWeight.Light)
                    }
                    Text("Your first Scanner tools are ready", color = NeaRerPalette.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Start with documents, QR and barcodes, sound readings or photo colours. More scanners are being built.",
                        color = NeaRerPalette.TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
            if (recentActivity.isNotEmpty()) {
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = NeaRerPalette.Panel) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("RECENT SCANNER ACTIVITY", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("CLEAR", color = NeaRerPalette.TextMuted, fontSize = 10.sp, modifier = Modifier.clickable {
                                ScannerHistoryStore.clear(context)
                                recentActivity = emptyList()
                            })
                        }
                        recentActivity.take(5).forEach { entry ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(entry.title, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(entry.detail, color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                                    entry.quality?.let { Text("Quality: $it", color = NeaRerPalette.Gold, fontSize = 9.sp) }
                                    entry.limitation?.let { Text(it, color = NeaRerPalette.TextMuted, fontSize = 9.sp, lineHeight = 12.sp) }
                                }
                                Text("REMOVE", color = NeaRerPalette.TextMuted, fontSize = 9.sp, modifier = Modifier.clickable {
                                    ScannerHistoryStore.delete(context, entry.id)
                                    recentActivity = recentActivity.filterNot { it.id == entry.id }
                                })
                            }
                        }
                        Text("Only basic activity is saved here. Health photos, notes and raw QR contents are not stored in this list.", color = NeaRerPalette.TextMuted, fontSize = 9.sp, lineHeight = 13.sp)
                    }
                }
            }
            Text("EXPLORE SCANNERS", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(ScannerCatalog.departments, key = { it.id }) { department ->
                    ScannerDepartmentCard(
                        department = department,
                        onClick = { selectedDepartmentId = department.id }
                    )
                }
            }
        } else {
            Text(selected.title, color = NeaRerPalette.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(selected.description, color = NeaRerPalette.TextMuted, fontSize = 14.sp, lineHeight = 21.sp)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = NeaRerPalette.Panel
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(scannerStatusLabel(selected.availability), color = scannerStatusColor(selected.availability), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        when (selected.availability) {
                            ScannerAvailability.AVAILABLE_OFFLINE -> "This tool is available on your phone and processes its scan locally, without an internet connection."
                            ScannerAvailability.GUIDED_AVAILABLE_OFFLINE -> "Guided self-checks and a manual breathing count are available offline. Medical screening and automatic measurements are not yet validated."
                            ScannerAvailability.OFFLINE_FIRST_PLANNED -> "This scanner is planned to work on your phone without internet or AI. Its tools are still being built."
                            ScannerAvailability.COMING_SOON -> "This scanner needs more development or advanced recognition. It will appear here when it is ready."
                            ScannerAvailability.NEEDS_VALIDATION -> "We are checking which phone features can do this safely and reliably before making promises."
                        },
                        color = NeaRerPalette.TextPrimary,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                }
            }
            if (selected.id == "health") {
                Button(
                    onClick = { showHealthScanner = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                ) { Text("START A GUIDED HEALTH CHECK", fontWeight = FontWeight.Bold) }
                Text("Friendly step-by-step self-checks, plus a manual breathing count. No diagnosis and no external equipment.", color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
            if (selected.id == "documents") {
                Button(
                    onClick = { showDocumentCapture = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                ) { Text("SCAN PAGES TO PDF", fontWeight = FontWeight.Bold) }
                Text(
                    "Capture several pages, choose any page to rotate or remove, rearrange their order, make one PDF, and export it using your phone’s file picker.",
                    color = NeaRerPalette.TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
            if (selected.id == "sound") {
                Button(
                    onClick = { showSoundScanner = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                ) { Text("LISTEN AND MEASURE SOUND", fontWeight = FontWeight.Bold) }
                Text("Take a short microphone reading. Sound level and rough pitch are estimated on this phone.", color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
            if (selected.id == "fashion" || selected.id == "art") {
                Button(
                    onClick = { showColorScanner = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                ) { Text("FIND COLOURS IN A PHOTO", fontWeight = FontWeight.Bold) }
                Text("Choose a photo to find its main colours. This helps compare clothing, fabric, paint and artwork; it does not identify the exact material.", color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
            if (selected.id == "vehicles") {
                Button(onClick = { showSoundScanner = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("TAKE A BASIC SOUND READING", fontWeight = FontWeight.Bold) }
                Text("Record a rough sound level and pitch estimate near a machine. It cannot identify faults or replace a mechanic's inspection.", color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
            if (selected.id == "space") {
                Button(onClick = { showMeasureScanner = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("ESTIMATE SIZE FROM A PHOTO", fontWeight = FontWeight.Bold) }
                Text("Use a known-size object in the same photo as a guide. This is a rough estimate, not a measuring instrument.", color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
            if (selected.id == "interaction") {
                Button(onClick = { showMotionScanner = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("MEASURE PHONE MOVEMENT", fontWeight = FontWeight.Bold) }
                Text("Read movement from your phone's accelerometer. This does not assess balance, walking ability or health.", color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
            if (selected.id in setOf("nature", "vehicles", "learning", "objects", "art")) {
                Button(onClick = { showObservationScanner = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("OPEN MY OBSERVATION NOTES", fontWeight = FontWeight.Bold) }
                Text("Save your own descriptions and reminders privately on this phone. Automatic identification is not included.", color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
            if (selected.id == "objects") {
                Button(
                    onClick = { showCodeReader = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                ) { Text("SCAN A QR CODE OR BARCODE", fontWeight = FontWeight.Bold) }
                Text(
                    "Read codes with your camera. The scan happens on this phone and works without internet.",
                    color = NeaRerPalette.TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
            Text(
                "We'll explain every step in simple words. You will be able to pause, repeat instructions and choose what gets saved.",
                color = NeaRerPalette.TextMuted,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { selectedDepartmentId = null },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
            ) { Text("BACK TO ALL SCANNERS", fontWeight = FontWeight.Bold) }
        }

        if (selected == null && !showCodeReader) {
            Button(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
            ) { Text("BACK TO NEARER") }
        }
    }
}

@Composable
private fun ScannerDepartmentCard(
    department: ScannerDepartment,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(17.dp),
        color = NeaRerPalette.Panel
    ) {
        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(scannerGlyph(department.id), color = NeaRerPalette.Gold, fontSize = 25.sp)
            Text(department.title, color = NeaRerPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(
                scannerStatusLabel(department.availability),
                color = scannerStatusColor(department.availability),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun scannerStatusLabel(status: ScannerAvailability): String = when (status) {
    ScannerAvailability.AVAILABLE_OFFLINE -> "AVAILABLE OFFLINE"
    ScannerAvailability.GUIDED_AVAILABLE_OFFLINE -> "GUIDED CHECKS AVAILABLE"
    ScannerAvailability.OFFLINE_FIRST_PLANNED -> "IN DEVELOPMENT"
    ScannerAvailability.COMING_SOON -> "COMING SOON"
    ScannerAvailability.NEEDS_VALIDATION -> "NEEDS TESTING"
}

private fun scannerStatusColor(status: ScannerAvailability): Color = when (status) {
    ScannerAvailability.AVAILABLE_OFFLINE -> NeaRerPalette.Mint
    ScannerAvailability.GUIDED_AVAILABLE_OFFLINE -> NeaRerPalette.Gold
    ScannerAvailability.OFFLINE_FIRST_PLANNED -> NeaRerPalette.Gold
    ScannerAvailability.COMING_SOON -> NeaRerPalette.TextMuted
    ScannerAvailability.NEEDS_VALIDATION -> NeaRerPalette.Mint
}

private fun scannerGlyph(id: String): String = when (id) {
    "health" -> "✚"
    "documents" -> "▤"
    "objects" -> "⬡"
    "nature" -> "❀"
    "vehicles" -> "◈"
    "space" -> "⌗"
    "sound" -> "♫"
    "learning" -> "✎"
    "fashion" -> "◇"
    "art" -> "✧"
    "interaction" -> "◎"
    else -> "◉"
}
