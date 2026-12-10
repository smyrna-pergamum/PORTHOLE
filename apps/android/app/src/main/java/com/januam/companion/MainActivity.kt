package com.januam.companion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.januam.companion.ui.screens.*
import com.januam.companion.ui.theme.NeuSurface
import com.januam.companion.ui.theme.PortholeTheme
import com.januam.companion.viewmodel.AppViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PortholeTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = NeuSurface) {
                    val nav = rememberNavController()
                    val vm: AppViewModel = viewModel()

                    NavHost(navController = nav, startDestination = "home") {
                        composable("home")          { HomeScreen(nav, vm) }
                        composable("system_health") { SystemHealthScreen(nav, vm) }
                        composable("remote_input")  { RemoteInputScreen(nav, vm) }
                        composable("control_deck")  { ControlDeckScreen(nav, vm) }
                        composable("display")       { DisplayScreen(nav) }
                        composable("developer")     { DeveloperScreen(nav) }
                        composable("automation")    { AutomationScreen(nav) }
                    }
                }
            }
        }
    }
}
