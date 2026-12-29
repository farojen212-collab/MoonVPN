package com.moonvpn.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.util.Log
import ca.psiphon.PsiphonTunnel
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Runs the Psiphon tunnel in a dedicated process: two Go runtimes (Xray and Psiphon)
 * cannot live in the same process, so the main process talks to this service over IPC
 * and routes Xray's traffic into the local SOCKS proxy exposed here.
 */
class PsiphonTunnelService : Service(), PsiphonTunnel.HostService {

    private val worker = Executors.newSingleThreadExecutor()
    private val tunnel = AtomicReference<PsiphonTunnel?>(null)
    private val socksPort = AtomicInteger(0)

    @Volatile
    private var state: Int = PsiphonIpc.STATE_STOPPED

    @Volatile
    private var message: String = ""

    @Volatile
    private var client: Messenger? = null

    @Volatile
    private var configJson: String? = null

    private val incoming = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            val reply = msg.replyTo
            if (reply != null) client = reply
            when (msg.what) {
                PsiphonIpc.MSG_START -> start()
                PsiphonIpc.MSG_STOP -> worker.execute { stopTunnel() }
                PsiphonIpc.MSG_QUERY -> client?.let { sendState(it) }
            }
        }
    })

    override fun onBind(intent: Intent?): IBinder = incoming.binder

    override fun onDestroy() {
        val t = tunnel.getAndSet(null)
        state = PsiphonIpc.STATE_STOPPED
        socksPort.set(0)
        if (t != null) {
            val thread = Thread { runCatching { t.stop() } }
            thread.isDaemon = true
            thread.start()
        }
        worker.shutdownNow()
        super.onDestroy()
    }

    override fun getContext(): Context = applicationContext

    override fun getPsiphonConfig(): String {
        configJson?.let { return it }
        val text = readAsset(CONFIG_ASSET)
        configJson = text
        return text
    }

    override fun onListeningSocksProxyPort(port: Int) {
        socksPort.set(port)
        if (state != PsiphonIpc.STATE_CONNECTED) state = PsiphonIpc.STATE_LISTENING
        notifyClient()
    }

    override fun onConnecting() {
        if (state == PsiphonIpc.STATE_STOPPED) state = PsiphonIpc.STATE_STARTING
        notifyClient()
    }

    override fun onConnected() {
        state = PsiphonIpc.STATE_CONNECTED
        notifyClient()
    }

    override fun onExiting() {
        state = PsiphonIpc.STATE_STOPPED
        socksPort.set(0)
        notifyClient()
        stopSelf()
    }

    override fun onSocksProxyPortInUse(port: Int) {
        message = "socks port $port in use"
        notifyClient()
    }

    override fun onDiagnosticMessage(msg: String) {
        Log.d(TAG, msg)
        if (state == PsiphonIpc.STATE_STARTING && socksPort.get() == 0) message = msg
    }

    private fun start() {
        if (state != PsiphonIpc.STATE_STOPPED && state != PsiphonIpc.STATE_ERROR) {
            notifyClient()
            return
        }
        state = PsiphonIpc.STATE_STARTING
        message = ""
        socksPort.set(0)
        notifyClient()
        worker.execute {
            try {
                val entries = readServerEntries()
                val t = PsiphonTunnel.newPsiphonTunnel(this)
                t.setVpnMode(false)
                tunnel.set(t)
                t.startTunneling(entries)
            } catch (e: Throwable) {
                Log.e(TAG, "failed to start psiphon", e)
                tunnel.set(null)
                state = PsiphonIpc.STATE_ERROR
                message = e.message ?: e.javaClass.simpleName
                notifyClient()
                stopSelf()
            }
        }
    }

    private fun stopTunnel() {
        val t = tunnel.getAndSet(null)
        if (t != null) runCatching { t.stop() }
        socksPort.set(0)
        state = PsiphonIpc.STATE_STOPPED
        message = ""
        notifyClient()
        stopSelf()
    }

    private fun notifyClient() {
        val target = client ?: return
        sendState(target)
    }

    private fun sendState(target: Messenger) {
        val data = Bundle().apply {
            putInt(PsiphonIpc.KEY_STATE, state)
            putInt(PsiphonIpc.KEY_PORT, socksPort.get())
            putString(PsiphonIpc.KEY_MESSAGE, message)
        }
        try {
            val msg = Message.obtain(null, PsiphonIpc.MSG_STATE)
            msg.data = data
            target.send(msg)
        } catch (_: RemoteException) {
        }
    }

    private fun readAsset(name: String): String =
        applicationContext.assets.open(name).use { it.readBytes().toString(Charsets.UTF_8) }

    private fun readServerEntries(): String {
        val raw = readAsset(SERVER_ENTRIES_ASSET)
        val builder = StringBuilder(raw.length)
        for (line in raw.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            builder.append(trimmed).append('\n')
        }
        return builder.toString()
    }

    private companion object {
        const val TAG = "PsiphonTunnel"
        const val CONFIG_ASSET = "psiphon_config.json"
        const val SERVER_ENTRIES_ASSET = "psiphon_server_entries.txt"
    }
}
