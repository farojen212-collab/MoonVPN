package com.moonvpn.app.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import kotlinx.coroutines.CompletableDeferred

/** Main-process side of the Psiphon tunnel running in the ":psiphon" process. */
class PsiphonClient(context: Context) {

    private val appContext = context.applicationContext
    private var service: Messenger? = null
    private var bound = false
    private var waiter: CompletableDeferred<Int>? = null

    @Volatile
    var state: Int = PsiphonIpc.STATE_STOPPED
        private set

    @Volatile
    var message: String = ""
        private set

    private val reply = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            if (msg.what != PsiphonIpc.MSG_STATE) return
            val data = msg.data ?: return
            state = data.getInt(PsiphonIpc.KEY_STATE, PsiphonIpc.STATE_STOPPED)
            message = data.getString(PsiphonIpc.KEY_MESSAGE).orEmpty()
            val port = data.getInt(PsiphonIpc.KEY_PORT, 0)
            val pending = waiter ?: return
            if (pending.isCompleted) return
            when {
                port > 0 -> pending.complete(port)
                state == PsiphonIpc.STATE_ERROR ->
                    pending.completeExceptionally(IllegalStateException(message.ifBlank { "Psiphon failed to start" }))
                state == PsiphonIpc.STATE_STOPPED ->
                    pending.completeExceptionally(IllegalStateException("Psiphon stopped"))
            }
        }
    })

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val target = Messenger(binder)
            service = target
            send(target, PsiphonIpc.MSG_START)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            state = PsiphonIpc.STATE_ERROR
            message = "Psiphon service disconnected"
            fail(IllegalStateException(message))
        }
    }

    /** Binds to the tunnel service; the returned deferred completes with the local SOCKS port. */
    fun start(): CompletableDeferred<Int> {
        waiter?.let { if (!it.isCompleted) it.completeExceptionally(IllegalStateException("Psiphon restarted")) }
        val deferred = CompletableDeferred<Int>()
        waiter = deferred
        state = PsiphonIpc.STATE_STARTING
        message = ""
        if (bound) {
            val target = service
            if (target != null) {
                send(target, PsiphonIpc.MSG_START)
                return deferred
            }
            release()
        }
        val intent = Intent(appContext, PsiphonTunnelService::class.java)
        val ok = try {
            appContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        } catch (e: Exception) {
            false
        }
        if (!ok) {
            bound = false
            deferred.completeExceptionally(IllegalStateException("Psiphon service unavailable"))
        } else {
            bound = true
        }
        return deferred
    }

    fun stop() {
        val target = service
        if (target != null) send(target, PsiphonIpc.MSG_STOP)
        state = PsiphonIpc.STATE_STOPPED
        fail(IllegalStateException("Psiphon stopped"))
        release()
    }

    private fun release() {
        if (bound) {
            bound = false
            runCatching { appContext.unbindService(connection) }
        }
        service = null
    }

    private fun fail(error: Throwable) {
        val pending = waiter
        waiter = null
        if (pending != null && !pending.isCompleted) pending.completeExceptionally(error)
    }

    private fun send(target: Messenger, what: Int) {
        try {
            val msg = Message.obtain(null, what)
            msg.replyTo = reply
            target.send(msg)
        } catch (e: RemoteException) {
            fail(IllegalStateException("Psiphon service unreachable"))
        }
    }
}
