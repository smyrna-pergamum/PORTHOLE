package com.davidsakbulut.porthole.transport

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DiscoveredHost(val name: String, val address: String, val port: Int)

/**
 * Finds desktop agents advertised as `_porthole._tcp` on the local network.
 * NsdManager can only resolve one service at a time, so resolves are queued.
 */
class NsdDiscovery(context: Context) {
    private val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager

    private val _hosts = MutableStateFlow<List<DiscoveredHost>>(emptyList())
    val hosts: StateFlow<List<DiscoveredHost>> = _hosts.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val pending = ArrayDeque<NsdServiceInfo>()
    private var resolving = false
    private var listener: NsdManager.DiscoveryListener? = null

    fun start() {
        if (listener != null) return
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) { _scanning.value = true }
            override fun onDiscoveryStopped(serviceType: String) { _scanning.value = false }
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _scanning.value = false
                listener = null
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) { _scanning.value = false }
            override fun onServiceFound(info: NsdServiceInfo) = enqueue(info)
            override fun onServiceLost(info: NsdServiceInfo) {
                _hosts.update { list -> list.filterNot { it.name == info.serviceName } }
            }
        }
        listener = l
        runCatching { nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, l) }
            .onFailure { listener = null }
    }

    fun stop() {
        listener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        listener = null
        _scanning.value = false
        synchronized(pending) { pending.clear() }
    }

    private fun enqueue(info: NsdServiceInfo) {
        synchronized(pending) {
            pending.addLast(info)
            if (resolving) return
            resolving = true
        }
        resolveNext()
    }

    @Suppress("DEPRECATION") // resolveService(listener) is the only API below Android 14.
    private fun resolveNext() {
        val next = synchronized(pending) {
            pending.removeFirstOrNull().also { if (it == null) resolving = false }
        } ?: return
        nsd.resolveService(next, object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = resolveNext()
            override fun onServiceResolved(info: NsdServiceInfo) {
                val address = info.host?.hostAddress
                if (address != null) {
                    val host = DiscoveredHost(displayName(info.serviceName), address, info.port)
                    _hosts.update { list -> list.filterNot { it.address == address } + host }
                }
                resolveNext()
            }
        })
    }

    private fun displayName(serviceName: String): String =
        serviceName.removePrefix("PORTHOLE-").ifBlank { serviceName }

    private companion object {
        const val SERVICE_TYPE = "_porthole._tcp"
    }
}
