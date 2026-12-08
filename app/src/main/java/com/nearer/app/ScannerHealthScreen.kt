package com.nearer.app

import android.speech.tts.TextToSpeech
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.concurrent.atomic.AtomicReference

@Composable
internal fun ScannerHealthScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var guidedSession by remember { mutableStateOf(ScannerGuidedSessionState()) }
    var showGuidedCamera by remember { mutableStateOf(false) }
    var showPulseCheck by remember { mutableStateOf(false) }
    var showAudioCheck by remember { mutableStateOf(false) }
    var showRearPhotoCheck by remember { mutableStateOf(false) }
    var offlineVoiceReady by remember { mutableStateOf(false) }
    var speechEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        val holder = AtomicReference<TextToSpeech?>(null)
        val engine = TextToSpeech(context) { status ->
            val tts = holder.get()
            if (status == TextToSpeech.SUCCESS && tts != null) {
                val voice = tts.voices.orEmpty().firstOrNull {
                    !it.isNetworkConnectionRequired && it.locale.language == Locale.getDefault().language
                } ?: tts.voices.orEmpty().firstOrNull { !it.isNetworkConnectionRequired }
                if (voice != null) {
                    tts.voice = voice
                    tts.setSpeechRate(0.94f)
                    offlineVoiceReady = true
                }
            }
        }
        holder.set(engine)
        speechEngine = engine
        onDispose {
            holder.getAndSet(null)?.let { it.stop(); it.shutdown() }
            speechEngine = null
            offlineVoiceReady = false
        }
    }
    val stepIndex = guidedSession.stepIndex
    var breathing by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(30) }
    var breathCount by remember { mutableIntStateOf(0) }
    var breathResult by remember { mutableIntStateOf(-1) }
    var symptomNote by remember { mutableStateOf("") }
    var privateHealthNote by remember { mutableStateOf("") }
    var savedHealthRecords by remember { mutableStateOf<List<ScannerHealthRecord>>(emptyList()) }
    var recordMessage by remember { mutableStateOf("") }
    var reportMessage by remember { mutableStateOf("") }
    val reportScope = rememberCoroutineScope()
    val healthRecordStore = remember(context) { ScannerHealthRecordStore(File(context.filesDir, "health-records")) }
    val healthTimeline = ScannerHealthTimeline.summarize(savedHealthRecords)
    val reportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { destination: Uri? ->
        if (destination != null) {
            val recordsToExport = savedHealthRecords.toList()
            reportScope.launch {
                reportMessage = "Preparing your private notes…"
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val output = context.contentResolver.openOutputStream(destination)
                            ?: throw IllegalStateException("The chosen location could not be opened.")
                        output.bufferedWriter(Charsets.UTF_8).use { writer ->
                            writer.write(ScannerHealthReportFormatter.format(recordsToExport, System.currentTimeMillis()))
                        }
                    }
                }
                reportMessage = if (result.isSuccess) "Your report was saved to the location you chose." else "We could not save the report. Please choose another location."
            }
        }
    }

    LaunchedEffect(healthRecordStore) { savedHealthRecords = healthRecordStore.list() }

    LaunchedEffect(breathing) {
        if (breathing) {
            while (secondsLeft > 0) {
                delay(1_000)
                secondsLeft -= 1
            }
            breathing = false
            breathResult = ScannerBreathingTools.perMinute(breathCount, 30) ?: -1
        }
    }

    val selected = if (guidedSession.stage == ScannerGuidedSessionStage.ACTIVE) ScannerHealthGuides.find(guidedSession.guideId.orEmpty()) else null
    val pausedGuide = if (guidedSession.stage == ScannerGuidedSessionStage.PAUSED) ScannerHealthGuides.find(guidedSession.guideId.orEmpty()) else null
    fun startGuide(guideId: String) {
        val guide = ScannerHealthGuides.find(guideId) ?: return
        guidedSession = ScannerGuidedSessionReducer.reduce(guidedSession, ScannerGuidedSessionAction.Start(guide.id, guide.steps.size))
    }
    Column(
        modifier = Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("YOUR PERSONAL HEALTH SPACE", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, letterSpacing = 1.2.sp)
                Text("Your health,\nunderstood.", color = NeaRerPalette.TextPrimary, fontSize = 27.sp, lineHeight = 32.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Text("Let's take a calm, closer look at how you're feeling. Choose a check and I'll guide you one step at a time.", color = NeaRerPalette.TextMuted, fontSize = 13.sp, lineHeight = 20.sp)
                Button(
                    onClick = { showGuidedCamera = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                ) { Text("START HEALTH EXAMINATION", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) }
                Text("Uses your phone's camera when you choose to begin. No extra equipment.", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }
        Text("MORE WAYS TO CHECK IN", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, letterSpacing = 1.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { showRearPhotoCheck = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("PHOTO", fontSize = 10.sp) }
            Button(onClick = { showPulseCheck = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("PULSE*", fontSize = 10.sp) }
            Button(onClick = { showAudioCheck = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("VOICE", fontSize = 10.sp) }
        }
        Text("A little guidance, at your pace", color = NeaRerPalette.TextPrimary, fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Text(
            "You can pause, go back or repeat an instruction whenever you need. You decide what to save.",
            color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp
        )
        Button(
            onClick = {
                val words = selected?.steps?.getOrNull(stepIndex)
                    ?: "Welcome to NeaRer Health Scanner. Choose a guided check or try the manual breathing count. These tools do not diagnose illness."
                speechEngine?.speak(words, TextToSpeech.QUEUE_FLUSH, null, "health-guidance")
            },
            enabled = offlineVoiceReady,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
        ) { Text(if (offlineVoiceReady) "▶  HEAR THE INSTRUCTIONS" else "TEXT GUIDANCE IS READY · OFFLINE VOICE UNAVAILABLE", fontSize = 10.sp) }
        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Your safety comes first", color = NeaRerPalette.Gold, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Text(
                    "NeaRer can help you notice things and keep track of changes. It cannot diagnose illness or replace a health professional. A normal phone result does not prove that everything is okay. Never delay urgent care for a phone check.",
                    color = NeaRerPalette.TextPrimary, fontSize = 12.sp, lineHeight = 18.sp
                )
            }
        }
        Text("*Pulse and other automatic measurements are experimental until properly validated. They are not medical readings.", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 15.sp)

        if (selected == null) {
            if (pausedGuide != null) {
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("YOUR CHECK IS PAUSED", color = NeaRerPalette.Gold, fontSize = 11.sp)
                        Text(pausedGuide.title, color = NeaRerPalette.TextPrimary, fontSize = 16.sp)
                        Text("You stopped at step ${stepIndex + 1} of ${pausedGuide.steps.size}. You can continue where you left off.", color = NeaRerPalette.TextMuted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { guidedSession = ScannerGuidedSessionReducer.reduce(guidedSession, ScannerGuidedSessionAction.Resume) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                            ) { Text("CONTINUE CHECK") }
                            Button(
                                onClick = { guidedSession = ScannerGuidedSessionReducer.reduce(guidedSession, ScannerGuidedSessionAction.Finish) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Midnight, contentColor = NeaRerPalette.TextPrimary)
                            ) { Text("END CHECK") }
                        }
                    }
                }
            }
            if (guidedSession.stage == ScannerGuidedSessionStage.COMPLETED) {
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("GUIDED CHECK COMPLETED", color = NeaRerPalette.Mint, fontSize = 11.sp)
                        Text("You reached the end of the steps. This is a guided observation, not a medical diagnosis.", color = NeaRerPalette.TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                        Button(
                            onClick = { guidedSession = ScannerGuidedSessionReducer.reduce(guidedSession, ScannerGuidedSessionAction.Finish) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                        ) { Text("BACK TO HEALTH CHECKS") }
                    }
                }
            }
            ScannerHealthBodyMap(
                onSelectGuide = { guideId -> startGuide(guideId) },
                onBreathing = {
                    breathCount = 0
                    secondsLeft = 30
                    breathResult = -1
                    breathing = true
                }
            )
            Text("CHOOSE A GUIDED CHECK", color = NeaRerPalette.Gold, fontSize = 10.sp)
            ScannerHealthGuides.guides.forEach { guide ->
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(guide.title, color = NeaRerPalette.TextPrimary, fontSize = 16.sp)
                        Text(guide.introduction, color = NeaRerPalette.TextMuted, fontSize = 12.sp)
                        Button(
                            onClick = { startGuide(guide.id) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                        ) { Text("START THIS CHECK") }
                    }
                }
            }
            Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Breathing count", color = NeaRerPalette.TextPrimary, fontSize = 16.sp)
                    Text("If you are resting and feel comfortable, watch the rise and fall of your chest or belly. Tap once for each breath during the 30-second count.", color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                    Text(if (breathing) "Time left: $secondsLeft seconds" else "Breaths counted: $breathCount", color = NeaRerPalette.Gold, fontSize = 18.sp)
                    if (breathing) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { breathCount = (breathCount + 1).coerceAtMost(60) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("COUNT A BREATH +1") }
                            Button(onClick = { breathing = false }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("STOP") }
                        }
                    } else {
                        Button(
                            onClick = { breathCount = 0; secondsLeft = 30; breathResult = -1; breathing = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                        ) { Text("START 30-SECOND COUNT") }
                    }
                    if (breathResult >= 0) {
                        Text("Estimated count: $breathResult breaths per minute", color = NeaRerPalette.Mint, fontSize = 15.sp)
                        Text("This is a manually counted estimate, not a diagnosis. Repeat when resting if the count was interrupted.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                        Button(onClick = {
                            val saved = healthRecordStore.save(ScannerHealthRecord(
                                examination = "Manual breathing count",
                                notes = "$breathResult breaths per minute",
                                observations = "Counted by the user over 30 seconds. Personal estimate, not a diagnosis."
                            ))
                            savedHealthRecords = healthRecordStore.list()
                            recordMessage = if (saved) "Breathing note saved privately." else "Could not save the breathing note."
                        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("SAVE THIS RESULT PRIVATELY") }
                    }
                }
            }
            Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("My private health notes", color = NeaRerPalette.Gold, fontSize = 16.sp)
                    Text("Write down what you noticed or what you want to discuss with a health professional. Notes stay on this phone and are encrypted.", color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                    Button(
                        onClick = { reportLauncher.launch("NeaRer-health-notes.txt") },
                        enabled = savedHealthRecords.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
                    ) { Text("EXPORT MY PRIVATE HEALTH NOTES") }
                    Text("The report contains your saved text notes and recorded breathing counts. It is written only after you choose a destination; exported copies are no longer protected by NeaRer's private storage.", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
                    if (reportMessage.isNotBlank()) Text(reportMessage, color = NeaRerPalette.Mint, fontSize = 11.sp)
                    OutlinedTextField(
                        value = privateHealthNote, onValueChange = { privateHealthNote = it },
                        modifier = Modifier.fillMaxWidth(), label = { Text("Your note") },
                        placeholder = { Text("For example: when it started and how I feel…") }, minLines = 2
                    )
                    Button(
                        onClick = {
                            val note = privateHealthNote.trim()
                            if (note.isNotEmpty()) {
                                val saved = healthRecordStore.save(ScannerHealthRecord(examination = "Personal health note", notes = note))
                                savedHealthRecords = healthRecordStore.list()
                                recordMessage = if (saved) "Saved privately on this phone." else "Could not save this note. Please try again."
                                if (saved) privateHealthNote = ""
                            }
                        },
                        enabled = privateHealthNote.isNotBlank(), modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                    ) { Text("SAVE MY NOTE") }
                    if (recordMessage.isNotBlank()) Text(recordMessage, color = NeaRerPalette.Mint, fontSize = 11.sp)
                    Surface(color = NeaRerPalette.Midnight, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("YOUR PRIVATE HEALTH TIMELINE", color = NeaRerPalette.Gold, fontSize = 11.sp)
                            Text("${healthTimeline.totalRecords} saved observation(s)", color = NeaRerPalette.TextPrimary, fontSize = 13.sp)
                            if (healthTimeline.latestBreathingPerMinute != null) {
                                Text("Latest manual breathing count: ${healthTimeline.latestBreathingPerMinute} per minute", color = NeaRerPalette.TextPrimary, fontSize = 12.sp)
                                if (healthTimeline.previousBreathingPerMinute != null) {
                                    val change = healthTimeline.breathingChange ?: 0
                                    val signed = if (change > 0) "+$change" else change.toString()
                                    Text("Previous count: ${healthTimeline.previousBreathingPerMinute} per minute · recorded difference: $signed", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                                }
                                Text("This compares your own saved counts only. It does not say whether a change is healthy or harmful.", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
                            } else {
                                Text("When you save more manual breathing counts, their recorded values will appear here for comparison.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                            }
                        }
                    }
                    savedHealthRecords.forEach { record ->
                        Surface(color = NeaRerPalette.Midnight, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(record.examination, color = NeaRerPalette.Gold, fontSize = 12.sp)
                                Text(SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault()).format(Date(record.createdAtMillis)), color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                                Text(record.notes, color = NeaRerPalette.TextPrimary, fontSize = 13.sp)
                                Text(record.status, color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                                Button(
                                    onClick = { healthRecordStore.delete(record.id); savedHealthRecords = healthRecordStore.list() },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
                                ) { Text("DELETE NOTE") }
                            }
                        }
                    }
                                        Text("Still being developed or validated", color = NeaRerPalette.Gold, fontSize = 13.sp)
                    Text("The pulse camera, photo capture and sound recording are experimental tools. They do not diagnose illness. Automatic skin or wound analysis, eye movement, tremor, posture, balance and circulation screening still need research and safety testing. We will not present them as medical results until their accuracy is properly checked.", color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        } else {
            Text(selected.title, color = NeaRerPalette.TextPrimary, fontSize = 22.sp)
            Text("STEP ${stepIndex + 1} OF ${selected.steps.size}", color = NeaRerPalette.Gold, fontSize = 11.sp)
            Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(selected.steps[stepIndex], color = NeaRerPalette.TextPrimary, fontSize = 17.sp, lineHeight = 25.sp)
                    Text(selected.boundary, color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
            if (selected.id == "symptoms") {
                OutlinedTextField(
                    value = symptomNote,
                    onValueChange = { symptomNote = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Your note (optional)") },
                    placeholder = { Text("Write what you have noticed, in your own words…") },
                    minLines = 3
                )
                Text("Save only what you choose. Your note is encrypted and kept on this phone.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                Button(onClick = {
                    val note = symptomNote.trim()
                    if (note.isNotEmpty()) {
                        val saved = healthRecordStore.save(ScannerHealthRecord(examination = selected.title, notes = note))
                        savedHealthRecords = healthRecordStore.list()
                        recordMessage = if (saved) "Your note was saved privately." else "Could not save your note."
                        if (saved) symptomNote = ""
                    }
                }, enabled = symptomNote.isNotBlank(), modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("SAVE NOTE PRIVATELY") }
                if (recordMessage.isNotBlank()) Text(recordMessage, color = NeaRerPalette.Mint, fontSize = 11.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { guidedSession = ScannerGuidedSessionReducer.reduce(guidedSession, ScannerGuidedSessionAction.Back) },
                    enabled = stepIndex > 0,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
                ) { Text("BACK") }
                Button(
                    onClick = {
                        guidedSession = ScannerGuidedSessionReducer.reduce(guidedSession, ScannerGuidedSessionAction.Next)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                ) { Text(if (stepIndex == selected.steps.lastIndex) "FINISH" else "NEXT STEP") }
            }
            Button(
                onClick = { guidedSession = ScannerGuidedSessionReducer.reduce(guidedSession, ScannerGuidedSessionAction.Pause) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
            ) { Text("PAUSE AND RETURN") }
        }
        Spacer(Modifier.size(4.dp))
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) {
            Text("BACK TO ALL SCANNERS")
        }
    }

    if (showGuidedCamera) ScannerHealthCameraFlow(onClose = { showGuidedCamera = false })
    if (showRearPhotoCheck) ScannerRearPhotoCheck(onClose = { showRearPhotoCheck = false })
    if (showPulseCheck) ScannerPulseCheck(onClose = { showPulseCheck = false })
    if (showAudioCheck) ScannerHealthAudioCheck(onClose = { showAudioCheck = false })
}
