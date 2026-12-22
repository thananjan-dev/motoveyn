package com.motoveyn.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.motoveyn.app.ui.components.EaseOutSnappy
import com.motoveyn.app.ui.components.MotoveynBottomBar
import com.motoveyn.app.ui.components.LocalTabReselection
import androidx.compose.runtime.CompositionLocalProvider
import com.motoveyn.app.ui.components.MotoveynBrandLogo
import com.motoveyn.app.ui.screens.BackupPrivacyScreen
import com.motoveyn.app.ui.screens.BleScannerScreen
import com.motoveyn.app.ui.screens.BikeSetupScreen
import com.motoveyn.app.ui.screens.CallBridgeScreen
import com.motoveyn.app.ui.screens.DiagnosticsScreen
import com.motoveyn.app.ui.screens.DocumentVaultScreen
import com.motoveyn.app.ui.screens.FuelScreen
import com.motoveyn.app.ui.screens.GarageScreen
import com.motoveyn.app.ui.screens.HomeScreen
import com.motoveyn.app.ui.screens.LogRefuelScreen
import com.motoveyn.app.ui.screens.NavigationHubScreen
import com.motoveyn.app.ui.screens.OnboardingScreen
import com.motoveyn.app.ui.screens.OwnerManualScreen
import com.motoveyn.app.ui.screens.RepairChecklistScreen
import com.motoveyn.app.ui.screens.ServiceLogScreen
import com.motoveyn.app.ui.screens.SettingsScreen
import com.motoveyn.app.ui.screens.WarningsEmergencyScreen
import com.motoveyn.app.ui.theme.LocalMotoveynColors
import com.motoveyn.app.ui.theme.MotoveynTheme
import com.motoveyn.app.viewmodel.MotoveynViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        // Retry while-in-use location after the rider grants access or returns from GPS settings.
        com.motoveyn.app.ble.MotoveynBleManager.getInstance(this).refreshRideService()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MotoveynViewModel = viewModel()
            val settings by vm.settings.collectAsState()

            MotoveynTheme(
                darkTheme = settings.oledDarkMode,
                dynamicColor = settings.dynamicMaterialYou
            ) {
                if (settings.bikeSetupComplete) {
                    MotoveynAppRoot(vm)
                } else {
                    BikeSetupScreen(vm, firstRun = true, onClose = vm::skipBikeSetup)
                }
            }
        }
    }
}

@Composable
private fun MotoveynAppRoot(vm: MotoveynViewModel) {
    val colors = LocalMotoveynColors.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "home"
    val banner by vm.statusBanner.collectAsState()

    // Brief animated Motoveyn brand reveal on cold launch (850ms)
    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(850)
        showSplash = false
    }

    LaunchedEffect(banner) {
        if (banner != null) {
            delay(2400)
            vm.clearBanner()
        }
    }

    var reselection by remember { mutableStateOf(0) }
    var pickingRoute by remember { mutableStateOf(false) }
    if (pickingRoute) {
        com.motoveyn.app.ui.components.RoutePicker(vm, dismiss = { pickingRoute = false }) {
            pickingRoute = false
            navController.navigate("navhub") { launchSingleTop = true }
        }
    }

    val activeBottomTab = when (currentRoute) {
        "home", "call", "navhub", "scanner" -> "home"
        "fuel", "logrefuel" -> "fuel"
        "garage", "history", "rides", "manual", "bike_setup", "vault", "repairs", "emergency", "service_log", "service_new/{type}", "service_edit/{id}" -> "garage"
        else -> "settings"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = colors.canvas,
            bottomBar = {
                MotoveynBottomBar(
                    currentRoute = activeBottomTab,
                    onNavigate = { pickingRoute = true },
                    onShortcut = { route -> navController.navigate(route) { launchSingleTop = true } },
                    onSelect = { tab ->
                        if (currentRoute == tab) {
                            reselection++
                        } else if (activeBottomTab == tab && navController.popBackStack(tab, false)) {
                            // A second tap returns to the tab root without restoring its detail screen.
                        } else {
                            navController.navigate(tab) {
                                popUpTo("home") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            CompositionLocalProvider(LocalTabReselection provides reselection) {
                NavHost(
                    navController = navController,
                    startDestination = "home",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding()),
                    enterTransition = { fadeIn(tween(240, easing = EaseOutSnappy)) },
                    exitTransition = { fadeOut(tween(180)) }
                ) {
                    composable("home") {
                        HomeScreen(vm = vm, onNavigate = { navController.navigate(it) })
                    }
                    composable(
                        route = "call",
                        enterTransition = { slideInVertically(tween(280, easing = EaseOutSnappy)) { it / 3 } + fadeIn(tween(220)) },
                        exitTransition = { slideOutVertically(tween(200)) { it / 3 } + fadeOut(tween(180)) }
                    ) {
                        CallBridgeScreen(vm = vm, onBack = { navController.popBackStack() })
                    }
                    composable("navhub") {
                        NavigationHubScreen(vm = vm, onBack = { navController.popBackStack() })
                    }
                    composable(
                        route = "scanner",
                        enterTransition = { slideInVertically(tween(260, easing = EaseOutSnappy)) { it / 3 } + fadeIn(tween(220)) }
                    ) {
                        BleScannerScreen(vm = vm, onBack = { navController.popBackStack() })
                    }
                    composable("fuel") {
                        FuelScreen(vm = vm, onNavigate = { navController.navigate(it) })
                    }
                    composable(
                        route = "logrefuel",
                        enterTransition = { slideInVertically(tween(260, easing = EaseOutSnappy)) { it / 3 } + fadeIn(tween(220)) }
                    ) {
                        LogRefuelScreen(vm = vm, onBack = { navController.popBackStack() })
                    }
                    composable("manual") {
                        OwnerManualScreen { navController.popBackStack() }
                    }
                    composable("bike_setup") {
                        BikeSetupScreen(vm, firstRun = false, onClose = { navController.popBackStack() })
                    }
                    composable("history") {
                        com.motoveyn.app.ui.screens.ServiceHistoryScreen(vm, { navController.navigate(it) }) { navController.popBackStack() }
                    }
                    composable("rides") {
                        com.motoveyn.app.ui.screens.RideHistoryScreen(vm) { navController.popBackStack() }
                    }
                    composable("alerts") {
                        com.motoveyn.app.ui.screens.AlertSettingsScreen(vm) { navController.popBackStack() }
                    }
                    composable("garage") {
                        GarageScreen(vm = vm, onNavigate = { navController.navigate(it) })
                    }
                    composable("vault") {
                        DocumentVaultScreen(
                            vm = vm,
                            onNavigate = { navController.navigate(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("repairs") {
                        RepairChecklistScreen(vm = vm, onBack = { navController.popBackStack() })
                    }
                    composable(
                        route = "service_log",
                        enterTransition = { slideInVertically(tween(260, easing = EaseOutSnappy)) { it / 3 } + fadeIn(tween(220)) }
                    ) {
                        ServiceLogScreen(vm, onEdit = { navController.navigate("service_edit/$it") }, onBack = { navController.popBackStack() })
                    }
                    composable("service_new/{type}") { entry ->
                        ServiceLogScreen(vm, initialType = entry.arguments?.getString("type"),
                            onEdit = { navController.navigate("service_edit/$it") }, onBack = { navController.popBackStack() })
                    }
                    composable("service_edit/{id}") { entry ->
                        ServiceLogScreen(vm, editId = entry.arguments?.getString("id"), onBack = { navController.popBackStack() })
                    }
                    composable("settings") {
                        SettingsScreen(vm = vm, onNavigate = { navController.navigate(it) })
                    }
                    composable("onboarding") {
                        OnboardingScreen(
                            vm = vm,
                            onNavigate = { navController.navigate(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("backup") {
                        BackupPrivacyScreen(vm = vm, onBack = { navController.popBackStack() })
                    }
                    composable("diagnostics") {
                        DiagnosticsScreen(vm = vm, onBack = { navController.popBackStack() })
                    }
                    composable("emergency") {
                        WarningsEmergencyScreen(
                            vm = vm,
                            onNavigate = { navController.navigate(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }

        // Floating feedback pill banner
        AnimatedVisibility(
            visible = banner != null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220, easing = EaseOutSnappy)) { -it },
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp, start = 20.dp, end = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colors.inkPrimary
            ) {
                Text(
                    text = banner.orEmpty(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onInkPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        // Animated Motoveyn Cold-Start Splash Overlay
        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(tween(280, easing = EaseOutSnappy))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.canvas),
                contentAlignment = Alignment.Center
            ) {
                MotoveynBrandLogo(animateReveal = true, showWordmark = true, bikeWidth = 210.dp)
            }
        }
    }
}
