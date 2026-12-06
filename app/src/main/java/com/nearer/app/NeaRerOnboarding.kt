package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class NeaRerAvatarChoice(
    val id: String, val glyph: String, val label: String, val tint: Color,
    val skin: Color, val hair: Color, val outfit: Color, val hairStyle: Int
)

private val NeaRerAvatarChoices = listOf(
    NeaRerAvatarChoice("aurora", "✦", "Aurora", Color(0xFF285D91), Color(0xFFF0C8A6), Color(0xFF382A3C), Color(0xFFD7B65C), 0),
    NeaRerAvatarChoice("spark", "✧", "Spark", Color(0xFF7655A5), Color(0xFF8F583F), Color(0xFF211E2B), Color(0xFF8B6EC5), 1),
    NeaRerAvatarChoice("wave", "≈", "Wave", Color(0xFF247C88), Color(0xFFE4B18A), Color(0xFF1D3446), Color(0xFF4B9EA6), 2),
    NeaRerAvatarChoice("sun", "☼", "Sunrise", Color(0xFF9A6A28), Color(0xFFA66B49), Color(0xFF2A1C17), Color(0xFFD78C3D), 3),
    NeaRerAvatarChoice("orbit", "◉", "Orbit", Color(0xFF425C86), Color(0xFFD49B73), Color(0xFF39251F), Color(0xFF5678A9), 0),
    NeaRerAvatarChoice("bloom", "❋", "Bloom", Color(0xFF9A5274), Color(0xFFF1C9B4), Color(0xFFB96E8C), Color(0xFFB45D83), 1),
    NeaRerAvatarChoice("leaf", "❧", "Leaf", Color(0xFF47745A), Color(0xFF9A664A), Color(0xFF1D2922), Color(0xFF568A64), 2),
    NeaRerAvatarChoice("star", "✴", "Starlight", Color(0xFF6B629D), Color(0xFFD8A17B), Color(0xFF3D2F5B), Color(0xFF8273C7), 3)
)


/**
 * Lightweight, locally drawn welcome artwork. It reuses the app's avatar illustrations
 * and Compose text instead of downloading photos, so onboarding works offline and stays small.
 */
@Composable
private fun NeaRerWelcomeArtwork() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeaRerAvatarBadge("bloom", Modifier.size(58.dp))
            NeaRerAvatarBadge("orbit", Modifier.size(78.dp))
            NeaRerAvatarBadge("spark", Modifier.size(58.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = Color(0xFF263D5B), shape = RoundedCornerShape(18.dp)) {
                Text("Hi there! 👋", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
            }
            Surface(color = Color(0xFF3B3150), shape = RoundedCornerShape(18.dp)) {
                Text("Let’s connect 💛", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
            }
        }
    }
}

@Composable
internal fun NeaRerAvatarBadge(avatarId: String, modifier: Modifier = Modifier) {
    val avatar = NeaRerAvatarChoices.firstOrNull { it.id == avatarId } ?: NeaRerAvatarChoices.first()
    Canvas(modifier = modifier.clip(CircleShape).background(avatar.tint)) {
        val w = size.width
        val h = size.height
        drawRoundRect(avatar.outfit, Offset(w * 0.08f, h * 0.70f), Size(w * 0.84f, h * 0.42f), CornerRadius(w * 0.28f, w * 0.28f))
        drawRoundRect(avatar.skin, Offset(w * 0.43f, h * 0.54f), Size(w * 0.14f, h * 0.20f), CornerRadius(w * 0.04f, w * 0.04f))
        drawCircle(avatar.hair, w * 0.275f, Offset(w * 0.5f, h * 0.39f))
        drawCircle(avatar.skin, w * 0.205f, Offset(w * 0.5f, h * 0.405f))
        drawArc(avatar.hair, 180f, 180f, true, Offset(w * 0.285f, h * 0.19f), Size(w * 0.43f, h * 0.42f))
        when (avatar.hairStyle) {
            1 -> {
                drawRoundRect(avatar.hair, Offset(w * 0.22f, h * 0.34f), Size(w * 0.12f, h * 0.40f), CornerRadius(w * 0.08f, w * 0.08f))
                drawRoundRect(avatar.hair, Offset(w * 0.66f, h * 0.34f), Size(w * 0.12f, h * 0.40f), CornerRadius(w * 0.08f, w * 0.08f))
            }
            2 -> {
                drawCircle(avatar.hair, w * 0.10f, Offset(w * 0.29f, h * 0.34f))
                drawCircle(avatar.hair, w * 0.10f, Offset(w * 0.71f, h * 0.34f))
                drawCircle(avatar.hair, w * 0.09f, Offset(w * 0.38f, h * 0.20f))
                drawCircle(avatar.hair, w * 0.09f, Offset(w * 0.62f, h * 0.20f))
            }
            3 -> drawRoundRect(avatar.hair, Offset(w * 0.30f, h * 0.18f), Size(w * 0.40f, h * 0.15f), CornerRadius(w * 0.08f, w * 0.08f))
        }
        drawCircle(Color(0xFF292532), w * 0.018f, Offset(w * 0.43f, h * 0.41f))
        drawCircle(Color(0xFF292532), w * 0.018f, Offset(w * 0.57f, h * 0.41f))
        drawLine(Color(0xFF8B4F4A), Offset(w * 0.46f, h * 0.51f), Offset(w * 0.54f, h * 0.51f), strokeWidth = w * 0.012f)
    }
}

internal data class NeaRerOnboardingQuestion(
    val id: String,
    val prompt: String,
    val options: List<String>,
    val emoji: String
)

internal data class NeaRerOnboardingPosition(val page: Int, val questionIndex: Int)

internal fun moveNeaRerOnboardingBack(position: NeaRerOnboardingPosition): NeaRerOnboardingPosition =
    if (position.page == 2 && position.questionIndex > 0) {
        position.copy(questionIndex = position.questionIndex - 1)
    } else if (position.page > 0) {
        position.copy(page = position.page - 1)
    } else {
        position
    }

internal fun moveNeaRerOnboardingNext(
    position: NeaRerOnboardingPosition,
    questionCount: Int
): NeaRerOnboardingPosition = when {
    position.page == 2 && position.questionIndex < questionCount - 1 ->
        position.copy(questionIndex = position.questionIndex + 1)
    position.page < 4 -> position.copy(page = position.page + 1)
    else -> position
}

internal fun skipNeaRerOnboardingQuestion(
    position: NeaRerOnboardingPosition,
    questionCount: Int
): NeaRerOnboardingPosition = if (position.questionIndex < questionCount - 1) {
    position.copy(questionIndex = position.questionIndex + 1)
} else {
    position.copy(page = 3)
}

internal fun skipAllNeaRerOnboardingQuestions(position: NeaRerOnboardingPosition): NeaRerOnboardingPosition =
    position.copy(page = 3)

internal fun normalizeNeaRerDisplayName(rawName: String): String =
    rawName.trim().replace(Regex("[\\r\\n|]"), " ").replace(Regex("\\s+"), " ").take(24)

internal fun updateNeaRerOnboardingSelection(
    questionId: String,
    selectedOptions: Set<String>,
    option: String
): Set<String> = if (questionId == "interests") {
    if (option in selectedOptions) selectedOptions - option else selectedOptions + option
} else {
    if (option in selectedOptions) emptySet() else setOf(option)
}

internal val NeaRerOnboardingQuestions = listOf(
    NeaRerOnboardingQuestion("personality", "Which words feel like you?", listOf("Calm", "Adventurous", "Creative", "Funny", "Thoughtful", "A little of everything"), "😊"),
    NeaRerOnboardingQuestion("reason", "What would you love to do here?", listOf("Chat with friends", "Share files", "Meet people", "Join groups", "Play games", "A bit of everything"), "💬"),
    NeaRerOnboardingQuestion("interests", "What do you enjoy?", listOf("Music", "Technology", "Sports", "Art", "Learning", "Movies"), "🎨"),
    NeaRerOnboardingQuestion("values", "What matters most to you?", listOf("Privacy", "Real friendship", "Creativity", "Community", "Freedom", "Keeping things simple"), "💛"),
    NeaRerOnboardingQuestion("free_time", "What do you like doing in your free time?", listOf("Listening to music", "Reading", "Gaming", "Creating things", "Exploring", "Relaxing"), "🌟"),
    NeaRerOnboardingQuestion("welcome", "How should NeaRer feel when you use it?", listOf("Warm and friendly", "Simple and quiet", "Fun and lively", "Surprise me"), "👋")
)

@Composable
internal fun NeaRerOnboarding(
    publicId: String,
    onComplete: (String, String, Uri?, Map<String, String>, String?) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var page by remember { mutableStateOf(0) }
    var questionIndex by remember { mutableStateOf(0) }
    BackHandler(enabled = page > 0) {
        val previous = moveNeaRerOnboardingBack(NeaRerOnboardingPosition(page, questionIndex))
        page = previous.page
        questionIndex = previous.questionIndex
    }
    var displayName by remember { mutableStateOf("") }
    var optionalPhoneNumber by remember { mutableStateOf("") }
    var avatarId by remember { mutableStateOf("orbit") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    val answers = remember { mutableStateMapOf<String, String>() }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            photoUri = uri
        }
    }
    val photoBitmap by produceState<Bitmap?>(initialValue = null, photoUri) {
        value = photoUri?.let { uri ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, bounds)
                    }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                    var sample = 1
                    while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, options)
                    }
                }.getOrNull()
            }
        }
    }
    val selectedPhotoBitmap = photoBitmap
    val pages = listOf("Welcome", "Your name", "A little about you", "Your look", "Your NeaRer ID")
    val cleanName = normalizeNeaRerDisplayName(displayName)
    val canContinue = page != 1 || cleanName.isNotBlank()

    Surface(modifier = Modifier.fillMaxSize(), color = NeaRerPalette.Midnight) {
        // Android's native sans-serif (Roboto on Android) keeps the clean, familiar reading feel.
        CompositionLocalProvider(LocalTextStyle provides NeaRerTypography.Body) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Image(painterResource(R.drawable.nearer_logo), contentDescription = "NeaRer", modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)))
                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text("Nea", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
                        Text("R", color = Color(0xFFFFD12D), fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
                        Text("er", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
                    }
                }
                Surface(color = Color(0xFF1B2C43), shape = RoundedCornerShape(50)) {
                    Text("💛  YOU’RE WELCOME", color = Color(0xFFB9CBE1), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp))
                }
            }
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                pages.forEachIndexed { index, _ ->
                    Box(modifier = Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if (index <= page) Color(0xFFFFD12D) else Color(0xFF26374D)))
                }
            }
            Spacer(Modifier.height(24.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("STEP ${page + 1} OF ${pages.size}", color = Color(0xFFFFD12D), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.7.sp)
                Text(pages[page], color = Color(0xFF8FA4BE), fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                when (page) {
                    0 -> "Hey there! 👋 Welcome to NeaRer."
                    1 -> "What should we call you? 😊"
                    2 -> "Tell us a little about you 💛"
                    3 -> "Let’s add your look! 🎨"
                    else -> "You’re all set! 🎉"
                },
                color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 33.sp, letterSpacing = (-0.35).sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                when (page) {
                    0 -> "One app, many possibilities. Chat, share, learn and have fun with your people — even offline."
                    1 -> "This is the name your friends will see. You can change it later."
                    2 -> "There are no wrong answers. Pick what feels right, or skip this part. 😊"
                    3 -> "Pick a friendly face or add your photo. You can always do this later."
                    else -> "Here’s your NeaRer ID! It helps people find you nearby."
                },
                color = Color(0xFFAAB9CC), fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 21.sp
            )
            Spacer(Modifier.height(28.dp))

            when (page) {
                0 -> {
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFF1D3858), Color(0xFF14263D), Color(0xFF17243A))))
                            .border(1.dp, Color(0x44FFD12D), RoundedCornerShape(28.dp))
                            .padding(vertical = 28.dp, horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Image(painterResource(R.drawable.nearer_logo), contentDescription = "NeaRer logo", modifier = Modifier.size(84.dp).clip(RoundedCornerShape(23.dp)))
                            Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                                Text("Nea", color = Color.White, fontSize = 31.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
                                Text("R", color = Color(0xFFFFD12D), fontSize = 31.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
                                Text("er", color = Color.White, fontSize = 31.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
                            }
                            NeaRerWelcomeArtwork()
                            Text("GOOD PEOPLE. GREAT CONNECTIONS.", color = Color(0xFFFFD12D), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.0.sp, textAlign = TextAlign.Center)
                            Text("Chat 💬   Share 📁   Create 🎬   Play 🎮   Learn 📚", color = Color(0xFFD1DDED), fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
                            Text("Your space to connect, create and feel at home. 🏡", color = Color(0xFF9FB2CC), fontSize = 12.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
                1 -> {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(24) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Your display name") },
                        placeholder = { Text("e.g. Gift, Daniel, Zee…") },
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = optionalPhoneNumber,
                        onValueChange = { value -> optionalPhoneNumber = value.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' || it == '(' || it == ')' }.take(24) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Phone number (optional)") },
                        placeholder = { Text("e.g. +234 800 000 0000") },
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(color = Color(0xFF172A43), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("🔒  Your number is optional. Your NeaRer ID is your main identity, and your number is kept on this device.", color = Color(0xFFB9CBE1), fontSize = 12.sp, textAlign = TextAlign.Start, lineHeight = 18.sp, modifier = Modifier.padding(14.dp))
                    }
                }
                2 -> {
                    val question = NeaRerOnboardingQuestions[questionIndex]
                    val selectedOptions = answers[question.id].orEmpty().split(" | ").filter { it.isNotBlank() }.toSet()
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                            NeaRerOnboardingQuestions.forEachIndexed { index, _ ->
                                Box(modifier = Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (index <= questionIndex) Color(0xFFFFD12D) else Color(0xFF30435C)))
                            }
                        }
                        Surface(color = Color(0xFF172A43), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text("${question.emoji}", fontSize = 34.sp)
                                Text("QUESTION ${questionIndex + 1} OF ${NeaRerOnboardingQuestions.size}", color = Color(0xFFFFD12D), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                                Text(question.prompt, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                                Text(if (question.id == "interests") "Pick as many as you like." else "Choose the one that feels most like you.", color = Color(0xFFB9CBE1), fontSize = 12.sp)
                                Text("Take your time. You can skip this if you like. 💛", color = Color(0xFF8195AF), fontSize = 11.sp)
                                question.options.chunked(2).forEach { optionRow ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                                        optionRow.forEach { option ->
                                            FilterChip(
                                                selected = option in selectedOptions,
                                                onClick = {
                                                    val updated = updateNeaRerOnboardingSelection(question.id, selectedOptions, option)
                                                    if (updated.isEmpty()) answers.remove(question.id)
                                                    else answers[question.id] = updated.joinToString(" | ")
                                                },
                                                label = { Text(option, fontSize = 11.sp) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (optionRow.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        Text("No right or wrong answers. This just helps make NeaRer feel more like your space. 💛", color = Color(0xFFB9CBE1), fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                }
                3 -> {
                    if (selectedPhotoBitmap != null) {
                        Image(selectedPhotoBitmap.asImageBitmap(), contentDescription = "Your chosen profile photo", modifier = Modifier.size(112.dp).clip(CircleShape))
                        Spacer(Modifier.height(10.dp))
                        Text("Looking good! 💛", color = Color(0xFFFFD12D), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    } else {
                        NeaRerAvatarBadge(avatarId, Modifier.size(112.dp))
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("PICK A FRIENDLY FACE 😊", color = Color(0xFF9FB2CC), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Spacer(Modifier.height(12.dp))
                    NeaRerAvatarChoices.chunked(4).forEach { rowChoices ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            rowChoices.forEach { choice ->
                                Column(
                                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                        .background(if (avatarId == choice.id && photoUri == null) Color(0xFF263D5B) else Color(0xFF17263A))
                                        .semantics { selected = avatarId == choice.id && photoUri == null }
                                        .clickable(role = Role.Button) { avatarId = choice.id; photoUri = null }.padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    NeaRerAvatarBadge(choice.id, Modifier.size(48.dp))
                                    Spacer(Modifier.height(5.dp))
                                    Text(choice.label, color = Color(0xFFDCE7F5), fontSize = 10.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Button(onClick = { photoPicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF244B78)), shape = RoundedCornerShape(14.dp)) { Text(if (photoUri == null) "Choose your photo 📷" else "Choose another photo") }
                    Text("No photo? No problem. You can change this any time.", color = Color(0xFFB9CBE1), fontSize = 12.sp, textAlign = TextAlign.Center)
                }
                4 -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFF203B5B), Color(0xFF14263D))))
                            .border(1.dp, Color(0x55FFD12D), RoundedCornerShape(24.dp))
                            .padding(vertical = 28.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (selectedPhotoBitmap != null) {
                                Image(selectedPhotoBitmap.asImageBitmap(), contentDescription = "Your profile photo", modifier = Modifier.size(64.dp).clip(CircleShape))
                            } else {
                                NeaRerAvatarBadge(avatarId, Modifier.size(64.dp))
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("🎉  YOUR NEARER ID  🎉", color = Color(0xFFFFD12D), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(cleanName.ifBlank { "NeaRer friend" }, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(publicId.ifBlank { "Preparing your ID…" }, color = Color(0xFFFFD12D), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                            Spacer(Modifier.height(8.dp))
                            Text("KEEP THIS ID SAFE", color = Color(0xFF9FB2CC), fontSize = 10.sp, letterSpacing = 1.5.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("This is yours! Share it with people you want to connect with on NeaRer. 💛", color = Color(0xFFB9CBE1), fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
                    Text("Your ID is not a password or a recovery key.", color = Color(0xFF8195AF), fontSize = 11.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { clipboard.setText(AnnotatedString(publicId)) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF244B78)),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("📋  Copy my NeaRer ID") }
                }
            }

            Spacer(Modifier.height(28.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (page > 0) {
                    Button(
                        onClick = {
                            val previous = moveNeaRerOnboardingBack(NeaRerOnboardingPosition(page, questionIndex))
                            page = previous.page
                            questionIndex = previous.questionIndex
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF26374D)),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Back") }
                }
                Button(
                    onClick = {
                        if (page == 4) {
                            onComplete(cleanName, avatarId, photoUri, answers.toMap(), optionalPhoneNumber.trim().ifBlank { null })
                        } else {
                            val next = moveNeaRerOnboardingNext(
                                NeaRerOnboardingPosition(page, questionIndex),
                                NeaRerOnboardingQuestions.size
                            )
                            page = next.page
                            questionIndex = next.questionIndex
                        }
                    },
                    enabled = canContinue,
                    modifier = Modifier.weight(if (page > 0) 1f else 1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD12D), contentColor = Color(0xFF152238)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (page == 4) "Let’s go! 🎉" else if (page == 2 && questionIndex < NeaRerOnboardingQuestions.lastIndex) "Next question  →" else if (page == 0) "Let’s get started 💛" else "Continue  →", fontWeight = FontWeight.Bold)
                }
            }
            if (page == 2) {
                Text("Skip this question", modifier = Modifier.padding(top = 10.dp).clickable(role = Role.Button) {
                    val next = skipNeaRerOnboardingQuestion(
                        NeaRerOnboardingPosition(page, questionIndex),
                        NeaRerOnboardingQuestions.size
                    )
                    page = next.page
                    questionIndex = next.questionIndex
                }, color = Color(0xFFB8C8DD), fontSize = 13.sp)
                Text("Skip all questions", modifier = Modifier.padding(top = 8.dp).clickable(role = Role.Button) {
                    val next = skipAllNeaRerOnboardingQuestions(NeaRerOnboardingPosition(page, questionIndex))
                    page = next.page
                    questionIndex = next.questionIndex
                }, color = Color(0xFFB8C8DD), fontSize = 13.sp)
            }
            if (page == 3) {
                Text("Skip for now", modifier = Modifier.padding(top = 14.dp).clickable(role = Role.Button) { photoUri = null; page = 4 }, color = Color(0xFFB8C8DD), fontSize = 13.sp)
            }
            Spacer(Modifier.height(20.dp))
            Text("No data needed to get started. You’re welcome here! 💛", color = Color(0xFF8FA4BE), fontSize = 11.sp, textAlign = TextAlign.Center)
        }
        }
    }
}


@Composable
internal fun NeaRerProfileEditor(
    currentName: String,
    currentAvatarId: String,
    currentPhotoPath: String?,
    onSave: (String, String, Uri?, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var name by remember(currentName) { mutableStateOf(currentName) }
    var avatarId by remember(currentAvatarId) { mutableStateOf(currentAvatarId) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var removePhoto by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { photoUri = uri; removePhoto = false }
    }
    val preview by produceState<Bitmap?>(initialValue = null, photoUri, currentPhotoPath, removePhoto) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val selectedUri = photoUri
                val selectedPath = currentPhotoPath
                if (removePhoto || (selectedUri == null && selectedPath == null)) {
                    null
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    if (selectedUri != null) {
                        context.contentResolver.openInputStream(selectedUri)?.use {
                            BitmapFactory.decodeStream(it, null, bounds)
                        }
                    } else {
                        BitmapFactory.decodeFile(selectedPath, bounds)
                    }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                        null
                    } else {
                        var sample = 1
                        while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
                        val options = BitmapFactory.Options().apply {
                            inSampleSize = sample
                            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                        }
                        if (selectedUri != null) {
                            context.contentResolver.openInputStream(selectedUri)?.use {
                                BitmapFactory.decodeStream(it, null, options)
                            }
                        } else {
                            BitmapFactory.decodeFile(selectedPath, options)
                        }
                    }
                }
            }.getOrNull()
        }
    }
    val loadedPreview = preview
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF17263A),
        title = { Text("Your NeaRer profile", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().height(420.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (loadedPreview != null) {
                    Image(loadedPreview.asImageBitmap(), contentDescription = "Profile photo preview", modifier = Modifier.size(92.dp).clip(CircleShape))
                } else {
                    NeaRerAvatarBadge(avatarId, Modifier.size(92.dp))
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Display name") }
                )
                Text("YOUR AVATAR", color = Color(0xFFFFD12D), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                NeaRerAvatarChoices.chunked(4).forEach { choices ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        choices.forEach { choice ->
                            Column(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .background(if (avatarId == choice.id && photoUri == null && (removePhoto || currentPhotoPath == null)) Color(0xFF263D5B) else Color(0xFF203047))
                                    .clickable { avatarId = choice.id; photoUri = null; removePhoto = true }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                NeaRerAvatarBadge(choice.id, Modifier.size(42.dp))
                                Text(choice.label, color = Color(0xFFDCE7F5), fontSize = 9.sp)
                            }
                        }
                    }
                }
                Button(
                    onClick = { picker.launch("image/*") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF244B78))
                ) { Text("Choose profile photo") }
                if (currentPhotoPath != null || photoUri != null) {
                    TextButton(onClick = { photoUri = null; removePhoto = true }) {
                        Text("Remove profile photo", color = Color(0xFFFFC1B8))
                    }
                }
                Text("Your name, avatar and photo stay on this phone until you share or back them up.", color = Color(0xFF9FB2CC), fontSize = 11.sp, textAlign = TextAlign.Center)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim().replace(Regex("\\s+"), " ").take(24), avatarId, photoUri, removePhoto) },
                enabled = name.isNotBlank()
            ) { Text("Save changes", color = Color(0xFFFFD12D), fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Color(0xFFB8C8DD)) }
        }
    )
}
