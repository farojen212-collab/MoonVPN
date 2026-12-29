package com.moonvpn.app.core

import android.net.LocalSocket
import android.net.LocalSocketAddress
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader

class GephRpcException(message: String) : IOException(message)

/**
 * The engine's control protocol over the unix socket its config names: newline-delimited
 * JSON-RPC 2.0, one request per connection, one answer line back.
 *
 * Adapted from MLM VPN's `GephControl` (GPL-3.0, https://github.com/mlmvpn).
 */
class GephControl(private val socketPath: String) {

    @Throws(IOException::class)
    fun call(method: String, params: JSONArray = JSONArray(), timeoutMs: Int = 10_000): Any? {
        LocalSocket().use { socket ->
            socket.connect(LocalSocketAddress(socketPath, LocalSocketAddress.Namespace.FILESYSTEM))
            socket.soTimeout = timeoutMs
            val request = JSONObject()
                .put("jsonrpc", "2.0")
                .put("method", method)
                .put("params", params)
                .put("id", 1)
            socket.outputStream.write((request.toString() + "\n").toByteArray(Charsets.UTF_8))
            socket.outputStream.flush()
            val line = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8)).readLine()
                ?: throw IOException("the engine closed the control connection")
            val answer = JSONObject(line)
            answer.optJSONObject("error")?.let { throw GephRpcException(it.optString("message", "error")) }
            return answer.opt("result")?.takeIf { it != JSONObject.NULL }
        }
    }

    /** Whether anything is listening yet: one connect, no request. */
    fun reachable(): Boolean = runCatching {
        LocalSocket().use { it.connect(LocalSocketAddress(socketPath, LocalSocketAddress.Namespace.FILESYSTEM)) }
    }.isSuccess

    /** `conn_info`: whether the engine has a session to its exit. */
    fun connected(timeoutMs: Int = 4_000): Boolean {
        val info = call("conn_info", timeoutMs = timeoutMs) as? JSONObject ?: return false
        val sessions = info.optJSONArray("sessions") ?: return false
        return info.optString("state") == "Connected" && sessions.length() > 0
    }

    fun startRegistration(): Int =
        (unwrapOk(call("start_registration", timeoutMs = 30_000)) as? Number)?.toInt()
            ?: throw IOException("no registration index")

    /** Progress 0..1 and, once the proof-of-work puzzle is solved, the new account code. */
    fun pollRegistration(index: Int): Pair<Double, String?> {
        val o = unwrapOk(call("poll_registration", JSONArray().put(index), 10_000)) as? JSONObject
            ?: return 0.0 to null
        return o.optDouble("progress", 0.0) to o.optString("secret").takeIf { it.isNotBlank() && it != "null" }
    }

    /** Asks the engine to exit; it does, about 100 ms later. */
    fun stop() {
        runCatching { call("stop", timeoutMs = 2_000) }
    }

    companion object {
        /** Some builds wrap a Result as `{"Ok": value}`; accept both shapes. */
        fun unwrapOk(value: Any?): Any? {
            if (value is JSONObject && value.length() == 1 && value.has("Ok")) {
                return value.opt("Ok")?.takeIf { it != JSONObject.NULL }
            }
            if (value is JSONObject && value.length() == 1 && value.has("Err")) {
                throw GephRpcException(value.opt("Err")?.toString() ?: "error")
            }
            return value
        }
    }
}
