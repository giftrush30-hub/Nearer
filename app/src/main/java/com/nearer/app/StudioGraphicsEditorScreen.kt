package com.nearer.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class StudioGraphicsTemplate(val label: String, val width: Int, val height: Int) {
    POSTER("Poster", 1080, 1350),
    SQUARE("Square post", 1080, 1080),
    BANNER("Wide banner", 1920, 1080);

    val ratio: Float get() = width.toFloat() / height.toFloat()
}

internal data class StudioGraphicsPalette(
    val label: String,
    val background: Int,
    val accent: Int,
    val foreground: Int
)

internal object StudioGraphicsPalettes {
    val all = listOf(
        StudioGraphicsPalette("Royal", 0xFF08162D.toInt(), 0xFFFFC94A.toInt(), 0xFFFFF8E8.toInt()),
        StudioGraphicsPalette("Warm", 0xFFF5EAD6.toInt(), 0xFF9A4E32.toInt(), 0xFF25201D.toInt()),
        StudioGraphicsPalette("Fresh", 0xFF103C38.toInt(), 0xFFBDE8C8.toInt(), 0xFFF4FFF6.toInt()),
        StudioGraphicsPalette("Plum", 0xFF2C1838.toInt(), 0xFFE7A9D4.toInt(), 0xFFFFF4FC.toInt())
    )
}

internal data class StudioGraphicsDesign(
    val title: String,
    val subtitle: String,
    val body: String,
    val footer: String,
    val palette: StudioGraphicsPalette
)

/** One renderer is shared by the on-screen preview and the full-resolution PNG export. */
internal object StudioGraphicsRenderer {
    fun render(width: Int, height: Int, design: StudioGraphicsDesign): Bitmap {
        require(width in 320..2400 && height in 320..2400) { "Design dimensions are outside the safe export range." }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = minOf(width / 1080f, height / 1080f)
        val palette = design.palette
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        bitmap.eraseColor(palette.background)

        paint.color = palette.accent
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 5f * scale
        canvas.drawRoundRect(RectF(width * .055f, height * .045f, width * .945f, height * .955f), 30f * scale, 30f * scale, paint)
        paint.style = Paint.Style.FILL
        canvas.drawCircle(width * .84f, height * .16f, width * .115f, paint)
        paint.color = palette.background
        canvas.drawCircle(width * .84f, height * .16f, width * .085f, paint)
        paint.color = palette.accent
        canvas.drawRoundRect(RectF(width * .08f, height * .72f, width * .92f, height * .735f), 8f * scale, 8f * scale, paint)

        val left = width * .105f
        val maxTextWidth = width * .79f
        var y = height * .27f
        y += drawWrapped(canvas, design.title.ifBlank { "Your big idea starts here" }, left, y,
            maxTextWidth, 70f * scale, palette.foreground, Paint.Align.LEFT, Paint.FAKE_BOLD_TEXT_FLAG)
        y += 28f * scale
        y += drawWrapped(canvas, design.subtitle, left, y, maxTextWidth, 34f * scale,
            palette.accent, Paint.Align.LEFT, Paint.FAKE_BOLD_TEXT_FLAG)
        y += 42f * scale
        drawWrapped(canvas, design.body, left, y, maxTextWidth, 28f * scale,
            palette.foreground, Paint.Align.LEFT, 0)
        val footer = design.footer.ifBlank { "MADE WITH NEARER STUDIO" }
        drawWrapped(canvas, footer.uppercase(), left, height * .84f, maxTextWidth, 23f * scale,
            palette.accent, Paint.Align.LEFT, Paint.FAKE_BOLD_TEXT_FLAG)
        return bitmap
    }

    /**
     * Wraps normal words and also breaks a single unspaced word that would otherwise
     * run beyond the canvas edge (for example a pasted URL or long business name).
     */
    internal fun wrapLines(value: String, paint: Paint, maxWidth: Float): List<String> {
        require(maxWidth > 0f)
        val lines = mutableListOf<String>()
        // Some headless Android test runtimes return zero for Paint.measureText.
        // Use a conservative glyph-width estimate only in that case; real devices
        // continue to use the actual platform font metrics.
        fun measuredWidth(text: String): Float {
            val actual = paint.measureText(text)
            val codePoints = text.codePointCount(0, text.length)
            val minimumPlausibleWidth = codePoints * paint.textSize * 0.1f
            return if (actual.isFinite() && actual >= minimumPlausibleWidth) actual
            else codePoints * paint.textSize * 0.55f
        }
        value.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach { word ->
            if (measuredWidth(word) <= maxWidth) {
                val previous = lines.lastOrNull()
                val candidate = if (previous.isNullOrEmpty()) word else "$previous $word"
                if (previous != null && measuredWidth(candidate) <= maxWidth) {
                    lines[lines.lastIndex] = candidate
                } else {
                    lines += word
                }
            } else {
                var remaining = word
                while (remaining.isNotEmpty()) {
                    var end = remaining.length
                    while (end > 1 && measuredWidth(remaining.substring(0, end)) > maxWidth) end--
                    // Keep UTF-16 surrogate pairs together when splitting emoji or other
                    // supplementary characters.
                    if (end < remaining.length && end > 0 &&
                        Character.isHighSurrogate(remaining[end - 1]) &&
                        Character.isLowSurrogate(remaining[end])) end--
                    if (end == 0) end = 1
                    lines += remaining.substring(0, end)
                    remaining = remaining.substring(end)
                }
            }
        }
        return lines
    }

    private fun drawWrapped(
        canvas: Canvas,
        value: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        textSize: Float,
        color: Int,
        align: Paint.Align,
        extraFlags: Int
    ): Float {
        if (value.isBlank()) return 0f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.color = color
            this.textSize = textSize
            this.textAlign = align
            this.flags = this.flags or extraFlags
        }
        val lines = wrapLines(value, paint, maxWidth)
        val lineHeight = textSize * 1.18f
        val safeLines = lines.take(5)
        safeLines.forEachIndexed { index, line ->
            canvas.drawText(line, x, startY + index * lineHeight, paint)
        }
        return safeLines.size * lineHeight
    }
}

@Composable
internal fun StudioGraphicsEditorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var template by remember { mutableStateOf(StudioGraphicsTemplate.POSTER) }
    var palette by remember { mutableStateOf(StudioGraphicsPalettes.all.first()) }
    var title by remember { mutableStateOf("A better idea begins today") }
    var subtitle by remember { mutableStateOf("YOUR NEXT BIG MOMENT") }
    var body by remember { mutableStateOf("Share your event, celebrate a special day, or tell people about your business.") }
    var footer by remember { mutableStateOf("YOUR NAME  •  YOUR BUSINESS  •  YOUR STORY") }
    var status by remember { mutableStateOf("Your design stays on this phone. Nothing is uploaded.") }
    var exportedFile by remember { mutableStateOf<File?>(null) }
    var exporting by remember { mutableStateOf(false) }
    val saveCopyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { destination ->
        val source = exportedFile
        if (destination != null && source != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        val output = context.contentResolver.openOutputStream(destination)
                            ?: error("The selected save location is unavailable.")
                        source.inputStream().use { input -> output.use { input.copyTo(it) } }
                    }.isSuccess
                }
                status = if (saved) "A copy of your PNG was saved to the folder you chose."
                    else "Could not save the PNG there. Choose another folder and try again."
            }
        }
    }
    val preview = remember(template, palette, title, subtitle, body, footer) {
        val previewHeight = if (template == StudioGraphicsTemplate.POSTER) 450 else 320
        val previewWidth = (previewHeight * template.ratio).toInt().coerceAtLeast(320)
        StudioGraphicsRenderer.render(
            previewWidth,
            previewHeight,
            StudioGraphicsDesign(title, subtitle, body, footer, palette)
        )
    }
    // Text edits create a fresh preview bitmap. Release the previous one when
    // Compose replaces it so long editing sessions do not accumulate native pixels.
    DisposableEffect(preview) {
        onDispose {
            if (!preview.isRecycled) preview.recycle()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Midnight).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("‹  BACK TO STUDIO", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
        Text("Graphics Studio", color = White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Text("Make a flyer, poster, invitation or business advert. Start with the words, choose a style, then save your design as a PNG image.",
            color = Muted, fontSize = 12.sp, lineHeight = 18.sp)

        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Image(
                bitmap = preview.asImageBitmap(),
                contentDescription = "Live preview of your graphic design",
                modifier = Modifier.fillMaxWidth().padding(10.dp).clip(RoundedCornerShape(12.dp)).aspectRatio(template.ratio),
                contentScale = ContentScale.FillBounds
            )
        }

        Text("1. CHOOSE A SIZE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioGraphicsTemplate.entries.forEach { option ->
                Button(onClick = { template = option; exportedFile = null }, enabled = !exporting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (template == option) Mint else Panel,
                        contentColor = if (template == option) Midnight else White
                    )) { Text(option.label, fontSize = 10.sp) }
            }
        }

        Text("2. WRITE YOUR MESSAGE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = title, onValueChange = { title = it.take(100); exportedFile = null },
            modifier = Modifier.fillMaxWidth(), enabled = !exporting, label = { Text("Main heading") }, minLines = 2, maxLines = 3)
        OutlinedTextField(value = subtitle, onValueChange = { subtitle = it.take(80); exportedFile = null },
            modifier = Modifier.fillMaxWidth(), enabled = !exporting, label = { Text("Short line") }, singleLine = true)
        OutlinedTextField(value = body, onValueChange = { body = it.take(240); exportedFile = null },
            modifier = Modifier.fillMaxWidth(), enabled = !exporting, label = { Text("Details") }, minLines = 3, maxLines = 5)
        OutlinedTextField(value = footer, onValueChange = { footer = it.take(80); exportedFile = null },
            modifier = Modifier.fillMaxWidth(), enabled = !exporting, label = { Text("Name or contact line") }, singleLine = true)

        Text("3. PICK YOUR COLOURS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioGraphicsPalettes.all.forEach { option ->
                Button(onClick = { palette = option; exportedFile = null }, enabled = !exporting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (palette == option) Mint else Panel,
                        contentColor = if (palette == option) Midnight else White
                    )) { Text(option.label, fontSize = 10.sp) }
            }
        }

        Button(
            onClick = {
                if (exporting) return@Button
                exporting = true
                status = "Preparing your full-size design…"
                val selectedTemplate = template
                val design = StudioGraphicsDesign(title, subtitle, body, footer, palette)
                scope.launch {
                    val result = runCatching { withContext(Dispatchers.IO) {
                        val directory = File(context.filesDir, "studio-exports/graphics")
                        check(directory.isDirectory || directory.mkdirs()) { "Could not create the Studio export folder." }
                        val destination = File(directory, "nearer-design-${System.currentTimeMillis()}.png")
                        val bitmap = StudioGraphicsRenderer.render(
                            selectedTemplate.width, selectedTemplate.height, design
                        )
                        val temporary = File.createTempFile("graphics-", ".tmp", directory)
                        try {
                            FileOutputStream(temporary).use { stream ->
                                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) { "Could not encode the PNG image." }
                                stream.fd.sync()
                            }
                            StudioAtomicFilePublisher.publishPrepared(temporary, destination)
                        } finally {
                            bitmap.recycle()
                            if (temporary.exists()) temporary.delete()
                        }
                        check(destination.isFile && destination.length() > 0L) { "The PNG export is empty." }
                        destination
                    } }
                    result.onSuccess {
                        exportedFile = it
                        status = "Your design is saved as a full-size PNG in NeaRer Studio."
                    }.onFailure {
                        status = "Could not save this design: ${it.message ?: "storage error"}"
                    }
                    exporting = false
                }
            },
            enabled = !exporting,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight),
            shape = RoundedCornerShape(14.dp)
        ) { Text(if (exporting) "SAVING DESIGN…" else "SAVE DESIGN AS PNG", fontWeight = FontWeight.ExtraBold) }

        Text(status, color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        exportedFile?.let { file ->
            Button(
                onClick = { saveCopyLauncher.launch("NeaRer_Graphic_Design.png") },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)
            ) { Text("SAVE A COPY TO YOUR PHONE", fontWeight = FontWeight.Bold) }
            Button(
                onClick = {
                    runCatching {
                        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
                        context.startActivity(Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("image/png")
                                .putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                            "Share your NeaRer design"
                        ))
                    }.onFailure { status = "Could not share the PNG: ${it.message}" }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)
            ) { Text("SHARE YOUR DESIGN", fontWeight = FontWeight.Bold) }
        }
        Text("This first Graphics Studio release uses editable text, ready-made sizes and colour styles. It works offline and does not use AI. Photo layers, stickers and advanced layout tools are not included in this first release.",
            color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
    }
}
