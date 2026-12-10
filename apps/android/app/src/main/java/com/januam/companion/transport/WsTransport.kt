package com.januam.companion.transport

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import okhttp3.*
import okio.ByteString
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class WsTransport {
    private val client = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .build()

    private var ws: WebSocket? = null
    private val _incoming = Channel<String>(Channel.UNLIMITED)
    val incoming: Flow<String> = _incoming.receiveAsFlow()

    fun connect(url: String, onConnected: (Boolean) -> Unit) {
        val req = Request.Builder().url(url).build()
        ws = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onConnected(true)
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                _incoming.trySend(text)
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onConnected(false)
                _incoming.close(t)
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _incoming.close()
            }
        })
    }

    fun send(json: String): Boolean = ws?.send(json) ?: false

    fun close() {
        ws?.close(1000, "user_disconnect")
        ws = null
    }

    val isOpen: Boolean get() = ws != null
}
