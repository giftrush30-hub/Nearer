package com.nearer.app

import android.net.Uri
import android.view.Choreographer
import android.view.SurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private object StudioFilamentInitializer {
    @Volatile private var initialized = false
    @Synchronized fun ensureInitialized() {
        if (!initialized) {
            Utils.init()
            initialized = true
        }
    }
}

/**
 * ModelViewer registers its own detach listener and destroys its Engine from that listener.
 * Android dispatches View.onDetachedFromWindow() before attach-state listeners, so release
 * the additional shared-scene assets here, before ModelViewer tears down the Engine.
 */
internal class StudioFilamentPreviewSurfaceView(
    context: android.content.Context,
    private val onSurfaceAttached: (SurfaceView) -> Unit,
    private val onBeforeSurfaceDetached: () -> Unit
) : SurfaceView(context) {
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        onSurfaceAttached(this)
    }

    override fun onDetachedFromWindow() {
        onBeforeSurfaceDetached()
        super.onDetachedFromWindow()
    }
}

internal fun readLocalGlb(
    context: android.content.Context,
    uri: Uri,
    maxBytes: Int = StudioGlbBoundedReader.DEFAULT_MAX_BYTES,
    onChunkRead: () -> Unit = {}
): ByteArray {
    val effectiveMaxBytes = minOf(maxBytes, StudioGlbBoundedReader.DEFAULT_MAX_BYTES)
    // Prefer the provider's descriptor so a known-oversized file is rejected before payload reads.
    // Some document providers do not expose an AssetFileDescriptor; retain the bounded stream fallback.
    val descriptor = runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")
    }.getOrNull()
    if (descriptor != null) {
        return descriptor.use { asset ->
            StudioGlbBoundedReader.rejectKnownSize(asset.length, effectiveMaxBytes)
            asset.createInputStream().use { input ->
                StudioGlbBoundedReader.read(
                    input,
                    maxBytes = effectiveMaxBytes,
                    expectedBytes = asset.length.takeIf { it >= 0L },
                    onChunkRead = onChunkRead
                )
            }
        }
    }
    return context.contentResolver.openInputStream(uri)?.use { input ->
        StudioGlbBoundedReader.read(input, maxBytes = effectiveMaxBytes, onChunkRead = onChunkRead)
    } ?: throw IllegalStateException("Could not open the selected file.")
}

@Composable
internal fun StudioFilament3DPreview(onBack: () -> Unit) {
    val context = LocalContext.current
    val scenePreferences = remember(context) { context.getSharedPreferences("nearer_studio_3d_scene", android.content.Context.MODE_PRIVATE) }
    var sceneActors by remember(context) { mutableStateOf(StudioFilamentMovieActorStore.load(context)) }
    var selectedActorIndex by remember(context) { mutableStateOf(0) }
    var selectedModelUri by remember(context) {
        mutableStateOf(sceneActors.firstOrNull()?.uri?.let(Uri::parse) ?: scenePreferences.getString("model_uri", null)?.let(Uri::parse))
    }
    var addActorAfterPicker by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<ModelViewer?>(null) }
    var previewSession by remember { mutableStateOf<StudioFilamentMultiActorPreviewSession?>(null) }
    var surfaceAttached by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Choose a 3D character file from your phone to begin.") }
    var animationCount by remember { mutableStateOf(0) }
    var animationIndex by remember(context) {
        mutableStateOf(sceneActors.firstOrNull()?.animationIndex ?: scenePreferences.getInt("animation_index", 0).coerceAtLeast(0))
    }
    var animationPlaying by remember { mutableStateOf(true) }
    var modelScale by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.scale ?: scenePreferences.getFloat("scale", 1f).coerceIn(0.1f, 4f)) }
    var modelRotationY by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.rotationYDegrees ?: scenePreferences.getFloat("rotation_y", 0f).coerceIn(-360f, 360f)) }
    var modelHeight by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.verticalOffset ?: scenePreferences.getFloat("height", 0f).coerceIn(-1f, 1f)) }
    var visibilityStart by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.visibilityStartFraction ?: 0f) }
    var visibilityEnd by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.visibilityEndFraction ?: 1f) }
    var animationStartSeconds by remember(context) { mutableStateOf((sceneActors.firstOrNull()?.animationStartMs ?: 0L) / 1_000f) }
    var animationEndSeconds by remember(context) { mutableStateOf((sceneActors.firstOrNull()?.animationEndMs ?: 1_800_000L) / 1_000f) }
    LaunchedEffect(animationIndex, selectedActorIndex) {
        scenePreferences.edit().putInt("animation_index", animationIndex).apply()
        StudioFilamentMovieActorStore.updateAnimation(context, selectedActorIndex, animationIndex)
        sceneActors = StudioFilamentMovieActorStore.load(context)
    }
    LaunchedEffect(modelScale, modelRotationY, modelHeight, selectedActorIndex) {
        delay(180)
        scenePreferences.edit().putFloat("scale", modelScale)
            .putFloat("rotation_y", modelRotationY).putFloat("height", modelHeight).apply()
        StudioFilamentMovieActorStore.updateTransform(
            context, selectedActorIndex, modelScale, modelRotationY, modelHeight
        )
        sceneActors = StudioFilamentMovieActorStore.load(context)
    }
    LaunchedEffect(visibilityStart, visibilityEnd, selectedActorIndex) {
        delay(180)
        val start = visibilityStart.coerceIn(0f, 0.99f)
        val end = visibilityEnd.coerceIn(start + 0.01f, 1f)
        StudioFilamentMovieActorStore.updateVisibilityWindow(context, selectedActorIndex, start, end)
        sceneActors = StudioFilamentMovieActorStore.load(context)
    }
    LaunchedEffect(animationStartSeconds, animationEndSeconds, selectedActorIndex) {
        delay(180)
        val startMs = (animationStartSeconds.coerceIn(0f, 1799f) * 1_000f).toLong()
        val endMs = (animationEndSeconds.coerceIn(startMs / 1_000f + 1f, 1800f) * 1_000f).toLong()
        StudioFilamentMovieActorStore.updateAnimationWindow(context, selectedActorIndex, startMs, endMs)
        sceneActors = StudioFilamentMovieActorStore.load(context)
    }
    LaunchedEffect(previewSession, sceneActors) {
        runCatching { previewSession?.updateActors(sceneActors) }
            .onFailure { status = "Could not update the multi-character preview: ${it.message ?: "invalid settings"}" }
    }
    LaunchedEffect(previewSession, selectedActorIndex) {
        animationCount = previewSession?.animationCount(selectedActorIndex) ?: 0
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val canRemember = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }.isSuccess
            if (canRemember) {
                runCatching {
                    sceneActors = if (addActorAfterPicker) {
                        StudioFilamentMovieActorStore.add(context, uri.toString())
                    } else if (sceneActors.isEmpty()) {
                        StudioFilamentMovieActorStore.add(context, uri.toString())
                    } else {
                        StudioFilamentMovieActorStore.replace(context, selectedActorIndex, uri.toString())
                    }
                }.onSuccess {
                    sceneActors = StudioFilamentMovieActorStore.load(context)
                    if (addActorAfterPicker) selectedActorIndex = sceneActors.lastIndex
                    selectedModelUri = uri
                    val active = sceneActors.getOrNull(selectedActorIndex)
                    modelScale = active?.scale ?: 1f
                    modelRotationY = active?.rotationYDegrees ?: 0f
                    modelHeight = active?.verticalOffset ?: 0f
                    visibilityStart = active?.visibilityStartFraction ?: 0f
                    visibilityEnd = active?.visibilityEndFraction ?: 1f
                    animationStartSeconds = (active?.animationStartMs ?: 0L) / 1_000f
                    animationEndSeconds = (active?.animationEndMs ?: 1_800_000L) / 1_000f
                    animationIndex = active?.animationIndex ?: 0
                    status = if (addActorAfterPicker) {
                        "Character added to your offline movie scene. Choose each character below to adjust it."
                    } else {
                        "Character selected. Preparing the offline 3D preview…"
                    }
                }.onFailure {
                    status = it.message ?: "Could not add this character to the scene."
                }
            } else {
                selectedModelUri = uri
                status = "This file provider does not allow lasting access. The model can be previewed now, but cannot be included in a saved movie scene."
            }
            addActorAfterPicker = false
        } else {
            addActorAfterPicker = false
        }
    }

    LaunchedEffect(viewer, sceneActors.map { it.uri }) {
        val activeViewer = viewer ?: return@LaunchedEffect
        if (sceneActors.isEmpty()) {
            runCatching { previewSession?.replaceActors(emptyList()) }
            animationCount = 0
            status = "Choose a local GLB character to begin."
            return@LaunchedEffect
        }
        status = "Getting your characters ready on this phone…"
        val sources = try {
            withContext(Dispatchers.IO) {
                val ioContext = currentCoroutineContext()
                val knownSizes = sceneActors.map { actor ->
                    ioContext.ensureActive()
                    runCatching {
                        context.contentResolver.openAssetFileDescriptor(Uri.parse(actor.uri), "r")
                            ?.use { it.length.takeIf { size -> size >= 0L } }
                    }.getOrNull()
                }
                val aggregateLimit = StudioFilamentMultiActorFramePolicy.MAX_TOTAL_GLB_BYTES
                val knownTotal = knownSizes.filterNotNull().fold(0L) { total, size ->
                    if (size > aggregateLimit - total) aggregateLimit + 1L else total + size
                }
                require(knownTotal <= aggregateLimit) {
                    "The combined character files exceed the 96 MiB scene import limit."
                }

                var remainingBytes = StudioFilamentMultiActorFramePolicy.MAX_TOTAL_GLB_BYTES
                val loadedSources = mutableListOf<Pair<StudioFilamentStoredActor, ByteArray>>()
                for (actor in sceneActors) {
                    ioContext.ensureActive()
                    require(remainingBytes > 0L) {
                        "The combined character files exceed the 96 MiB scene import limit."
                    }
                    val perActorLimit = minOf(
                        StudioGlbBoundedReader.DEFAULT_MAX_BYTES.toLong(),
                        remainingBytes
                    ).toInt()
                    val bytes = readLocalGlb(
                        context,
                        Uri.parse(actor.uri),
                        maxBytes = perActorLimit,
                        onChunkRead = { ioContext.ensureActive() }
                    )
                    remainingBytes -= bytes.size.toLong()
                    loadedSources.add(actor to bytes)
                }
                loadedSources
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            status = "Could not open the character files: ${failure.message ?: "Please choose another file."}"
            return@LaunchedEffect
        }
        runCatching {
            val session = previewSession ?: StudioFilamentMultiActorPreviewSession(activeViewer)
                .also { previewSession = it }
            session.replaceActors(sources)
            session.updateActors(sceneActors)
            animationCount = session.animationCount(selectedActorIndex)
            status = "${sceneActors.size} character(s) loaded offline. Timing preview uses a 30-minute guide; export uses your movie length. Opacity, masks and blend modes are applied during export."
        }.onFailure {
            status = "Could not load these characters: ${it.message ?: "This file may not be supported."}"
        }
    }

    // A remembered Choreographer callback outlives recompositions. Read the latest
    // viewer/session/play state instead of capturing the initial null/playing values.
    val currentViewer by rememberUpdatedState(viewer)
    val currentPreviewSession by rememberUpdatedState(previewSession)
    val currentAnimationPlaying by rememberUpdatedState(animationPlaying)
    val frameLoopActive = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    val frameCallback = remember {
        object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!frameLoopActive.get()) return
                currentPreviewSession?.render(frameTimeNanos, currentAnimationPlaying)
                    ?: currentViewer?.render(frameTimeNanos)
                if (frameLoopActive.get()) Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }
    DisposableEffect(frameCallback, surfaceAttached) {
        if (surfaceAttached) {
            frameLoopActive.set(true)
            Choreographer.getInstance().postFrameCallback(frameCallback)
        } else {
            frameLoopActive.set(false)
            Choreographer.getInstance().removeFrameCallback(frameCallback)
        }
        onDispose {
            // Stop callbacks before releasing the extra gltfio assets and their shared Engine.
            frameLoopActive.set(false)
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            runCatching { currentPreviewSession?.close() }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Midnight).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("‹  BACK", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold,                modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Text("3D CHARACTER EDITOR", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Text("Add a character to your movie and make it move", color = White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
        Text("Choose a 3D character file (.GLB) saved on your phone. Move around the picture with your fingers. Your character and its built-in movements work without internet.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
            AndroidView(
                factory = { viewContext ->
                    StudioFilamentPreviewSurfaceView(
                        context = viewContext,
                        onSurfaceAttached = { surface ->
                            StudioFilamentInitializer.ensureInitialized()
                            val modelViewer = ModelViewer(surface)
                            surface.setOnTouchListener(modelViewer)
                            viewer = modelViewer
                            surfaceAttached = true
                        },
                        onBeforeSurfaceDetached = {
                            // This runs from SurfaceView.onDetachedFromWindow(), before
                            // ModelViewer's later OnAttachStateChangeListener destroys Engine.
                            frameLoopActive.set(false)
                            Choreographer.getInstance().removeFrameCallback(frameCallback)
                            runCatching { currentPreviewSession?.close() }
                            previewSession = null
                            viewer = null
                            surfaceAttached = false
                        }
                    )
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        Text(status, color = Mint, fontSize = 11.sp, lineHeight = 16.sp)
        Button(onClick = { addActorAfterPicker = false; picker.launch(arrayOf("model/gltf-binary", "application/octet-stream")) },
            modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)) {
            Text(if (selectedModelUri == null) "CHOOSE A 3D CHARACTER FILE" else "REPLACE SELECTED CHARACTER", fontWeight = FontWeight.ExtraBold)
        }
        Button(
            onClick = { addActorAfterPicker = true; picker.launch(arrayOf("model/gltf-binary", "application/octet-stream")) },
            enabled = sceneActors.size < StudioFilamentMovieActorStore.MAX_ACTORS,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)
        ) {
            Text("ADD ANOTHER CHARACTER · ${sceneActors.size} OF 7")
        }
        if (sceneActors.isNotEmpty()) {
            Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(10.dp).height(170.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("WHICH CHARACTER IS IN FRONT? · USE ↑ ↓", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    sceneActors.forEach { actor ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Button(
                                onClick = {
                                    selectedActorIndex = actor.index
                                    selectedModelUri = Uri.parse(actor.uri)
                                    modelScale = actor.scale
                                    modelRotationY = actor.rotationYDegrees
                                    modelHeight = actor.verticalOffset
                                    visibilityStart = actor.visibilityStartFraction
                                    visibilityEnd = actor.visibilityEndFraction
                                    animationStartSeconds = actor.animationStartMs / 1_000f
                                    animationEndSeconds = actor.animationEndMs / 1_000f
                                    animationIndex = actor.animationIndex
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (actor.index == selectedActorIndex) Midnight else Panel,
                                    contentColor = if (actor.index == selectedActorIndex) Gold else White
                                )
                            ) {
                                Text("CHARACTER ${actor.index + 1}${if (actor.index == selectedActorIndex) " · EDITING" else ""}", fontSize = 9.sp)
                            }
                            Button(
                                onClick = {
                                    val selectedUri = selectedModelUri?.toString()
                                    val updated = StudioFilamentMovieActorStore.move(context, actor.index, -1)
                                    sceneActors = updated
                                    selectedActorIndex = updated.indexOfFirst { it.uri == selectedUri }.coerceAtLeast(0)
                                },
                                enabled = actor.index > 0,
                                colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)
                            ) { Text("↑", fontSize = 10.sp) }
                            Button(
                                onClick = {
                                    val selectedUri = selectedModelUri?.toString()
                                    val updated = StudioFilamentMovieActorStore.move(context, actor.index, 1)
                                    sceneActors = updated
                                    selectedActorIndex = updated.indexOfFirst { it.uri == selectedUri }.coerceAtLeast(0)
                                },
                                enabled = actor.index < sceneActors.lastIndex,
                                colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)
                            ) { Text("↓", fontSize = 10.sp) }
                            Button(
                                onClick = {
                                    val selectedUriBeforeRemoval = selectedModelUri?.toString()
                                    val remaining = StudioFilamentMovieActorStore.remove(context, actor.index)
                                    sceneActors = remaining
                                    val selection = StudioFilamentActorSelectionPlanner.afterRemoval(
                                        remainingActors = remaining,
                                        removedIndex = actor.index,
                                        previouslySelectedUri = selectedUriBeforeRemoval
                                    )
                                    selectedActorIndex = selection.selectedIndex
                                    if (selection.selectionChanged) {
                                        val next = selection.selectedActor
                                        selectedModelUri = next?.uri?.let(Uri::parse)
                                        modelScale = next?.scale ?: 1f
                                        modelRotationY = next?.rotationYDegrees ?: 0f
                                        modelHeight = next?.verticalOffset ?: 0f
                                        visibilityStart = next?.visibilityStartFraction ?: 0f
                                        visibilityEnd = next?.visibilityEndFraction ?: 1f
                                        animationStartSeconds = (next?.animationStartMs ?: 0L) / 1_000f
                                        animationEndSeconds = (next?.animationEndMs ?: 1_800_000L) / 1_000f
                                        animationIndex = next?.animationIndex ?: 0
                                    }
                                    status = "Character removed from this movie scene."
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)
                            ) { Text("×", fontSize = 12.sp) }
                        }
                    }
                }
            }
        }
        if (selectedModelUri != null && animationCount >= 0) {
            Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("CHANGE THIS CHARACTER", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("SIZE · ${String.format("%.1f", modelScale)}×", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(value = modelScale, onValueChange = { modelScale = it }, valueRange = 0.1f..4f)
                    Text("TURN LEFT OR RIGHT · ${modelRotationY.toInt()}°", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(value = modelRotationY, onValueChange = { modelRotationY = it }, valueRange = -360f..360f)
                    Text("MOVE UP OR DOWN · ${String.format("%.1f", modelHeight)}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(value = modelHeight, onValueChange = { modelHeight = it }, valueRange = -1f..1f)
                    Button(onClick = { modelScale = 1f; modelRotationY = 0f; modelHeight = 0f },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) {
                        Text("RESET CHARACTER POSITION")
                    }
                    Text("WHEN THIS CHARACTER SHOWS IN THE MOVIE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("Choose where in the finished movie this character should first appear and disappear.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                    Text("START · ${(visibilityStart * 100).toInt()}% of movie", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(
                        value = visibilityStart,
                        onValueChange = { visibilityStart = it.coerceAtMost(visibilityEnd - 0.01f) },
                        valueRange = 0f..(visibilityEnd - 0.01f).coerceAtLeast(0.01f)
                    )
                    Text("END · ${(visibilityEnd * 100).toInt()}% of movie", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(
                        value = visibilityEnd,
                        onValueChange = { visibilityEnd = it.coerceAtLeast(visibilityStart + 0.01f) },
                        valueRange = (visibilityStart + 0.01f).coerceAtMost(0.99f)..1f
                    )
                    Button(onClick = { visibilityStart = 0f; visibilityEnd = 1f },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) {
                        Text("SHOW FROM START TO FINISH")
                    }
                    Text("Choose when this character should move. Outside this time, it stays still.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                    Text("ANIMATION START · ${animationStartSeconds.toInt()}s", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(
                        value = animationStartSeconds,
                        onValueChange = { animationStartSeconds = it.coerceAtMost(animationEndSeconds - 1f) },
                        valueRange = 0f..1799f,
                        steps = 359
                    )
                    Text("ANIMATION END · ${animationEndSeconds.toInt()}s", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(
                        value = animationEndSeconds,
                        onValueChange = { animationEndSeconds = it.coerceAtLeast(animationStartSeconds + 1f) },
                        valueRange = 1f..1800f,
                        steps = 359
                    )
                    Text("The movement repeats only between these times. The character can still be seen before and after.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                animationPlaying = !animationPlaying
            }, enabled = animationCount > 0, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)) {
                Text(if (animationPlaying) "PAUSE MOVEMENT" else "PLAY MOVEMENT", fontSize = 10.sp)
            }
            Button(onClick = {
                if (animationCount > 0) {
                    animationIndex = (animationIndex + 1) % animationCount
                    scenePreferences.edit().putInt("animation_index", animationIndex).apply()
                }
            }, enabled = animationCount > 1, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)) {
                Text("NEXT MOVEMENT", fontSize = 10.sp)
            }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Muted)) {
            Text("RETURN TO STUDIO")
        }
    }
}