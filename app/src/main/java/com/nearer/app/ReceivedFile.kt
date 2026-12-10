package com.nearer.app

import java.io.File

/** File saved by NeaRer Share and displayed by the received-files library. */
internal data class ReceivedFile(
    val displayName: String,
    val file: File,
    val isAppBundle: Boolean = false
)
