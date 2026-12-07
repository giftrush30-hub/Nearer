package com.nearer.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import java.io.Closeable

/**
 * UI-side binding for the foreground OpenSend service.
 *
 * The service owns the hotspot reservation and HTTP server. This client only
 * forwards state to the current screen and can detach without stopping an
 * active transfer, allowing it to survive Activity recreation/backgrounding.
 */
internal class OpenSendServiceClient(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private var binder: OpenSendForegroundService.LocalBinder? = null
    private var bound = false
    private var binding = false
    private var pendingFiles: List<OpenSendFile>? = null
    private var stateCallback: ((OpenSendSession?, String?) -> Unit)? = null

    private val listener = object : OpenSendForegroundService.Listener {
        override fun onOpenSendStateChanged(session: OpenSendSession?, message: String?) {
            stateCallback?.invoke(session, message)
        }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val local = service as? OpenSendForegroundService.LocalBinder
            if (local == null) {
                clearDeadBinding("NeaRer could not connect to its background sharing service.")
                return
            }
            binder = local
            bound = true
            binding = false
            local.addListener(listener)
            pendingFiles?.let { files ->
                pendingFiles = null
                runCatching { local.startSession(files) }
                    .onFailure { error ->
                        OpenSendForegroundService.stop(appContext)
                        stateCallback?.invoke(null, error.localizedMessage ?: "Could not start local sharing.")
                    }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            // Android may reconnect this binding automatically, so keep bound=true.
            binder = null
            binding = false
            stateCallback?.invoke(null, "The background sharing service disconnected. Reopen Share to reconnect.")
        }

        override fun onBindingDied(name: ComponentName?) {
            clearDeadBinding("The background sharing connection ended. Reopen Share to reconnect.")
        }

        override fun onNullBinding(name: ComponentName?) {
            clearDeadBinding("NeaRer's background sharing service did not provide a connection.")
        }
    }

    @Synchronized
    fun attach(onStateChanged: (OpenSendSession?, String?) -> Unit) {
        stateCallback = onStateChanged
        ensureBound()
    }

    @Synchronized
    fun start(files: List<OpenSendFile>, onStateChanged: (OpenSendSession?, String?) -> Unit) {
        require(files.isNotEmpty()) { "Choose at least one file to share." }
        stateCallback = onStateChanged
        pendingFiles = files
        try {
            OpenSendForegroundService.start(appContext)
            binder?.let { local ->
                pendingFiles = null
                runCatching { local.startSession(files) }
                    .onFailure { error ->
                        OpenSendForegroundService.stop(appContext)
                        stateCallback?.invoke(null, error.localizedMessage ?: "Could not start local sharing.")
                    }
            } ?: ensureBound()
        } catch (error: Exception) {
            pendingFiles = null
            stateCallback?.invoke(null, error.localizedMessage ?: "Could not start background sharing.")
        }
    }

    @Synchronized
    fun stop() {
        pendingFiles = null
        try {
            binder?.stopSession() ?: OpenSendForegroundService.stop(appContext)
        } catch (_: Exception) {
            OpenSendForegroundService.stop(appContext)
        }
    }

    @Synchronized
    private fun clearDeadBinding(message: String) {
        try { binder?.removeListener(listener) } catch (_: Exception) { }
        if (bound) {
            try { appContext.unbindService(connection) } catch (_: Exception) { }
        }
        binder = null
        bound = false
        binding = false
        stateCallback?.invoke(null, message)
    }

    private fun ensureBound() {
        if (bound || binding) return
        binding = true
        try {
            val intent = Intent(appContext, OpenSendForegroundService::class.java)
            val accepted = appContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
            bound = accepted
            binding = false
            if (!accepted) {
                stateCallback?.invoke(null, "NeaRer could not connect to its background sharing service.")
            }
        } catch (error: Exception) {
            binding = false
            stateCallback?.invoke(null, error.localizedMessage ?: "Could not connect to background sharing.")
        }
    }

    @Synchronized
    override fun close() {
        // If navigation happens before Android delivers the service binding,
        // the queued files would otherwise be discarded while the started
        // foreground service and its notification remain alive without a session.
        val abandonedStart = pendingFiles != null && binder == null
        pendingFiles = null
        stateCallback = null
        if (abandonedStart) OpenSendForegroundService.stop(appContext)
        if (bound) {
            try { binder?.removeListener(listener) } catch (_: Exception) { }
            try { appContext.unbindService(connection) } catch (_: Exception) { }
        }
        binder = null
        bound = false
        binding = false
    }
}
