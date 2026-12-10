package com.januam.companion.transport

import com.januam.companion.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class TransportKind { USB, WIFI, BLUETOOTH }

sealed class ConnState {
    object Idle : ConnState()
    data class Connecting(val via: TransportKind) : ConnState()
    data class Connected(val via: TransportKind, val host: String) : ConnState()
    data class Failed(val reason: String) : ConnState()
}

private val json = Json { ignoreUnknownKeys = true; isLenient = true }

class ConnectionManager(private val scope: CoroutineScope) {
    private val transport = WsTransport()

    private val _state = MutableStateFlow<ConnState>(ConnState.Idle)
    val state: StateFlow<ConnState> = _state.asStateFlow()

    private val _snapshots = MutableStateFlow<SystemSnapshot?>(null)
    val snapshots: StateFlow<SystemSnapshot?> = _snapshots.asStateFlow()

    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying.asStateFlow()

    fun connectUsb()               = connect(TransportKind.USB,  "ws://127.0.0.1:7437/ws")
    fun connectWifi(host: String)  = connect(TransportKind.WIFI, "ws://$host:7437/ws")

    private fun connect(kind: TransportKind, url: String) {
        _state.value = ConnState.Connecting(kind)
        transport.close()
        transport.connect(url) { ok ->
            if (ok) {
                _state.value = ConnState.Connected(kind, url)
                scope.launch { collectMessages() }
            } else {
                _state.value = ConnState.Failed(
                    if (kind == TransportKind.USB)
                        "USB failed — run: adb reverse tcp:7437 tcp:7437"
                    else "Cannot reach $url"
                )
            }
        }
    }

    private suspend fun collectMessages() {
        transport.incoming.collect { raw ->
            runCatching { json.decodeFromString<ServerMessage>(raw) }
                .onSuccess { msg ->
                    when (msg.msg_type) {
                        "snapshot"    -> _snapshots.value = msg.toSnapshot()
                        "now_playing" -> _nowPlaying.value = msg.toNowPlaying()
                    }
                }
        }
    }

    fun send(event: InputEvent) {
        transport.send(json.encodeToString(event))
    }

    fun disconnect() {
        transport.close()
        _state.value  = ConnState.Idle
        _snapshots.value   = null
        _nowPlaying.value  = null
    }
}
