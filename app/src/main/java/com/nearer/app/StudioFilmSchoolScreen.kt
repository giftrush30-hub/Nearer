package com.nearer.app

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class StudioLesson(
    val id: String,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val practice: String
)

/** Short, fully offline lessons. Keep the words suitable for a first-time editor. */
internal object StudioFilmSchoolLessons {
    val all = listOf(
        StudioLesson(
            id = "first-movie",
            title = "Make your first movie",
            summary = "Bring a few phone videos together into one movie.",
            steps = listOf(
                "Open NeaRer Studio and choose “Make a movie with clips”. Start with two or three short videos so the first try is easy.",
                "Pick the videos from your phone. Tap them in the order you want the story to play.",
                "Watch the preview from the start. Check that the clips play in the right order.",
                "If a clip is in the wrong place, use the move controls to put it where it belongs. Play the preview again.",
                "Keep the first edit simple. You can trim a clip, add a title, or add music later. Open the matching Film School lesson when you are ready.",
                "Play the whole movie and listen once before you finish. Check that no clip or sound is missing.",
                "Your project is saved on this phone as you edit. Export creates a separate finished video that you can watch or share.",
                "Keep the original videos and music on your phone. The project uses those files and does not make a full extra copy of them."
            ),
            practice = "Make a short story with two or three videos. Check the order, play it from start to finish, then export a short copy and play that copy."
        ),
        StudioLesson(
            id = "trim-video",
            title = "Cut off the parts you do not need",
            summary = "Keep the good part of a video and leave out the rest.",
            steps = listOf(
                "Open your video in the editor.",
                "Move the start point to where the part you want begins.",
                "Move the end point to where the part you want finishes.",
                "Play the selected part to check it.",
                "Export a new copy. Your original video is not changed."
            ),
            practice = "Choose one video and make a shorter copy of your favourite moment."
        ),
        StudioLesson(
            id = "split-clip",
            title = "Split one video into two parts",
            summary = "Turn one longer clip into two smaller clips that you can arrange separately.",
            steps = listOf(
                "Open the movie you are editing.",
                "Find the clip you want to divide.",
                "Choose “Split clip in half”. NeaRer makes two clips from the same original video.",
                "Move the two parts into the order you want and trim either part if needed.",
                "Preview the movie to check that the split looks right. Your original video stays unchanged."
            ),
            practice = "Split a short video, move the second part after another clip, and preview the result."
        ),
        StudioLesson(
            id = "join-clips",
            title = "Join videos together",
            summary = "Put separate moments into one smooth movie.",
            steps = listOf(
                "Open the multi-clip movie editor.",
                "Add the videos you want to join.",
                "Arrange them in the order the story should happen.",
                "Trim any parts you do not want.",
                "Play the movie from the beginning to check the order."
            ),
            practice = "Join an opening clip and an ending clip to tell a tiny story."
        ),
        StudioLesson(
            id = "add-sound",
            title = "Add music or a voice recording",
            summary = "Give your movie a voice, music or extra sound.",
            steps = listOf(
                "Open your movie project.",
                "Choose the option to add background sound.",
                "Pick a music or sound file already on your phone.",
                "Play the movie and listen. Make sure the music does not cover the speaking.",
                "Play it again with your phone volume at a comfortable level."
            ),
            practice = "Add a quiet music track under a short video. Keep speech easy to hear."
        ),
        StudioLesson(
            id = "add-words",
            title = "Put words on the screen",
            summary = "Add a title, a name or a short message to your movie.",
            steps = listOf(
                "Open your movie project.",
                "Find the text or caption controls.",
                "Type a short title that is easy to read.",
                "Choose a place on the screen where it does not cover the important action.",
                "Preview the movie and check that the words stay readable."
            ),
            practice = "Add a simple title at the start of a short movie."
        ),
        StudioLesson(
            id = "transitions",
            title = "Make clips flow together",
            summary = "Choose a clean cut, fade through black or overlapping crossfade.",
            steps = listOf(
                "Open your movie and find Clip Transitions.",
                "Choose Clean Cut for a direct change between clips.",
                "Choose Fade to Black when you want the picture to darken before the next clip appears.",
                "Choose Crossfade when you want the two pictures to overlap and blend.",
                "Adjust the transition length. Short clips automatically use a shorter overlap when needed.",
                "Play across the join and listen to make sure the sound changes smoothly."
            ),
            practice = "Try a short crossfade between two clips. Compare it with a clean cut."
        ),
        StudioLesson(
            id = "replace-background",
            title = "Replace a video background",
            summary = "Use a green or blue screen and place a local picture or video behind the subject.",
            steps = listOf(
                "Record your subject in front of an evenly lit green or blue background.",
                "Open your movie timeline and tap Show Advanced Tools.",
                "Find Green Screen / Background Replacement and turn on Chroma Key. Chroma Key means removing one chosen colour so the picture behind can show through.",
                "Choose the colour that should become transparent.",
                "Adjust tolerance, edge softness and spill cleanup until the edge looks natural.",
                "Choose a picture or video already stored on your phone as the replacement background.",
                "Preview the whole clip. Keep the original recording unchanged."
            ),
            practice = "Try replacing a short green-screen clip with one background picture stored on your phone."
        ),
        StudioLesson(
            id = "shape-warp",
            title = "Adjust a small part of the picture",
            summary = "Use a manual shape-warp control point for a local visual adjustment.",
            steps = listOf(
                "Open Advanced Tools and find Manual Shape Warp.",
                "Turn the effect on. It starts with one soft control point.",
                "Move the control point over the area you want to adjust.",
                "Change horizontal or vertical shape movement a little at a time.",
                "Adjust the influence size so the change blends into the surrounding picture.",
                "Preview before exporting. This is manual graphics work, not automatic body or face detection."
            ),
            practice = "Make a very small adjustment to a test clip, then turn the effect off and compare."
        ),
        StudioLesson(
            id = "looks-and-effects",
            title = "Use ready-made movie looks and effects",
            summary = "Give a clip a cinema, action, night, vintage or practical-effects style.",
            steps = listOf(
                "Open the colour and effects controls.",
                "Try one ready-made look, such as Cinema, Action, Night or Vintage.",
                "Preview the result before choosing another look.",
                "Use a particle effect such as Fire, Smoke, Sparks or Lightning only where it helps the story.",
                "Keep effects gentle enough that the subject and words remain easy to see.",
                "The built-in looks and effects work offline and do not use AI."
            ),
            practice = "Apply one look to a short clip and compare it with the original."
        ),
        StudioLesson(
            id = "export-quality",
            title = "Choose the right export quality",
            summary = "Understand Original, 480p, 720p and 1080p before saving.",
            steps = listOf(
                "Open Finished Video Quality near the export controls.",
                "Choose Original when you want the source size and the fastest eligible no-reencode save.",
                "Choose 480p for a smaller output, 720p for HD or 1080p for Full HD when your phone supports it.",
                "NeaRer checks the local encoder and available resources. It will not silently lower the quality you selected.",
                "If your phone cannot report support for the chosen size, select the suggested lower size yourself.",
                "Keep enough free storage for the temporary render and final video."
            ),
            practice = "Export a short test at 720p, then check the saved file's dimensions and playback."
        ),
        StudioLesson(
            id = "record-voice",
            title = "Record your voice or a sound",
            summary = "Record narration, a song idea or a sound effect directly on this phone.",
            steps = listOf(
                "Open Studio and choose “Record a voice or sound”.",
                "Allow microphone access when Android asks. NeaRer needs it to hear your recording.",
                "Use Phone Default, or connect a compatible USB microphone before recording if you want to use one.",
                "Choose Start Recording and speak or perform clearly. Keep the phone steady.",
                "Choose Stop & Save Take when you finish. Your recording is saved as a new audio file on this phone.",
                "Add the saved recording to a movie or open it in Audio Edit. Your original take is kept safe."
            ),
            practice = "Record a short introduction, listen to it, then trim a separate copy."
        ),
        StudioLesson(
            id = "mix-audio",
            title = "Mix music, voice and sound effects",
            summary = "Balance several sound layers and save one finished mix.",
            steps = listOf(
                "Open Studio and choose “Mix music and sound”.",
                "Choose Add Audio Layer and select a sound file already on your phone. You can build a mix with up to eight layers.",
                "Use the track arrows to move a layer up or down. Use the clip controls to choose its IN and OUT points.",
                "Move the track start position to decide when that sound begins. Use the volume slider or Mute layer to balance it.",
                "Use Stereo Pan to move a sound left or right. Fade In and Fade Out make a sound enter or leave gently.",
                "Open the low, mid and high EQ controls or Room Reverb only if you need them. These treatments are applied when the final mix is exported.",
                "Choose Render Final Mix, then play the finished mix and check that every sound is clear."
            ),
            practice = "Put a voice recording over quiet music. Lower the music so every spoken word is easy to hear."
        ),
        StudioLesson(
            id = "edit-photo",
            title = "Improve a photo",
            summary = "Adjust light and colour, turn the picture and save a separate edited copy.",
            steps = listOf(
                "Open Studio and choose a photo from Your Files.",
                "Use Brightness to make the picture lighter or darker.",
                "Use Contrast to change the difference between light and dark areas.",
                "Use Saturation to make colours stronger or softer. Use Warmth to make the picture look warmer or cooler.",
                "Choose Rotate 90° to turn the picture. Choose Reset if you want to return to the starting settings.",
                "Choose Export Edited Photo. NeaRer saves a new copy; your original photo is not overwritten."
            ),
            practice = "Make a slightly brighter copy of one photo. Compare it with the original before sharing."
        ),
        StudioLesson(
            id = "3d-character",
            title = "Add a 3D character to your movie",
            summary = "Bring a supported 3D character file into Studio and choose how it moves.",
            steps = listOf(
                "Open Studio and choose “Preview a 3D model or its built-in animations”.",
                "Choose a supported 3D character file ending in .GLB from your phone. The file is read locally.",
                "Move your fingers on the preview to look around the character. Pinch to zoom where supported by the preview.",
                "Use Add Another Character to add more characters. Studio currently allows up to seven in one scene.",
                "Select a character and use Size, Turn and Height to change its position and appearance. Use the reset button if you get lost.",
                "Choose when the character first appears and disappears in the movie. Select a built-in movement and set when it should play.",
                "Return to Studio when you finish. Unsupported files or files that exceed the safety limits will show an explanation instead of being forced to load."
            ),
            practice = "Add one small GLB character, change its size and turn, then choose when it appears in the movie."
        ),
        StudioLesson(
            id = "3d-character-appearance",
            title = "Make a 3D character blend into your movie",
            summary = "Adjust transparency, a soft oval cut-out and blend style for a character layer.",
            steps = listOf(
                "Open your movie's 3D character controls and select the character you want to change.",
                "Use Opacity to make the character more or less see-through. Start near 100% so the character stays clear.",
                "Turn on the Oval Mask when you want only the middle part of the character layer to show. Move its centre and change its width and height.",
                "Increase Edge Softness to make the oval edge fade gently instead of looking like a hard cut.",
                "Choose a blend style only when you want the character colours to interact with the movie underneath. Normal is the safest everyday choice.",
                "These appearance settings are applied during movie export. The current live 3D preview does not yet show the same mask and blend result, so check a short export before relying on the final look.",
                "Change one control at a time and use the normal setting again if the result becomes difficult to see."
            ),
            practice = "Make a short test with one character. Try lower opacity, then an oval mask, and export a short sample to inspect the actual result."
        ),
        StudioLesson(
            id = "3d-multiple-characters",
            title = "Build a scene with several 3D characters",
            summary = "Add characters one at a time and keep their size, position and timing easy to understand.",
            steps = listOf(
                "Open the 3D character workspace from the movie you are editing.",
                "Add the first supported GLB character and give it a useful size and height.",
                "Choose Add Another Character to bring in the next one. Studio supports up to seven characters in one movie scene.",
                "Select each character before changing its size, turn, height, animation or appearance. Check the selected character name so you do not change the wrong one.",
                "Set when each character should appear and disappear. Give characters different time windows if they should enter the story one after another.",
                "Keep the scene simple on phones with limited memory. Large character files and detailed textures use more memory even when the original files are small.",
                "Preview the scene, then export a short sample and inspect the result. The live preview and exported appearance are not yet identical for opacity, masks and blend styles."
            ),
            practice = "Add two small characters. Give them different sizes and appearance times, then export a short sample."
        ),
        StudioLesson(
            id = "recover-missing-media",
            title = "Reconnect a video or photo that moved",
            summary = "Restore a missing source file without starting your movie project again.",
            steps = listOf(
                "Open the saved movie from Your Movies in Studio.",
                "If a video or photo cannot be found, read the warning before changing anything. Your edit settings are still saved.",
                "Choose Find File or Reconnect and select the original video or photo from your phone.",
                "Check the clip preview and its start and end points. If the replacement is shorter, Studio may need to adjust the saved trim.",
                "If you cannot find the original, do not choose a different file unless you are happy to replace that clip's picture.",
                "For missing music, choose the music file again when Studio offers the audio recovery option.",
                "Play the whole movie before exporting to make sure every source is present."
            ),
            practice = "Move a test source only if you can safely restore it, then reopen the project and practise reconnecting it."
        ),
        StudioLesson(
            id = "continue-later",
            title = "Close your movie and continue later",
            summary = "Understand the difference between your saved project and the finished video.",
            steps = listOf(
                "NeaRer automatically saves the main movie project on this phone as you make changes. You do not need to export just to keep the saved clip edit.",
                "When you want to stop, use the Studio back button to leave the editor.",
                "Open Your Movies in Studio. Find the project you were working on.",
                "Choose that project to continue editing. Its clip list, clip order, trim points and background sound are saved with the project. Some other tools keep their settings separately for this project.",
                "Export only when you want to create a separate finished video file to watch or share.",
                "Keep the original videos, photos and music on your phone. The project remembers where they are and how the clips are arranged; it does not make a second copy of all your source files. If you delete or move an original file, NeaRer may not be able to find it."
            ),
            practice = "Create a short project, leave the editor, open it again from Your Movies and check that your clips are still there."
        ),
        StudioLesson(
            id = "save-movie",
            title = "Save and share your movie",
            summary = "Create a finished video while keeping your original clips safe.",
            steps = listOf(
                "Play your movie once and check the picture and sound.",
                "Choose Export to create a new video file.",
                "Choose a quality your phone can handle. Higher quality can take longer and use more space.",
                "Keep NeaRer open while the video is being created.",
                "When it finishes, open or share the new video. Your original clips stay as they were."
            ),
            practice = "Export a short test movie first. Check that it plays before making a longer one."
        )
    )

    /** Search every lesson without internet, including the actual instructions and practice task. */
    fun search(query: String): List<StudioLesson> {
        val needle = query.trim().lowercase(java.util.Locale.ROOT)
        if (needle.isEmpty()) return all
        return all.filter { lesson ->
            sequenceOf(lesson.title, lesson.summary, lesson.practice)
                .plus(lesson.steps.asSequence())
                .any { needle in it.lowercase(java.util.Locale.ROOT) }
        }
    }
}

/** Offline vector lesson artwork; drawn locally, with no downloads or network access. */
@Composable
private fun StudioFilmSchoolIllustration(lessonId: String, modifier: Modifier = Modifier) {
    val gold = Color(0xFFFFC857)
    val mint = Color(0xFF62E6C2)
    val blue = Color(0xFF4F86E8)
    val pale = Color(0xFFEAF0FF)
    val dark = Color(0xFF17233D)
    val illustrationDescription = when (lessonId) {
        "trim-video", "split-clip", "join-clips", "first-movie", "continue-later" -> "Illustration of video clips arranged on an editing timeline"
        "add-sound", "record-voice", "mix-audio" -> "Illustration of a microphone and audio sound waves"
        "add-words" -> "Illustration of a title placed over a video"
        "replace-background" -> "Illustration of a subject in front of a replacement landscape"
        "looks-and-effects" -> "Illustration of a movie effects frame"
        "export-quality", "save-movie" -> "Illustration of a movie being saved as a finished video"
        "edit-photo" -> "Illustration of a photo being edited"
        "3d-character-appearance" -> "Illustration of a 3D character with a soft mask and layered transparency"
        "3d-multiple-characters" -> "Illustration of several 3D characters arranged in one movie scene"
        "recover-missing-media" -> "Illustration of a video file being reconnected to an editing timeline"
        "3d-character" -> "Illustration of a 3D character"
        "transitions" -> "Illustration of two video clips blending together"
        "shape-warp" -> "Illustration of a picture adjustment control"
        else -> "Film School lesson illustration"
    }
    Canvas(modifier = modifier.semantics { contentDescription = illustrationDescription }) {
        val w = size.width
        val h = size.height
        drawRoundRect(dark, size = Size(w, h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(22f, 22f))
        drawRoundRect(Color(0xFF344568), topLeft = Offset(w * .04f, h * .12f), size = Size(w * .92f, h * .76f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f), style = Stroke(width = 2f))
        for (i in 0..5) {
            val x = w * (.12f + i * .145f)
            drawRoundRect(gold.copy(alpha = .75f), topLeft = Offset(x, h * .18f), size = Size(w * .045f, h * .055f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f))
            drawRoundRect(gold.copy(alpha = .75f), topLeft = Offset(x, h * .77f), size = Size(w * .045f, h * .055f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f))
        }
        when (lessonId) {
            "trim-video", "split-clip", "join-clips", "first-movie", "continue-later" -> {
                val y = h * .43f
                drawRoundRect(blue, topLeft = Offset(w * .18f, y), size = Size(w * .27f, h * .20f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(7f, 7f))
                drawRoundRect(mint, topLeft = Offset(w * .48f, y), size = Size(w * .30f, h * .20f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(7f, 7f))
                drawLine(gold, Offset(w * .45f, h * .34f), Offset(w * .45f, h * .68f), 4f, cap = StrokeCap.Round)
                drawCircle(gold, w * .025f, Offset(w * .45f, h * .34f))
            }
            "add-sound", "record-voice", "mix-audio" -> {
                drawRoundRect(blue, topLeft = Offset(w * .20f, h * .37f), size = Size(w * .12f, h * .27f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f))
                for (i in 0..12) {
                    val barH = h * (.10f + ((i * 7) % 5) * .035f)
                    val x = w * (.38f + i * .035f)
                    drawLine(if (i % 2 == 0) mint else gold, Offset(x, h * .51f - barH / 2), Offset(x, h * .51f + barH / 2), w * .014f, cap = StrokeCap.Round)
                }
            }
            "add-words" -> {
                drawRoundRect(blue, topLeft = Offset(w * .22f, h * .31f), size = Size(w * .56f, h * .40f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f))
                drawRoundRect(pale, topLeft = Offset(w * .32f, h * .43f), size = Size(w * .36f, h * .055f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f, 5f))
                drawRoundRect(gold, topLeft = Offset(w * .39f, h * .54f), size = Size(w * .22f, h * .035f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f))
            }
            "replace-background" -> {
                drawCircle(gold, h * .105f, Offset(w * .68f, h * .39f))
                val hill = Path().apply { moveTo(w * .20f, h * .69f); lineTo(w * .42f, h * .43f); lineTo(w * .58f, h * .62f); lineTo(w * .72f, h * .49f); lineTo(w * .83f, h * .69f); close() }
                drawPath(hill, mint)
                drawCircle(pale, h * .055f, Offset(w * .43f, h * .40f))
                drawLine(blue, Offset(w * .43f, h * .47f), Offset(w * .43f, h * .64f), 7f, cap = StrokeCap.Round)
            }
            "looks-and-effects", "export-quality", "save-movie" -> {
                drawRoundRect(blue, topLeft = Offset(w * .29f, h * .29f), size = Size(w * .42f, h * .43f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f))
                drawCircle(gold, h * .07f, Offset(w * .50f, h * .43f))
                drawLine(mint, Offset(w * .50f, h * .55f), Offset(w * .50f, h * .68f), 5f, cap = StrokeCap.Round)
                drawLine(mint, Offset(w * .43f, h * .61f), Offset(w * .50f, h * .68f), 5f, cap = StrokeCap.Round)
                drawLine(mint, Offset(w * .57f, h * .61f), Offset(w * .50f, h * .68f), 5f, cap = StrokeCap.Round)
            }
            "edit-photo" -> {
                drawRoundRect(blue, topLeft = Offset(w * .23f, h * .29f), size = Size(w * .54f, h * .43f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f))
                drawCircle(gold, h * .07f, Offset(w * .64f, h * .40f))
                val hill = Path().apply { moveTo(w * .29f, h * .67f); lineTo(w * .44f, h * .49f); lineTo(w * .55f, h * .61f); lineTo(w * .65f, h * .51f); lineTo(w * .72f, h * .67f); close() }
                drawPath(hill, mint)
            }
            "3d-character-appearance" -> {
                // A character silhouette, a soft oval cut-out and layered transparency controls.
                drawRoundRect(blue.copy(alpha = .45f), topLeft = Offset(w * .18f, h * .28f), size = Size(w * .64f, h * .45f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f))
                drawCircle(gold.copy(alpha = .55f), h * .075f, Offset(w * .50f, h * .39f))
                drawLine(mint.copy(alpha = .62f), Offset(w * .50f, h * .48f), Offset(w * .50f, h * .67f), 9f, cap = StrokeCap.Round)
                drawOval(Color.White.copy(alpha = .18f), topLeft = Offset(w * .35f, h * .30f), size = Size(w * .30f, h * .40f), style = Stroke(width = 3f))
                drawLine(gold, Offset(w * .24f, h * .78f), Offset(w * .76f, h * .78f), 4f, cap = StrokeCap.Round)
                drawCircle(mint, h * .025f, Offset(w * .61f, h * .78f))
            }
            "3d-multiple-characters" -> {
                listOf(
                    Triple(w * .34f, gold, mint),
                    Triple(w * .50f, mint, blue),
                    Triple(w * .66f, blue, gold)
                ).forEach { (cx, headColor, bodyColor) ->
                    drawCircle(headColor, h * .055f, Offset(cx, h * .39f))
                    drawLine(bodyColor, Offset(cx, h * .46f), Offset(cx, h * .65f), 7f, cap = StrokeCap.Round)
                    drawLine(bodyColor, Offset(cx, h * .51f), Offset(cx - w * .055f, h * .60f), 5f, cap = StrokeCap.Round)
                    drawLine(bodyColor, Offset(cx, h * .51f), Offset(cx + w * .055f, h * .60f), 5f, cap = StrokeCap.Round)
                }
                drawLine(gold, Offset(w * .23f, h * .75f), Offset(w * .77f, h * .75f), 3f, cap = StrokeCap.Round)
            }
            "recover-missing-media" -> {
                // A broken source link reconnecting to a saved clip without changing its edit.
                drawRoundRect(blue, topLeft = Offset(w * .17f, h * .35f), size = Size(w * .25f, h * .27f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
                drawRoundRect(mint, topLeft = Offset(w * .58f, h * .35f), size = Size(w * .25f, h * .27f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
                drawLine(gold, Offset(w * .43f, h * .48f), Offset(w * .56f, h * .48f), 5f, cap = StrokeCap.Round)
                drawCircle(gold, h * .035f, Offset(w * .50f, h * .48f))
                drawLine(pale, Offset(w * .25f, h * .70f), Offset(w * .75f, h * .70f), 3f, cap = StrokeCap.Round)
                drawLine(mint, Offset(w * .50f, h * .66f), Offset(w * .50f, h * .74f), 4f, cap = StrokeCap.Round)
            }
            "3d-character" -> {
                val cx = w * .50f
                drawCircle(gold, h * .075f, Offset(cx, h * .34f))
                drawLine(mint, Offset(cx, h * .43f), Offset(cx, h * .64f), 8f, cap = StrokeCap.Round)
                drawLine(blue, Offset(cx, h * .49f), Offset(cx - w * .12f, h * .59f), 7f, cap = StrokeCap.Round)
                drawLine(blue, Offset(cx, h * .49f), Offset(cx + w * .12f, h * .59f), 7f, cap = StrokeCap.Round)
                drawLine(mint, Offset(cx, h * .64f), Offset(cx - w * .08f, h * .73f), 7f, cap = StrokeCap.Round)
                drawLine(mint, Offset(cx, h * .64f), Offset(cx + w * .08f, h * .73f), 7f, cap = StrokeCap.Round)
            }
            "transitions" -> {
                drawRoundRect(blue, topLeft = Offset(w * .19f, h * .38f), size = Size(w * .25f, h * .24f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
                drawRoundRect(mint.copy(alpha = .75f), topLeft = Offset(w * .55f, h * .38f), size = Size(w * .25f, h * .24f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
                drawLine(gold, Offset(w * .43f, h * .50f), Offset(w * .57f, h * .50f), 5f, cap = StrokeCap.Round)
                drawCircle(gold, h * .045f, Offset(w * .50f, h * .50f))
            }
            "shape-warp" -> {
                drawCircle(blue, h * .18f, Offset(w * .50f, h * .50f), style = Stroke(width = 5f))
                drawCircle(mint, h * .07f, Offset(w * .50f, h * .50f))
                drawLine(gold, Offset(w * .30f, h * .50f), Offset(w * .70f, h * .50f), 3f, cap = StrokeCap.Round)
                drawLine(gold, Offset(w * .50f, h * .30f), Offset(w * .50f, h * .70f), 3f, cap = StrokeCap.Round)
            }
            else -> {
                drawRoundRect(blue, topLeft = Offset(w * .30f, h * .32f), size = Size(w * .40f, h * .36f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f))
                drawCircle(gold, h * .07f, Offset(w * .50f, h * .50f))
            }
        }
    }
}

@Composable
internal fun StudioFilmSchoolScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("nearer_studio_film_school", Context.MODE_PRIVATE)
    }
    val completed = remember(context) {
        mutableStateOf(preferences.getStringSet("completed_lessons", emptySet()).orEmpty().toSet())
    }
    var selectedLessonId by remember { mutableStateOf<String?>(null) }
    var searchText by remember { mutableStateOf("") }
    val visibleLessons = remember(searchText) { StudioFilmSchoolLessons.search(searchText) }
    var stepIndex by remember { mutableStateOf(0) }
    val selectedLesson = StudioFilmSchoolLessons.all.firstOrNull { it.id == selectedLessonId }

    BackHandler(enabled = selectedLesson != null) {
        selectedLessonId = null
        stepIndex = 0
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Midnight).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                if (selectedLesson == null) "‹  Studio" else "‹  All lessons",
                color = Mint,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable {
                    if (selectedLesson != null) {
                        selectedLessonId = null
                        stepIndex = 0
                    } else onBack()
                }.padding(vertical = 8.dp)
            )
            Text("Works offline", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        if (selectedLesson == null) {
            Text("NeaRer Film School", color = White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("Small lessons. Real creative skills.", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Learn by doing. Each lesson uses short, clear steps. You do not need internet or editing experience.",
                color = Muted,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("${completed.value.intersect(StudioFilmSchoolLessons.all.map { it.id }.toSet()).size} of ${StudioFilmSchoolLessons.all.size} lessons completed", color = Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Start anywhere. You can repeat a lesson whenever you need it.", color = Muted, fontSize = 12.sp)
                }
            }
            Text("Choose what you want to learn", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text("Each lesson is broken into short steps. Try the skill in Studio, then come back whenever you need a reminder.", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Search lessons") },
                placeholder = { Text("Try: sound, background, export…") }
            )
            if (visibleLessons.isEmpty()) {
                Text("No lesson found. Try a different word, such as music, colour or save.", color = Muted, fontSize = 13.sp)
            }
            visibleLessons.forEach { lesson ->
                val index = StudioFilmSchoolLessons.all.indexOf(lesson)
                val isDone = lesson.id in completed.value
                Surface(
                    color = Panel,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        selectedLessonId = lesson.id
                        stepIndex = 0
                    }
                ) {
                    Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        StudioFilmSchoolIllustration(lesson.id, Modifier.fillMaxWidth().height(112.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = Midnight, shape = RoundedCornerShape(9.dp)) {
                                Text(if (isDone) "✓" else "LESSON ${index + 1}", color = if (isDone) Mint else Gold,
                                    fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(lesson.title, color = White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("${lesson.steps.size} short steps · Practice included", color = Muted, fontSize = 10.sp)
                            }
                            Text(if (isDone) "Done" else "Start  ›", color = if (isDone) Mint else Gold,
                                fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(lesson.summary, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        } else {
            Text(selectedLesson.title, color = White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
            Text(selectedLesson.summary, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            StudioFilmSchoolIllustration(selectedLesson.id, Modifier.fillMaxWidth().height(176.dp))
            Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Step ${stepIndex + 1} of ${selectedLesson.steps.size}", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(selectedLesson.steps[stepIndex], color = White, fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Try it yourself", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(selectedLesson.practice, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (stepIndex > 0) {
                    Button(
                        onClick = { stepIndex-- },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = White)
                    ) { Text("Back") }
                }
                Button(
                    onClick = {
                        if (stepIndex < selectedLesson.steps.lastIndex) {
                            stepIndex++
                        } else {
                            val updated = completed.value + selectedLesson.id
                            completed.value = updated
                            preferences.edit().putStringSet("completed_lessons", updated).apply()
                            selectedLessonId = null
                            stepIndex = 0
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                ) {
                    Text(if (stepIndex == selectedLesson.steps.lastIndex) "Finish lesson" else "Next")
                }
            }
        }
    }
}
