package com.moonvpn.app.service

object PsiphonIpc {
    const val MSG_START = 1
    const val MSG_STOP = 2
    const val MSG_QUERY = 3
    const val MSG_STATE = 10

    const val KEY_STATE = "state"
    const val KEY_PORT = "port"
    const val KEY_MESSAGE = "message"

    const val STATE_STOPPED = 0
    const val STATE_STARTING = 1
    const val STATE_LISTENING = 2
    const val STATE_CONNECTED = 3
    const val STATE_ERROR = 4
}
