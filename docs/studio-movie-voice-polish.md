# NeaRer Movie Editor — offline voice polish

The Movie Editor can optionally apply one of the existing conventional Studio vocal-polish profiles to the original audio track carried by each video clip.

- Profiles: Clean Studio, Warm Condenser, Bright Pop, Podcast Voice, Clean Narration and Lead Vocal.
- Natural leaves the original clip audio unchanged.
- Processing is local and offline. The source video and its embedded audio are never modified.
- Background music is kept separate and is not passed through the voice processor.
- Decoded stereo Float PCM is processed in bounded blocks through the existing Media3 vocal-polish processor, staged to a temporary file, then mixed with clip audio and music before AAC encoding.
- Selecting a voice profile disables the whole-file unchanged-MP4 copy path. When video codecs and source samples permit, the video-only part may still use the existing safe transmux path while the audio is re-rendered.
- Project settings are stored under the movie's local preference namespace and are copied/deleted with the rest of the movie settings.

This is voice finishing, not automatic pitch correction, spectral denoising, voice cloning or a physical microphone simulation. The existing Sound Desk pitch-correction and live-monitor systems remain separate. Listening acceptance on real voice recordings and physical Android devices is still required.
