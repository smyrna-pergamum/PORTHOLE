package com.januam.companion.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.januam.companion.model.InputEvent
import com.januam.companion.transport.ConnectionManager

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val connectionManager = ConnectionManager(viewModelScope)

    fun connectUsb() = connectionManager.connectUsb()

    fun connectWifi(host: String) = connectionManager.connectWifi(host)

    fun disconnect() = connectionManager.disconnect()

    fun send(event: InputEvent) = connectionManager.send(event)

    override fun onCleared() {
        super.onCleared()
        connectionManager.disconnect()
    }
}
