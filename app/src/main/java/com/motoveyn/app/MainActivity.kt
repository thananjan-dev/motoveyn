package com.motoveyn.app

import android.content.Intent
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.snap
import com.motoveyn.app.ui.components.MotoveynNavigationRail
import com.motoveyn.app.ui.components.rememberReducedMotion
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.motoveyn.app.model.SharedDestinationParser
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
    private var incomingDestination by mutableStateOf<String?>(null)

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val parsed = when (intent.action) {
            Intent.ACTION_VIEW -> SharedDestinationParser.parseGeoUri(intent.dataString)
            Intent.ACTION_SEND -> if (intent.type?.startsWith("text/") == true || intent.type == null) {
                SharedDestinationParser.parseSharedText(intent.getStringExtra(Intent.EXTRA_TEXT))
            } else {
                null
            }
            else -> null
        }
        if (!parsed.isNullOrBlank()) {
            incomingDestination = parsed
        }
    }

    override fun onResume() {
        super.onResume()
        // Retry while-in-use location after the rider grants access or returns from GPS settings.
        com.motoveyn.app.ble.MotoveynBleManager.getInstance(this).refreshRideService()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
        enableEdgeToEdge()
        setContent {
            val vm: MotoveynViewModel = viewModel()
            val settings by vm.settings.collectAsState()

            LaunchedEffect(incomingDestination) {
                val dest = incomingDestination
                if (!dest.isNullOrBlank()) {
                    vm.setPendingSharedDestination(dest)
                    incomingDestination = null
                }
            }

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

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.setForegroundActive(true)
                Lifecycle.Event.ON_STOP -> vm.setForegroundActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Brief animated Motoveyn brand reveal on cold launch (420ms)
    var showSplash by remember { mutableStateOf(true) }
    val pendingSharedDest by vm.pendingSharedDestination.collectAsState()
    LaunchedEffect(Unit) {
        delay(420)
        showSplash = false
    }

    LaunchedEffect(pendingSharedDest) {
        if (!pendingSharedDest.isNullOrBlank()) {
            showSplash = false
            navController.navigate("navhub") { launchSingleTop = true }
        }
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val selectTab: (String) -> Unit = { tab ->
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
        val onShortcut: (String) -> Unit = { route ->
            navController.navigate(route) { launchSingleTop = true }
        }
        val navHostContent: @Composable (Modifier) -> Unit = { hostModifier ->
            CompositionLocalProvider(LocalTabReselection provides reselection) {
                NavHost(
                    navController = navController,
                    startDestination = "home",
                    modifier = hostModifier,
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

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
                MotoveynNavigationRail(
                    currentRoute = activeBottomTab,
                    onNavigate = { pickingRoute = true },
                    onShortcut = onShortcut,
                    onSelect = selectTab
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    navHostContent(Modifier.fillMaxSize().navigationBarsPadding())
                }
            }
        } else {
            Scaffold(
                containerColor = colors.canvas,
                bottomBar = {
                    MotoveynBottomBar(
                        currentRoute = activeBottomTab,
                        onNavigate = { pickingRoute = true },
                        onShortcut = onShortcut,
                        onSelect = selectTab
                    )
                }
            ) { innerPadding ->
                navHostContent(
                    Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                )
            }
        }

        // Floating feedback pill banner (Snackbar placement above bottom dock / edge)
        val reducedMotion = rememberReducedMotion()
        AnimatedVisibility(
            visible = banner != null,
            enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(180)) + slideInVertically(tween(220, easing = EaseOutSnappy)) { it / 2 },
            exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(160)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (useRail) 24.dp else 98.dp, start = 20.dp, end = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colors.inkPrimary,
                shadowElevation = 4.dp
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
