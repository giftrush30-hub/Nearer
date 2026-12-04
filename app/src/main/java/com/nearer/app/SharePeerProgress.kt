package com.nearer.app

/** One phone's independent progress row during a group share. */
internal data class SharePeerProgress(
    val peerName: String,
    val fileName: String,
    val progress: Float,
    val status: String,
    val paused: Boolean = false,
    val endpointId: String = ""
)
