package com.davidsakbulut.porthole.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import kotlin.concurrent.thread

/**
 * Bluetooth link to the PC agent. A loopback TCP port on the phone is bridged
 * to an RFCOMM socket, so the normal WebSocket client simply connects to
 * `127.0.0.1:<port>` and every feature works unchanged over Bluetooth.
 */
class BluetoothBridge(private val context: Context) {
    @Volatile
    var lastError: String? = null
        private set

    private var server: ServerSocket? = null
    private val open = mutableListOf<Closeable>()

    /**
     * Starts (or restarts) the bridge to [address]; returns the local port.
     * The caller checks BLUETOOTH_CONNECT first (see AppViewModel.connectTo).
     */
    @SuppressLint("MissingPermission")
    @Synchronized
    fun start(address: String): Int {
        stop()
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?: throw IOException("Bu telefonda Bluetooth yok")
        if (!adapter.isEnabled) throw IOException("Telefonda Bluetooth kapalı")
        val device = adapter.getRemoteDevice(address.uppercase())
        val listener = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        server = listener
        lastError = null
        thread(name = "bt-bridge", isDaemon = true) {
            while (!listener.isClosed) {
                val local = runCatching { listener.accept() }.getOrNull() ?: break
                val remote = runCatching {
                    device.createRfcommSocketToServiceRecord(SERVICE_UUID).also { it.connect() }
                }.onFailure {
                    lastError = "PC'ye Bluetooth ile ulaşılamadı — PC'de Bluetooth açık ve ajan Bluetooth modunda olmalı"
                }.getOrNull()
                if (remote == null) {
                    local.close()
                    continue
                }
                pump(local, remote)
            }
        }
        return listener.localPort
    }

    private fun pump(local: Socket, remote: BluetoothSocket) {
        synchronized(this) { open += local; open += remote }
        fun copy(from: InputStream, to: OutputStream) = thread(isDaemon = true) {
            val buf = ByteArray(16 * 1024)
            runCatching {
                while (true) {
                    val n = from.read(buf)
                    if (n < 0) break
                    to.write(buf, 0, n)
                    to.flush()
                }
            }
            runCatching { local.close() }
            runCatching { remote.close() }
        }
        local.tcpNoDelay = true
        copy(local.getInputStream(), remote.outputStream)
        copy(remote.inputStream, local.getOutputStream())
    }

    @Synchronized
    fun stop() {
        runCatching { server?.close() }
        server = null
        open.forEach { runCatching { it.close() } }
        open.clear()
    }

    companion object {
        /** Must match `SERVICE_UUID` in crates/agent-core/src/bluetooth.rs. */
        val SERVICE_UUID: UUID = UUID.fromString("7a8b0c6e-5d2f-4c1a-9e3b-504f5254484f")
    }
}
