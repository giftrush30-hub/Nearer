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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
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

internal fun readLocalGlb(
    context: android.content.Context,
    uri: Uri,
    maxBytes: Int = StudioGlbBoundedReader.DEFAULT_MAX_BYTES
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
                    expectedBytes = asset.length.takeIf { it >= 0L }
                )
            }
        }
    }
    return context.contentResolver.openInputStream(uri)?.use { input ->
        StudioGlbBoundedReader.read(input, maxBytes = effectiveMaxBytes)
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
    var status by remember { mutableStateOf("Choose a local GLB character to begin.") }
    var animationCount by remember { mutableStateOf(0) }
    var animationIndex by remember(context) {
        mutableStateOf(sceneActors.firstOrNull()?.animationIndex ?: scenePreferences.getInt("animation_index", 0).coerceAtLeast(0))
    }
    var animationPlaying by remember { mutableStateOf(true) }
    var normalizedRootTransform by remember { mutableStateOf<FloatArray?>(null) }
    var modelScale by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.scale ?: scenePreferences.getFloat("scale", 1f).coerceIn(0.1f, 4f)) }
    var modelRotationY by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.rotationYDegrees ?: scenePreferences.getFloat("rotation_y", 0f).coerceIn(-360f, 360f)) }
    var modelHeight by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.verticalOffset ?: scenePreferences.getFloat("height", 0f).coerceIn(-1f, 1f)) }
    var actorTimelineStart by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.timelineStartFraction ?: 0f) }
    var actorTimelineEnd by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.timelineEndFraction ?: 1f) }
    var actorOpacity by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.opacity ?: 1f) }
    var actorMask by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.mask ?: StudioFilamentActorMask()) }
    var actorBlendMode by remember(context) { mutableStateOf(sceneActors.firstOrNull()?.blendMode ?: StudioFilamentActorBlendMode.NORMAL) }
    val transformSettings = StudioFilamentTransformSettings(modelScale, modelRotationY, modelHeight)
    LaunchedEffect(selectedActorIndex) {
        sceneActors.getOrNull(selectedActorIndex)?.let { actor ->
            actorTimelineStart = actor.timelineStartFraction
            actorTimelineEnd = actor.timelineEndFraction
            actorOpacity = actor.opacity
            actorMask = actor.mask
            actorBlendMode = actor.blendMode
        }
    }
    LaunchedEffect(actorOpacity, actorMask, actorBlendMode, selectedActorIndex) {
        delay(180)
        StudioFilamentMovieActorStore.updateAppearance(context, selectedActorIndex, actorOpacity, actorMask, actorBlendMode)
        sceneActors = StudioFilamentMovieActorStore.load(context)
    }
    LaunchedEffect(actorTimelineStart, actorTimelineEnd, selectedActorIndex) {
        delay(180)
        StudioFilamentMovieActorStore.updateTimelineWindow(
            context, selectedActorIndex, actorTimelineStart, actorTimelineEnd
        )
        sceneActors = StudioFilamentMovieActorStore.load(context)
    }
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
    LaunchedEffect(viewer, normalizedRootTransform, modelScale, modelRotationY, modelHeight) {
        val activeViewer = viewer ?: return@LaunchedEffect
        val baseTransform = normalizedRootTransform ?: return@LaunchedEffect
        runCatching {
            StudioFilamentRootTransform.apply(activeViewer, baseTransform, transformSettings)
        }.onFailure {
            status = "Could not apply the 3D model transform: ${it.message ?: "invalid transform"}"
        }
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

    LaunchedEffect(viewer, selectedModelUri) {
        val activeViewer = viewer ?: return@LaunchedEffect
        val uri = selectedModelUri ?: return@LaunchedEffect
        status = "Checking your 3D model…"
        val bytes = runCatching {
            withContext(Dispatchers.IO) {
                readLocalGlb(context, uri)
            }
        }.getOrElse {
            status = "Could not read this model: ${it.message ?: "unknown error"}"
            return@LaunchedEffect
        }
        val validation = StudioGlbValidator.validate(bytes)
        if (!validation.isValid) {
            status = validation.errors.joinToString(" ")
            return@LaunchedEffect
        }
        runCatching {
            activeViewer.destroyModel()
            activeViewer.loadModelGlb(ByteBuffer.wrap(bytes))
            check(activeViewer.asset != null) { "Filament could not load this GLB model." }
            activeViewer.transformToUnitCube()
            val rootInstance = activeViewer.engine.transformManager.getInstance(activeViewer.asset!!.root)
            normalizedRootTransform = activeViewer.engine.transformManager.getTransform(rootInstance, FloatArray(16))
            activeViewer.autoPlayAnimations = animationPlaying
            animationCount = activeViewer.animator?.animationCount ?: 0
            animationIndex = (sceneActors.getOrNull(selectedActorIndex)?.animationIndex
                ?: scenePreferences.getInt("animation_index", 0)).coerceIn(0, (animationCount - 1).coerceAtLeast(0))
            activeViewer.activeAnimationIndex = animationIndex
            status = if (animationCount > 0) {
                "Model loaded · $animationCount animation(s) available. This model is remembered on this phone."
            } else {
                "Model loaded · no embedded animation found. This model is remembered on this phone."
            }
        }.onFailure {
            status = "Could not load this 3D model: ${it.message ?: "unsupported asset"}"
        }
    }

    val frameCallback = remember {
        object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                viewer?.render(frameTimeNanos)
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }
    DisposableEffect(frameCallback) {
        Choreographer.getInstance().postFrameCallback(frameCallback)
        onDispose { Choreographer.getInstance().removeFrameCallback(frameCallback) }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Midnight).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("‹  BACK", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Text("3D SCENE STUDIO", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Text("Bring a 3D character or scene to life", color = White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
        Text("Import a glTF 2.0 binary model (.glb). Rotate and zoom with your fingers. Embedded animations work offline; the selected animation is also used when you export your movie.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
            AndroidView(
                factory = { viewContext ->
                    SurfaceView(viewContext).also { surface ->
                        StudioFilamentInitializer.ensureInitialized()
                        val modelViewer = ModelViewer(surface)
                        surface.setOnTouchListener(modelViewer)
                        viewer = modelViewer
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        Text(status, color = Mint, fontSize = 11.sp, lineHeight = 16.sp)
        Button(onClick = { addActorAfterPicker = false; picker.launch(arrayOf("model/gltf-binary", "application/octet-stream")) },
            modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)) {
            Text(if (selectedModelUri == null) "CHOOSE 3D CHARACTER (.GLB)" else "REPLACE SELECTED CHARACTER", fontWeight = FontWeight.ExtraBold)
        }
        Button(
            onClick = { addActorAfterPicker = true; picker.launch(arrayOf("model/gltf-binary", "application/octet-stream")) },
            enabled = sceneActors.size < StudioFilamentMovieActorStore.MAX_ACTORS,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)
        ) {
            Text("ADD ANOTHER CHARACTER · ${sceneActors.size}/7")
        }
        if (sceneActors.isNotEmpty()) {
            Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(10.dp).height(170.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("CHARACTERS · LATER LAYERS APPEAR IN FRONT", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    sceneActors.forEach { actor ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Button(
                                onClick = {
                                    selectedActorIndex = actor.index
                                    selectedModelUri = Uri.parse(actor.uri)
                                    modelScale = actor.scale
                                    modelRotationY = actor.rotationYDegrees
                                    modelHeight = actor.verticalOffset
                                    animationIndex = actor.animationIndex
                                    actorTimelineStart = actor.timelineStartFraction
                                    actorTimelineEnd = actor.timelineEndFraction
                                    actorOpacity = actor.opacity
                                    actorMask = actor.mask
                                    actorBlendMode = actor.blendMode
                                    normalizedRootTransform = null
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
                                        animationIndex = next?.animationIndex ?: 0
                                        actorTimelineStart = next?.timelineStartFraction ?: 0f
                                        actorTimelineEnd = next?.timelineEndFraction ?: 1f
                                        actorOpacity = next?.opacity ?: 1f
                                        actorMask = next?.mask ?: StudioFilamentActorMask()
                                        actorBlendMode = next?.blendMode ?: StudioFilamentActorBlendMode.NORMAL
                                        viewer?.destroyModel()
                                        normalizedRootTransform = null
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
                    Text("CHARACTER TRANSFORM", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("SIZE · ${String.format("%.1f", modelScale)}×", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(value = modelScale, onValueChange = { modelScale = it }, valueRange = 0.1f..4f)
                    Text("TURN · ${modelRotationY.toInt()}°", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(value = modelRotationY, onValueChange = { modelRotationY = it }, valueRange = -360f..360f)
                    Text("HEIGHT · ${String.format("%.1f", modelHeight)}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(value = modelHeight, onValueChange = { modelHeight = it }, valueRange = -1f..1f)
                    Text("MOVIE TIMING · WHEN THIS CHARACTER APPEARS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("START · ${(actorTimelineStart * 100).toInt()}% of movie", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(
                        value = actorTimelineStart,
                        onValueChange = { actorTimelineStart = it.coerceAtMost(actorTimelineEnd - 0.01f) },
                        valueRange = 0f..(actorTimelineEnd - 0.01f).coerceAtLeast(0.01f)
                    )
                    Text("END · ${(actorTimelineEnd * 100).toInt()}% of movie", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(
                        value = actorTimelineEnd,
                        onValueChange = { actorTimelineEnd = it.coerceAtLeast(actorTimelineStart + 0.01f) },
                        valueRange = (actorTimelineStart + 0.01f).coerceAtMost(0.99f)..1f
                    )
                    Button(onClick = { actorTimelineStart = 0f; actorTimelineEnd = 1f },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) {
                        Text("SHOW FOR THE WHOLE MOVIE")
                    }
                    Text("APPEARANCE · OPACITY AND SHAPE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("OPACITY · ${(actorOpacity * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(value = actorOpacity, onValueChange = { actorOpacity = it }, valueRange = 0f..1f)
                    Button(onClick = {
                        actorBlendMode = when (actorBlendMode) {
                            StudioFilamentActorBlendMode.NORMAL -> StudioFilamentActorBlendMode.ADDITIVE
                            StudioFilamentActorBlendMode.ADDITIVE -> StudioFilamentActorBlendMode.MULTIPLY
                            StudioFilamentActorBlendMode.MULTIPLY -> StudioFilamentActorBlendMode.NORMAL
                        }
                    }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) {
                        Text("BLEND MODE · ${actorBlendMode.name}")
                    }
                    Button(onClick = { actorMask = actorMask.copy(enabled = !actorMask.enabled) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = if (actorMask.enabled) Gold else Mint)) {
                        Text(if (actorMask.enabled) "ELLIPSE MASK · ON" else "TURN ON ELLIPSE MASK")
                    }
                    if (actorMask.enabled) {
                        Text("MASK POSITION · ${(actorMask.centerX * 100).toInt()}%, ${(actorMask.centerY * 100).toInt()}%", color = Mint, fontSize = 9.sp)
                        androidx.compose.material3.Slider(value = actorMask.centerX, onValueChange = { actorMask = actorMask.copy(centerX = it) }, valueRange = 0f..1f)
                        androidx.compose.material3.Slider(value = actorMask.centerY, onValueChange = { actorMask = actorMask.copy(centerY = it) }, valueRange = 0f..1f)
                        Text("MASK WIDTH · ${(actorMask.radiusX * 200).toInt()}%", color = Mint, fontSize = 9.sp)
                        androidx.compose.material3.Slider(value = actorMask.radiusX, onValueChange = { actorMask = actorMask.copy(radiusX = it) }, valueRange = 0.05f..0.5f)
                        Text("MASK HEIGHT · ${(actorMask.radiusY * 200).toInt()}%", color = Mint, fontSize = 9.sp)
                        androidx.compose.material3.Slider(value = actorMask.radiusY, onValueChange = { actorMask = actorMask.copy(radiusY = it) }, valueRange = 0.05f..0.5f)
                        Text("EDGE SOFTNESS · ${(actorMask.feather * 100).toInt()}%", color = Mint, fontSize = 9.sp)
                        androidx.compose.material3.Slider(value = actorMask.feather, onValueChange = { actorMask = actorMask.copy(feather = it) }, valueRange = 0f..0.25f)
                    }
                    Button(onClick = { actorOpacity = 1f; actorMask = StudioFilamentActorMask() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) {
                        Text("RESET APPEARANCE")
                    }
                    Button(onClick = { modelScale = 1f; modelRotationY = 0f; modelHeight = 0f },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) {
                        Text("RESET CHARACTER POSITION")
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                animationPlaying = !animationPlaying
                viewer?.autoPlayAnimations = animationPlaying
            }, enabled = animationCount > 0, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)) {
                Text(if (animationPlaying) "PAUSE ANIMATION" else "PLAY ANIMATION", fontSize = 10.sp)
            }
            Button(onClick = {
                if (animationCount > 0) {
                    animationIndex = (animationIndex + 1) % animationCount
                    scenePreferences.edit().putInt("animation_index", animationIndex).apply()
                    viewer?.activeAnimationIndex = animationIndex
                }
            }, enabled = animationCount > 1, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)) {
                Text("NEXT ANIMATION", fontSize = 10.sp)
            }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Muted)) {
            Text("RETURN TO STUDIO")
        }
    }
}
