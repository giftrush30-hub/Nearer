package com.nearer.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    var search by remember { mutableStateOf("") }
    var showCodeReader by remember { mutableStateOf(false) }
    var showHealthScanner by remember { mutableStateOf(false) }
    var showDocumentCapture by remember { mutableStateOf(false) }
    var showSoundScanner by remember { mutableStateOf(false) }
    var showColorScanner by remember { mutableStateOf(false) }
    var showMotionScanner by remember { mutableStateOf(false) }
    var showMeasureScanner by remember { mutableStateOf(false) }
    var showObservationScanner by remember { mutableStateOf(false) }
    val selected = ScannerCatalog.findDepartment(selectedDepartmentId.orEmpty())

    BackHandler(enabled = showDocumentCapture || showSoundScanner || showColorScanner || showCodeReader ||
        showMotionScanner || showMeasureScanner || showObservationScanner || showHealthScanner || selectedDepartmentId != null || search.isNotBlank()) {
        when {
            showDocumentCapture -> showDocumentCapture = false
            showSoundScanner -> showSoundScanner = false
            showColorScanner -> showColorScanner = false
            showCodeReader -> showCodeReader = false
            showMotionScanner -> showMotionScanner = false
            showMeasureScanner -> showMeasureScanner = false
            showObservationScanner -> showObservationScanner = false
            showHealthScanner -> showHealthScanner = false
            selectedDepartmentId != null -> selectedDepartmentId = null
            search.isNotBlank() -> search = ""
        }
    }

    LaunchedEffect(showDocumentCapture, showSoundScanner, showColorScanner, showCodeReader, showMotionScanner, showMeasureScanner, showObservationScanner, showHealthScanner) {
        if (!showDocumentCapture && !showSoundScanner && !showColorScanner && !showCodeReader && !showMotionScanner && !showMeasureScanner && !showObservationScanner && !showHealthScanner) {
            recentActivity = ScannerHistoryStore.load(context)
        }
    }

    val transition = rememberInfiniteTransition(label = "scanner-orbit")
    val pulse by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scanner-orbit-scale"
    )

    Column(Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (selected == null) "NEARER SCANNER" else "SCANNER  /  ${selected.title.uppercase()}", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                Text("One phone. Many possibilities.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
            }
            Surface(shape = RoundedCornerShape(50), color = NeaRerPalette.Mint.copy(alpha = 0.10f)) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(6.dp).background(NeaRerPalette.Mint, CircleShape))
                    Text("OFFLINE-FIRST", color = NeaRerPalette.Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        when {
            showDocumentCapture -> ScannerDocumentCaptureScreen(onBack = { showDocumentCapture = false })
            showSoundScanner -> ScannerSoundScreen(onBack = { showSoundScanner = false })
            showColorScanner -> ScannerColorScreen(onBack = { showColorScanner = false }, departmentId = selected?.id ?: "fashion")
            showCodeReader -> ScannerCodeReaderScreen(onBack = { showCodeReader = false })
            showMotionScanner -> ScannerMotionScreen(onBack = { showMotionScanner = false })
            showMeasureScanner -> ScannerMeasureScreen(onBack = { showMeasureScanner = false })
            showObservationScanner && selected != null -> ScannerObservationScreen(departmentId = selected.id, departmentTitle = selected.title, onBack = { showObservationScanner = false })
            showHealthScanner -> ScannerHealthScreen(onBack = { showHealthScanner = false })
            selected == null -> {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    Text("Discover what your phone can do.", color = NeaRerPalette.TextPrimary, fontSize = 27.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold)
                    Text("Choose a tool. We’ll guide you gently, explain each step and keep your work on this phone.", color = NeaRerPalette.TextMuted, fontSize = 13.sp, lineHeight = 20.sp)

                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { selectedDepartmentId = "health" },
                        shape = RoundedCornerShape(26.dp),
                        color = Color(0xFF172941)
                    ) {
                        Box(Modifier.fillMaxWidth().padding(18.dp)) {
                            Box(Modifier.align(Alignment.TopEnd).size(112.dp).scale(pulse).background(NeaRerPalette.Gold.copy(alpha = 0.08f), CircleShape))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Surface(shape = RoundedCornerShape(50), color = NeaRerPalette.Gold.copy(alpha = 0.14f)) {
                                        Text("PERSONAL HEALTH", Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                    }
                                    Text("GUIDED", color = NeaRerPalette.Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                                Text("Your health,\nunderstood.", color = NeaRerPalette.TextPrimary, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
                                Text("A calm, step-by-step space for guided self-checks, breathing counts and private health notes.", color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(shape = RoundedCornerShape(14.dp), color = NeaRerPalette.Gold) {
                                        Text("START HEALTH CHECK", Modifier.padding(horizontal = 14.dp, vertical = 10.dp), color = NeaRerPalette.Midnight, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                    Text("No diagnosis. No extra device.", color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        ScannerQuickAction("▤", "Scan pages", "Create a PDF", Modifier.weight(1f)) { selectedDepartmentId = "documents" }
                        ScannerQuickAction("▦", "Read a code", "QR & barcodes", Modifier.weight(1f)) { selectedDepartmentId = "objects" }
                    }

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        placeholder = { Text("Find a scanner…", color = NeaRerPalette.TextMuted) },
                        leadingIcon = { Text("⌕", color = NeaRerPalette.Gold, fontSize = 22.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeaRerPalette.Gold,
                            unfocusedBorderColor = NeaRerPalette.Panel,
                            focusedTextColor = NeaRerPalette.TextPrimary,
                            unfocusedTextColor = NeaRerPalette.TextPrimary,
                            cursorColor = NeaRerPalette.Gold
                        )
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("EXPLORE ALL TOOLS", Modifier.weight(1f), color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                        Text("${ScannerCatalog.departments.size} areas", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                    }
                    val filtered = ScannerCatalog.departments.filter {
                        search.isBlank() || it.title.contains(search, true) || it.description.contains(search, true)
                    }
                    if (filtered.isEmpty()) {
                        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = NeaRerPalette.Panel) {
                            Text("No scanner matches that search yet. Try another word.", Modifier.padding(16.dp), color = NeaRerPalette.TextMuted, fontSize = 12.sp)
                        }
                    } else {
                        filtered.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { department ->
                                    ScannerDepartmentCard(department, Modifier.weight(1f)) { selectedDepartmentId = department.id }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    if (recentActivity.isNotEmpty()) {
                        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = NeaRerPalette.Panel) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("RECENT ACTIVITY", Modifier.weight(1f), color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                    Text("CLEAR", Modifier.clickable { ScannerHistoryStore.clear(context); recentActivity = emptyList() }.padding(4.dp), color = NeaRerPalette.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                                recentActivity.take(4).forEach { entry ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(Modifier.size(30.dp).background(NeaRerPalette.Midnight, CircleShape), contentAlignment = Alignment.Center) {
                                            Text("✓", color = NeaRerPalette.Mint, fontSize = 13.sp)
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(entry.title, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Text(entry.detail, color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                                            entry.quality?.let { Text("Quality: $it", color = NeaRerPalette.Gold, fontSize = 9.sp) }
                                            entry.limitation?.let { Text(it, color = NeaRerPalette.TextMuted, fontSize = 9.sp, lineHeight = 12.sp) }
                                        }
                                        Text("×", Modifier.clickable { ScannerHistoryStore.delete(context, entry.id); recentActivity = recentActivity.filterNot { item -> item.id == entry.id } }.padding(6.dp), color = NeaRerPalette.TextMuted, fontSize = 18.sp)
                                    }
                                }
                                Text("Health photos, private notes and raw QR contents are kept out of this general activity list.", color = NeaRerPalette.TextMuted, fontSize = 9.sp, lineHeight = 13.sp)
                            }
                        }
                    }
                    Text("Your scans stay on your phone. Sensitive health details are kept separately and only saved when you choose.", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 15.sp)
                    Button(onClick = onBack, Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("BACK TO NEARER") }
                    Spacer(Modifier.height(8.dp))
                }
            }
            else -> {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(selected.title, color = NeaRerPalette.TextPrimary, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    Text(selected.description, color = NeaRerPalette.TextMuted, fontSize = 14.sp, lineHeight = 21.sp)
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = NeaRerPalette.Panel) {
                        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text(scannerStatusLabel(selected.availability), color = scannerStatusColor(selected.availability), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                            Text(
                                when (selected.availability) {
                                    ScannerAvailability.AVAILABLE_OFFLINE -> "This tool works on your phone. Your scan is processed here, without internet."
                                    ScannerAvailability.GUIDED_AVAILABLE_OFFLINE -> "Guided self-checks and a manual breathing count are available offline. Medical screening and automatic measurements still need proper validation."
                                    ScannerAvailability.OFFLINE_FIRST_PLANNED -> "This tool is planned to work on your phone without internet or AI. It is still being built."
                                    ScannerAvailability.COMING_SOON -> "This tool needs more development or suitable offline recognition before it is ready."
                                    ScannerAvailability.NEEDS_VALIDATION -> "We are checking whether this can work safely and reliably on supported phones."
                                },
                                color = NeaRerPalette.TextPrimary, fontSize = 13.sp, lineHeight = 20.sp
                            )
                        }
                    }
                    when (selected.id) {
                        "health" -> ScannerActionPanel("Your health, understood.", "Friendly guided observations, breathing counts and private notes. This is not a diagnosis.", "START HEALTH EXAMINATION") { showHealthScanner = true }
                        "documents" -> ScannerActionPanel("Turn paper into a PDF.", "Capture several pages, crop and clean them up, arrange their order, then create and export one PDF.", "SCAN PAGES") { showDocumentCapture = true }
                        "objects" -> {
                            ScannerActionPanel("Read a code in seconds.", "Scan supported QR codes and barcodes directly on this phone. Internet is not needed.", "OPEN CODE SCANNER") { showCodeReader = true }
                            ScannerActionPanel("Keep your own catalogue.", "Add descriptions and reminders for objects and products. NeaRer does not guess what an object is.", "MY OBSERVATION NOTES") { showObservationScanner = true }
                        }
                        "sound", "vehicles" -> {
                            ScannerActionPanel("Listen more closely.", "Get a rough sound-level and pitch reading. It is not a calibrated meter or a machine-fault diagnosis.", "START SOUND READING") { showSoundScanner = true }
                            if (selected.id == "vehicles") ScannerActionPanel("Keep a condition record.", "Save your own notes about a vehicle or machine.", "MY OBSERVATION NOTES") { showObservationScanner = true }
                        }
                        "fashion", "art" -> {
                            ScannerActionPanel("Explore colours in a photo.", "Compare common colours in clothing, fabric, paint or artwork. Colour is affected by lighting; this does not identify exact materials.", "FIND PHOTO COLOURS") { showColorScanner = true }
                            if (selected.id == "art") ScannerActionPanel("Build a personal collection.", "Keep your own artwork descriptions and condition notes. No authenticity or valuation is claimed.", "MY COLLECTION NOTES") { showObservationScanner = true }
                        }
                        "space" -> ScannerActionPanel("Estimate a size from a photo.", "Use an object of known size in the same photo. Results are rough estimates, not precision measurements.", "ESTIMATE A SIZE") { showMeasureScanner = true }
                        "interaction" -> ScannerActionPanel("Explore phone movement.", "Read movement from the phone’s motion sensor. This does not assess health, balance or walking ability.", "START MOVEMENT READING") { showMotionScanner = true }
                        "nature", "learning" -> ScannerActionPanel("Keep useful field notes.", "Save your own observations and reminders privately on this phone. Automatic species or equation recognition is not included.", "OPEN MY NOTES") { showObservationScanner = true }
                    }
                    Text("We’ll explain each step in everyday language. You stay in control of what you capture and save.", color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                    Button(onClick = { selectedDepartmentId = null }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("BACK TO ALL SCANNERS", fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun ScannerQuickAction(glyph: String, title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(18.dp), color = NeaRerPalette.Panel) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(glyph, color = NeaRerPalette.Gold, fontSize = 23.sp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = NeaRerPalette.TextMuted, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun ScannerActionPanel(title: String, description: String, action: String, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = NeaRerPalette.Panel) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = NeaRerPalette.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(description, color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            Button(onClick = onClick, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text(action, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
        }
    }
}

@Composable
private fun ScannerDepartmentCard(department: ScannerDepartment, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(19.dp), color = NeaRerPalette.Panel) {
        Column(Modifier.padding(13.dp).height(116.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).background(NeaRerPalette.Gold.copy(alpha = 0.10f), CircleShape), contentAlignment = Alignment.Center) {
                    Text(scannerGlyph(department.id), color = NeaRerPalette.Gold, fontSize = 18.sp)
                }
                Spacer(Modifier.weight(1f))
                Text("›", color = NeaRerPalette.TextMuted, fontSize = 21.sp)
            }
            Text(department.title, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(scannerStatusLabel(department.availability), color = scannerStatusColor(department.availability), fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

private fun scannerStatusLabel(status: ScannerAvailability): String = when (status) {
    ScannerAvailability.AVAILABLE_OFFLINE -> "READY OFFLINE"
    ScannerAvailability.GUIDED_AVAILABLE_OFFLINE -> "GUIDED CHECKS"
    ScannerAvailability.OFFLINE_FIRST_PLANNED -> "IN DEVELOPMENT"
    ScannerAvailability.COMING_SOON -> "COMING SOON"
    ScannerAvailability.NEEDS_VALIDATION -> "NEEDS VALIDATION"
}

private fun scannerStatusColor(status: ScannerAvailability): Color = when (status) {
    ScannerAvailability.AVAILABLE_OFFLINE -> NeaRerPalette.Mint
    ScannerAvailability.GUIDED_AVAILABLE_OFFLINE -> NeaRerPalette.Gold
    ScannerAvailability.OFFLINE_FIRST_PLANNED -> NeaRerPalette.Gold
    ScannerAvailability.COMING_SOON -> NeaRerPalette.TextMuted
    ScannerAvailability.NEEDS_VALIDATION -> NeaRerPalette.Gold
}

private fun scannerGlyph(id: String): String = when (id) {
    "health" -> "✚"
    "documents" -> "▤"
    "objects" -> "▦"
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
