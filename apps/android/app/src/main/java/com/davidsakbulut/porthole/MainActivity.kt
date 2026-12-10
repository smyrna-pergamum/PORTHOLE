package com.davidsakbulut.porthole

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.davidsakbulut.porthole.transport.TransportKind
import com.davidsakbulut.porthole.ui.components.*
import com.davidsakbulut.porthole.ui.screens.*
import com.davidsakbulut.porthole.ui.theme.Navy900
import com.davidsakbulut.porthole.ui.theme.PortholeTheme
import com.davidsakbulut.porthole.viewmodel.AppViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handlePairingLink(intent)
        setContent { PortholeTheme { PortholeApp(vm) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handlePairingLink(intent)
    }

    /** `porthole://pair?host=192.168.1.42[&port=7437]` — printed as a QR code by the desktop app. */
    private fun handlePairingLink(intent: Intent?) {
        val uri: Uri = intent?.data ?: return
        if (uri.scheme != "porthole" || uri.host != "pair") return
        val host = uri.getQueryParameter("host")?.takeIf { it.isNotBlank() } ?: return
        val port = uri.getQueryParameter("port")?.toIntOrNull()
        vm.connectWifi(if (port != null) "$host:$port" else host)
    }
}

@Composable
private fun PortholeApp(vm: AppViewModel) {
    val nav = rememberNavController()
    val conn by vm.connState.collectAsState()
    val hosts by vm.discoveredHosts.collectAsState()
    val scanning by vm.scanning.collectAsState()
    val lastHost by vm.lastWifiHost.collectAsState()
    var pairingOpen by remember { mutableStateOf(false) }
    var devTab by remember { mutableIntStateOf(0) }
    val wide = LocalConfiguration.current.screenWidthDp >= 600

    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.toastFlow.collect { toast = it } }
    LaunchedEffect(toast) { if (toast != null) { delay(2200); toast = null } }

    LaunchedEffect(pairingOpen) { if (pairingOpen) vm.startDiscovery() else vm.stopDiscovery() }

    val backStack by nav.currentBackStackEntryAsState()
    val current = Dest.entries.firstOrNull { it.route == backStack?.destination?.route } ?: Dest.HOME
    val go: (Dest, Int?) -> Unit = { dest, tab ->
        if (tab != null) devTab = tab
        nav.navigateTop(dest)
    }

    Box(Modifier.fillMaxSize().background(Navy900)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            TopConnectionBar(
                state = conn,
                onOpenPairing = { pairingOpen = true },
                onSelectTransport = { kind ->
                    when (kind) {
                        TransportKind.USB -> vm.connectUsb()
                        TransportKind.WIFI -> lastHost?.let(vm::connectWifi) ?: run { pairingOpen = true }
                        TransportKind.BLUETOOTH -> vm.toast("Bluetooth HID henüz desteklenmiyor")
                    }
                },
            )
            NavHost(nav, startDestination = Dest.HOME.route, modifier = Modifier.weight(1f)) {
                composable(Dest.HOME.route) { HomeScreen(vm, wide, go) }
                composable(Dest.DISPLAY.route) { DisplayScreen(vm) }
                composable(Dest.HEALTH.route) { SystemHealthScreen(vm) }
                composable(Dest.INPUT.route) { RemoteInputScreen(vm) }
                composable(Dest.DECK.route) { ControlDeckScreen(vm) }
                composable(Dest.DEV.route) { DeveloperScreen(vm, devTab) }
            }
            BottomNav(current) { go(it, null) }
        }
        ToastHost(toast, Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp))
    }

    if (pairingOpen) {
        PairingDialog(
            state = conn,
            hosts = hosts,
            scanning = scanning,
            initialHost = lastHost.orEmpty(),
            onConnectHost = vm::connectWifi,
            onConnectUsb = vm::connectUsb,
            onDisconnect = vm::disconnect,
            onDismiss = { pairingOpen = false },
        )
    }
}

private fun NavHostController.navigateTop(dest: Dest) {
    navigate(dest.route) {
        popUpTo(Dest.HOME.route) { saveState = dest != Dest.DEV }
        launchSingleTop = true
        restoreState = dest != Dest.DEV
    }
}
