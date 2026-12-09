package com.nearer.app

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.VideoEncoderSettings
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

internal data class StudioMovieExportClip(
    val id: String,
    val sourceUri: String,
    val sourceDurationMs: Long,
    val timelineStartMs: Long,
    val sourceInMs: Long,
    val sourceOutMs: Long,
    val isImage: Boolean = false,
    val playbackSpeed: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val vocalProfile: StudioVocalProfile? = null
)

@androidx.media3.common.util.UnstableApi
@androidx.media3.common.util.ExperimentalApi
internal data class StudioOfflineMovieExportRequest(
    val composition: Composition,
    val clips: List<StudioMovieExportClip>,
    val musicUri: String?,
    val musicMuted: Boolean,
    val outputFile: File,
    val workingDirectory: File,
    val minimumDurationMs: Long = 0L,
    val musicGain: Float = 0.7f,
    val fastCopySourceUri: String? = null,
    val videoBitrate: Int? = null,
    val transmuxVideo: Boolean = false,
    val allowTrimOptimization: Boolean = false,
    val expectedVideoHeight: Int? = null,
    /** Optional locally imported 3D scene, composited by Media3 during final video rendering. */
    val filamentScene: StudioFilamentMovieScene? = null,
    /** Additional independent audio lanes from the movie timeline. */
    val audioTracks: List<StudioTimelineTrack> = emptyList()
)

internal data class StudioOfflineMovieExportResult(
    val file: File,
    val durationMs: Long,
    val videoSamples: Long,
    val audioSamples: Long,
    val bytes: Long,
    val warnings: List<String>,
    val elapsedMs: Long = 0L,
    val availableMemoryBytes: Long = 0L,
    val thermalStatus: Int? = null
)

/**
 * Cancellation-aware, offline-only orchestration for a complete movie export:
 * probe local audio -> decode/mix PCM -> encode AAC -> render video-only -> final MP4 remux.
 * All intermediate assets are private temporary files and are removed on success or failure.
 */
@androidx.media3.common.util.UnstableApi
@androidx.media3.common.util.ExperimentalApi
internal object StudioOfflineMovieExportCoordinator {
    private const val AUDIO_SAMPLE_RATE = 48_000
    private val mainHandler = Handler(Looper.getMainLooper())

    suspend fun export(
        context: Context,
        request: StudioOfflineMovieExportRequest,
        onProgress: (String, Int?) -> Unit = { _, _ -> }
    ): StudioOfflineMovieExportResult {
        val coroutineContext = currentCoroutineContext()
        val exportStartedAtMs = SystemClock.elapsedRealtime()
        val initialDeviceSnapshot = StudioMovieExportDeviceDiagnostics.capture(context)
        require(request.clips.isNotEmpty()) { "Add at least one video clip before exporting." }
        require(request.minimumDurationMs in 0L..StudioRenderPlanBuilder.MAX_DURATION_MS)
        require(request.outputFile.absoluteFile != request.workingDirectory.absoluteFile)


        val directory = request.workingDirectory
        require(directory.exists() || directory.mkdirs()) { "Could not create the movie export work folder." }
        fun cancelled(): Boolean = !coroutineContext.isActive
        fun progress(stage: String, percent: Int?) {
            if (Looper.myLooper() == Looper.getMainLooper()) onProgress(stage, percent)
            else mainHandler.post { if (coroutineContext.isActive) onProgress(stage, percent) }
        }

        // A caller hint is not sufficient to skip rendering: independently verify every
        // timeline layer and source-audio edit here, at the final export boundary.
        val fastCopyClip = request.clips.singleOrNull()
        val hasAdditionalAudio = request.audioTracks.any { track ->
            track.kind == StudioTrackKind.AUDIO && !track.muted && track.items.isNotEmpty()
        }
        val hasCompositionVisualEdits = request.composition.effects.videoEffects.isNotEmpty() ||
            request.composition.sequences.any { sequence ->
                sequence.editedMediaItems.any { item -> item.effects.videoEffects.isNotEmpty() }
            }
        val fastCopyIsSafe = fastCopyClip != null &&
            request.fastCopySourceUri == fastCopyClip.sourceUri &&
            StudioFastExportPlanner.canCopyOriginal(
                StudioFastExportConditions(
                    clipCount = request.clips.size,
                    isFullLength = !fastCopyClip.isImage && fastCopyClip.sourceDurationMs > 0L &&
                        fastCopyClip.sourceInMs == 0L &&
                        fastCopyClip.sourceOutMs == fastCopyClip.sourceDurationMs &&
                        fastCopyClip.timelineStartMs == 0L,
                    sourceMimeType = context.contentResolver.getType(Uri.parse(fastCopyClip.sourceUri)),
                    hasVisualEdits = hasCompositionVisualEdits,
                    hasCaptions = false,
                    hasParticleEffects = false,
                    hasMusic = (request.musicUri != null && !request.musicMuted) || hasAdditionalAudio,
                    hasReplacementBackground = false,
                    hasTransition = false,
                    hasAdditionalAudio = hasAdditionalAudio,
                    hasClipAudioProcessing = fastCopyClip.playbackSpeed != 1f ||
                        fastCopyClip.fadeInMs > 0L || fastCopyClip.fadeOutMs > 0L ||
                        fastCopyClip.vocalProfile != null,
                    has3DScene = request.filamentScene != null
                )
            )

        // Untouched single MP4 projects can be saved by copying the existing encoded file.
        request.fastCopySourceUri?.takeIf { fastCopyIsSafe }?.let { sourceUri ->
            progress("Saving original movie without re-encoding", 0)
            val result = withContext(Dispatchers.IO) {
                val uri = Uri.parse(sourceUri)
                require(context.contentResolver.getType(uri)?.equals("video/mp4", ignoreCase = true) == true)
                StudioAtomicFilePublisher.publish(request.outputFile, "studio-fast-copy-", ".mp4") { temporary ->
                    var copiedBytes = 0L
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        temporary.outputStream().buffered().use { output ->
                            val buffer = ByteArray(256 * 1024)
                            while (true) {
                                check(!cancelled()) { "Movie save was cancelled." }
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                                copiedBytes += count
                            }
                            output.flush()
                        }
                    } ?: error("Could not open the selected MP4 file.")
                    check(copiedBytes >= 12L && hasMp4FileTypeBox(temporary)) {
                        "The copied file did not pass MP4 container validation."
                    }
                    val retriever = android.media.MediaMetadataRetriever()
                    val facts = try {
                        retriever.setDataSource(temporary.absolutePath)
                        StudioExportOutputFacts(
                            isMp4 = hasMp4FileTypeBox(temporary),
                            videoWidth = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0,
                            videoHeight = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0,
                            durationMs = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
                            rotationDegrees = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                        )
                    } finally { retriever.release() }
                    val validationErrors = StudioExportOutputValidator.validate(facts, request.minimumDurationMs)
                    check(validationErrors.isEmpty()) { validationErrors.joinToString(" ") }
                    StudioMoviePlaybackAudit.validate(temporary, requireAudioTrack = false)
                    Pair(facts.durationMs, temporary.length())
                }
            }
            val fastSaveDeviceSnapshot = StudioMovieExportDeviceDiagnostics.capture(context)
            progress("Movie saved without re-encoding", 100)
            return StudioOfflineMovieExportResult(
                file = request.outputFile, durationMs = result.first,
                videoSamples = 0L, audioSamples = 0L, bytes = result.second,
                warnings = listOf("Fast save copied the original MP4 unchanged; no effects or edits were rendered."),
                elapsedMs = (SystemClock.elapsedRealtime() - exportStartedAtMs).coerceAtLeast(0L),
                availableMemoryBytes = fastSaveDeviceSnapshot.availableMemoryBytes,
                thermalStatus = fastSaveDeviceSnapshot.thermalStatus
            )
        }


        val videoOnly = File.createTempFile("studio-video-only-", ".mp4", directory)
        check(videoOnly.delete()) { "Could not prepare the temporary video-only output path." }
        var pcmMaster: File? = null
        var aacOnly: File? = null
        var stagedFinal: File? = null

        try {
            progress("Checking local audio sources", null)
            val clipInputs = withContext(Dispatchers.IO) {
                request.clips.map { clip ->
                    check(!cancelled()) { "Movie export was cancelled." }
                    val hasAudioTrack = if (clip.isImage) false else {
                        StudioMovieAudioSourceProbe.inspect(context, Uri.parse(clip.sourceUri)).hasAudioTrack
                    }
                    StudioMovieAudioClipInput(
                        id = clip.id,
                        sourceUri = clip.sourceUri,
                        timelineStartMs = clip.timelineStartMs,
                        sourceInMs = clip.sourceInMs,
                        sourceOutMs = clip.sourceOutMs,
                        sourceDurationMs = clip.sourceDurationMs,
                        hasAudioTrack = hasAudioTrack,
                        playbackSpeed = clip.playbackSpeed,
                        fadeInMs = clip.fadeInMs,
                        fadeOutMs = clip.fadeOutMs,
                        vocalProfile = clip.vocalProfile
                    )
                }
            }
            val music = request.musicUri?.takeUnless { request.musicMuted }?.let { uri ->
                val source = withContext(Dispatchers.IO) {
                    StudioMovieAudioSourceProbe.inspect(context, Uri.parse(uri))
                }
                require(source.hasAudioTrack) { "The selected background music has no audio track." }
                require(source.durationMs > 0L) { "Could not determine the background music duration." }
                StudioMovieMusicInput(uri, source.durationMs, request.musicGain)
            }
            val baseCuePlan = StudioMovieAudioCuePlanner.build(clipInputs, music, request.musicMuted)
            val laneCuePlan = StudioMultiTrackAudioCueAdapter.build(
                request.audioTracks,
                maximumDurationMs = request.minimumDurationMs.takeIf { it > 0L }
            )
            val cuePlan = baseCuePlan.copy(
                cues = baseCuePlan.cues + laneCuePlan.cues,
                durationMs = maxOf(baseCuePlan.durationMs, laneCuePlan.durationMs),
                warnings = baseCuePlan.warnings,
                errors = (baseCuePlan.errors + laneCuePlan.errors).distinct()
            )
            require(cuePlan.isValid) { cuePlan.errors.joinToString(" ") }
            val movieDurationMs = maxOf(cuePlan.durationMs, request.minimumDurationMs)
            progress("Mixing original clip audio, music and extra audio lanes", 0)

            val mixed = withContext(Dispatchers.IO) {
                StudioOfflinePcmMixPipeline.render(
                    context = context,
                    cues = cuePlan.cues,
                    sampleRate = AUDIO_SAMPLE_RATE,
                    workingDirectory = directory,
                    minimumDurationMs = movieDurationMs,
                    isCancelled = ::cancelled,
                    onProgress = { stage, done, total ->
                        val percent = if (total > 0L) ((done * 100L) / total).toInt().coerceIn(0, 100) else null
                        progress(stage, percent)
                    }
                )
            }
            pcmMaster = mixed.pcmFile

            progress("Encoding synchronized AAC audio", 0)
            val encodedAudio = withContext(Dispatchers.IO) {
                StudioAndroidAacAudioExporter.export(
                    pcmMaster = mixed.pcmFile,
                    sampleRate = mixed.sampleRate,
                    frameCount = mixed.frameCount,
                    outputDirectory = directory,
                    isCancelled = ::cancelled,
                    onProgress = { done, total ->
                        val percent = if (total > 0L) ((done * 100L) / total).toInt().coerceIn(0, 100) else null
                        progress("Encoding AAC audio", percent)
                    }
                )
            }
            aacOnly = encodedAudio.file

            val compositionWithScene = request.filamentScene?.let { scene ->
                StudioFilamentMovieCompositionEffectApplier.apply(request.composition, scene)
            } ?: request.composition

            // Filament overlays require actual decoded frames; transmux and trim-copy shortcuts
            // would bypass the effect, so they are deliberately disabled for a 3D scene.
            val hasVisualEffects = request.composition.effects.videoEffects.isNotEmpty() ||
                request.composition.sequences.any { sequence ->
                    sequence.editedMediaItems.any { item -> item.effects.videoEffects.isNotEmpty() }
                }
            val useVideoTransmux = request.transmuxVideo &&
                request.filamentScene == null && !hasVisualEffects &&
                withContext(Dispatchers.IO) { canSafelyTransmux(context, request.clips) }
            progress(if (useVideoTransmux) "Joining compatible MP4 clips without re-encoding" else "Rendering video and visual effects", null)
            val renderComposition = if (useVideoTransmux) {
                Composition.Builder(compositionWithScene.sequences)
                    .setVideoCompositorSettings(compositionWithScene.videoCompositorSettings)
                    .setEffects(compositionWithScene.effects)
                    .setTransmuxAudio(compositionWithScene.transmuxAudio)
                    .setTransmuxVideo(true)
                    .setHdrMode(compositionWithScene.hdrMode)
                    .experimentalSetForceAudioTrack(compositionWithScene.forceAudioTrack)
                    .experimentalSetRetainHdrFromUltraHdrImage(compositionWithScene.retainHdrFromUltraHdrImage)
                    .build()
            } else compositionWithScene
            if (request.filamentScene != null) {
                progress("Rendering offline 3D characters with the movie", null)
            }
            try {
                renderVideoOnly(
                    context,
                    renderComposition,
                    videoOnly,
                    request.allowTrimOptimization && request.filamentScene == null,
                    request.videoBitrate
                )
            } catch (failure: Throwable) {
                if (!useVideoTransmux || cancelled()) throw failure
                videoOnly.delete()
                progress("Fast join was not supported by this device; switching to normal rendering", null)
                renderVideoOnly(context, compositionWithScene, videoOnly, false, request.videoBitrate)
            }

            check(!cancelled()) { "Movie export was cancelled." }
            progress("Assembling final MP4", 0)
            val muxed = withContext(Dispatchers.IO) {
                // Render and validate beside the destination; never destroy a previous good export.
                val destinationParent = request.outputFile.absoluteFile.parentFile
                    ?: error("Export destination has no parent folder.")
                require(destinationParent.isDirectory || destinationParent.mkdirs()) {
                    "Could not create the export destination folder."
                }
                val staged = File.createTempFile("studio-final-movie-", ".mp4", destinationParent)
                stagedFinal = staged
                val rendered = StudioFinalMovieMuxer.mux(
                    videoOnlyMp4 = videoOnly,
                    audioOnlyMp4 = encodedAudio.file,
                    outputMp4 = staged,
                    isCancelled = ::cancelled,
                    onProgress = { done, total ->
                        val percent = if (total > 0L) ((done * 100L) / total).toInt().coerceIn(0, 100) else null
                        progress("Assembling final MP4", percent)
                    }
                )
                val outputFacts = run {
                    val retriever = android.media.MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(staged.absolutePath)
                        StudioExportOutputFacts(
                            isMp4 = hasMp4FileTypeBox(staged),
                            videoWidth = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0,
                            videoHeight = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0,
                            durationMs = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
                            rotationDegrees = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                        )
                    } finally { retriever.release() }
                }
                val validationErrors = StudioExportOutputValidator.validate(
                    outputFacts, request.minimumDurationMs, request.expectedVideoHeight
                )
                check(validationErrors.isEmpty()) { validationErrors.joinToString(" ") }
                check(!cancelled()) { "Movie export was cancelled before the completed file could be published." }
                StudioAtomicFilePublisher.publishPrepared(staged, request.outputFile)
                rendered.copy(file = request.outputFile, bytes = request.outputFile.length())
            }
            val finalDeviceSnapshot = StudioMovieExportDeviceDiagnostics.capture(context)
            val elapsedMs = (SystemClock.elapsedRealtime() - exportStartedAtMs).coerceAtLeast(0L)
            val deviceWarnings = (
                StudioMovieExportPerformancePolicy.warnings(
                    initialDeviceSnapshot.thermalStatus,
                    initialDeviceSnapshot.availableMemoryBytes,
                    muxed.durationUs / 1_000L
                ) + StudioMovieExportPerformancePolicy.warnings(
                    finalDeviceSnapshot.thermalStatus,
                    finalDeviceSnapshot.availableMemoryBytes,
                    muxed.durationUs / 1_000L
                )
            ).distinct()
            val speedWarning = StudioMovieExportPerformancePolicy.slowExportWarnings(
                elapsedMs, muxed.durationUs / 1_000L
            )
            progress("Movie export complete", 100)
            return StudioOfflineMovieExportResult(
                file = muxed.file,
                durationMs = muxed.durationUs / 1_000L,
                videoSamples = muxed.videoSamples,
                audioSamples = muxed.audioSamples,
                bytes = muxed.bytes,
                warnings = cuePlan.warnings + deviceWarnings + speedWarning +
                    if (request.transmuxVideo && !useVideoTransmux) listOf("Fast video joining was disabled because the selected visual effects must be rendered into the frames.") else emptyList(),
                elapsedMs = elapsedMs,
                availableMemoryBytes = finalDeviceSnapshot.availableMemoryBytes,
                thermalStatus = finalDeviceSnapshot.thermalStatus
            )
        } finally {
            videoOnly.delete()
            pcmMaster?.delete()
            aacOnly?.delete()
            stagedFinal?.delete()
            // Failed or cancelled renders must leave any previous destination untouched.
        }
    }


    /** Metadata-only gate: fast joining is allowed only for contiguous, untouched, codec-identical full clips. */
    private fun canSafelyTransmux(context: Context, clips: List<StudioMovieExportClip>): Boolean {
        if (!StudioMovieTransmuxEligibility.areFullLengthContiguous(clips)) return false
        val ordered = clips.sortedWith(compareBy<StudioMovieExportClip> { it.timelineStartMs }.thenBy { it.id })
        val signatures = ordered.map { clip ->
            StudioVideoTransmuxProbe.inspect(context, Uri.parse(clip.sourceUri))
        }
        return StudioVideoTransmuxPlanner.canTransmux(
            signatures = signatures,
            clipsAreFullLength = true,
            effectsAreAbsent = true,
            speedIsNormal = true,
            originalQualitySelected = true
        )
    }

    private fun hasMp4FileTypeBox(file: File): Boolean = runCatching {
        java.io.RandomAccessFile(file, "r").use { input ->
            input.seek(4L)
            val type = ByteArray(4)
            input.readFully(type)
            String(type, Charsets.US_ASCII) == "ftyp"
        }
    }.getOrDefault(false)

    private suspend fun renderVideoOnly(
        context: Context,
        composition: Composition,
        outputFile: File,
        allowTrimOptimization: Boolean,
        videoBitrate: Int?
    ) = withContext(Dispatchers.Main.immediate) {
        suspendCancellableCoroutine<Unit> { continuation ->
            try {
                val transformerBuilder = Transformer.Builder(context)
                if (allowTrimOptimization) transformerBuilder.experimentalSetTrimOptimizationEnabled(true)
                videoBitrate?.let { bitrate ->
                    require(bitrate in 500_000..20_000_000) { "Selected export bitrate is outside the safe range." }
                    transformerBuilder.setEncoderFactory(
                        DefaultEncoderFactory.Builder(context)
                            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate).build())
                            .build()
                    )
                }
                val activeTransformer = transformerBuilder
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            continuation.completeSafely(Result.success(Unit))
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            continuation.completeSafely(Result.failure(exportException))
                        }
                    })
                    .build()
                continuation.invokeOnCancellation {
                    mainHandler.post { runCatching { activeTransformer.cancel() } }
                }
                activeTransformer.start(composition, outputFile.absolutePath)
            } catch (failure: Throwable) {
                continuation.completeSafely(Result.failure(failure))
            }
        }
    }

    private fun <T> CancellableContinuation<T>.completeSafely(result: Result<T>) {
        if (!isActive) return
        resumeWith(result)
    }
}
