package com.moonvpn.app.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object VpnState {
    enum class Phase { STOPPED, STARTING, CONNECTED, STOPPING }

    data class Status(
        val phase: Phase = Phase.STOPPED,
        val profileId: String = "",
        val profileName: String = "",
        val host: String = "",
        val protocol: String = "",
        val engine: String = "",
        val error: String = "",
        val connectedAt: Long = 0L,
        val speedUp: Long = 0L,
        val speedDown: Long = 0L,
        val totalUp: Long = 0L,
        val totalDown: Long = 0L
    ) {
        val isActive: Boolean get() = phase == Phase.CONNECTED || phase == Phase.STARTING
    }

    const val ERROR_NEED_PERMISSION = "need_permission"

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status

    fun update(transform: (Status) -> Status) {
        _status.value = transform(_status.value)
    }

    fun set(value: Status) {
        _status.value = value
    }
}
