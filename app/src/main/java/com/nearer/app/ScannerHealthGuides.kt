package com.nearer.app

internal data class ScannerHealthGuide(
    val id: String,
    val title: String,
    val introduction: String,
    val steps: List<String>,
    val boundary: String
)

internal object ScannerHealthGuides {
    val guides = listOf(
        ScannerHealthGuide(
            "face-skin", "Face and skin",
            "A gentle visual check of what you can see today.",
            listOf(
                "Move to a bright room with soft, even light. Avoid strong sunlight or coloured bulbs.",
                "Hold the phone at a comfortable distance and look at your face on the screen.",
                "Notice only visible changes such as a new mark, swelling, rash or difference from your usual appearance.",
                "If something concerns you, arrange a proper health check. A phone photo cannot identify the cause."
            ),
            "This is a visual observation only. It cannot diagnose a skin condition or reliably assess a person's health from their face."
        ),
        ScannerHealthGuide(
            "eyes", "Eyes",
            "Look for visible changes without touching your eyes.",
            listOf(
                "Use a bright room with natural-looking light. Do not shine the phone flash into your eyes.",
                "Look straight ahead and notice visible redness, swelling, discharge or a change in appearance.",
                "Blink normally. Stop if your eyes feel uncomfortable.",
                "Sudden vision loss, severe eye pain or an eye injury needs urgent professional care."
            ),
            "A phone camera cannot diagnose anaemia, jaundice, infection or eye disease from eye colour."
        ),
        ScannerHealthGuide(
            "mouth", "Mouth and tongue",
            "A simple look at visible changes inside your mouth.",
            listOf(
                "Wash your hands before touching your face. Use a mirror or the front camera.",
                "Open your mouth gently and look at your tongue, gums and visible surfaces.",
                "Notice sores, swelling, bleeding or changes that are new or not healing.",
                "If a sore, lump or patch persists, arrange a dental or medical examination."
            ),
            "A photo cannot confirm an infection, vitamin deficiency or other disease."
        ),
        ScannerHealthGuide(
            "wound", "Skin or wound record",
            "Keep track of a visible area without touching or disturbing it.",
            listOf(
                "Do not remove a dressing or touch an open wound just to take a picture.",
                "If it is safe, take a clear photo from a comfortable distance in good light.",
                "Notice whether the area looks more red, swollen or painful than before.",
                "Seek medical help for spreading redness, increasing pain, pus, fever or a wound that is not healing."
            ),
            "NeaRer does not judge wound severity or replace wound care. A photo comparison is not a diagnosis."
        ),
        ScannerHealthGuide(
            "movement", "Movement and steadiness",
            "Notice how movement feels during an ordinary, safe activity.",
            listOf(
                "Choose a clear space and stay close to something stable you can hold.",
                "Walk a few normal steps only if you feel safe doing so. Do not attempt a balance challenge alone.",
                "Notice new difficulty, shaking, weakness, pain or unsteadiness.",
                "Stop immediately if you feel dizzy, weak or unsafe. Sudden weakness on one side or trouble speaking is an emergency."
            ),
            "This is a self-observation guide, not a neurological or mobility assessment."
        ),
        ScannerHealthGuide(
            "symptoms", "How are you feeling?",
            "Take a moment to notice and describe what you are experiencing.",
            listOf(
                "Choose the main thing bothering you, using your own words.",
                "Think about when it started and whether it is getting better, worse or staying the same.",
                "Notice any other symptoms that came with it.",
                "Share these details with a qualified health professional if you need care."
            ),
            "A symptom checklist cannot identify the cause or rule out a serious condition."
        )
    )

    fun find(id: String): ScannerHealthGuide? = guides.firstOrNull { it.id == id }
}

internal object ScannerBreathingRate {
    fun breathsPerMinute(breathsCountedInThirtySeconds: Int): Int? =
        if (breathsCountedInThirtySeconds in 0..60) breathsCountedInThirtySeconds * 2 else null
}
