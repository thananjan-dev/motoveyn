package com.motoveyn.app.ui.screens

import com.motoveyn.app.ui.components.RideIcons
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.motoveyn.app.ui.components.SectionTitle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motoveyn.app.model.ClusterMode
import com.motoveyn.app.model.CurrencyOption
import com.motoveyn.app.model.Maneuver
import com.motoveyn.app.model.NavProvider
import com.motoveyn.app.ui.components.AccentPill
import com.motoveyn.app.ui.components.MinimalListCard
import com.motoveyn.app.ui.components.MotoveynBrandLogo
import com.motoveyn.app.ui.components.MotoveynToggleRow
import com.motoveyn.app.ui.components.WarmScreenShell
import com.motoveyn.app.ui.theme.LocalMotoveynColors
import com.motoveyn.app.viewmodel.MotoveynViewModel

/**
 * Screen 05: Settings, Currency Switcher (USD / LKR / INR), and Material You Dynamic Color.
 */
@Composable
fun SettingsScreen(
    vm: MotoveynViewModel,
    onNavigate: (String) -> Unit
) {
    val colors = LocalMotoveynColors.current
    val settings by vm.settings.collectAsState()
    val hw by vm.hardware.collectAsState()
    var pendingLocationToggle by remember { mutableStateOf<String?>(null) }
    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        vm.refreshLiveDeviceState()
        val fineGranted = results[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
        val anyGranted = fineGranted || results[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted) vm.bleManager.refreshRideService()
        val target = pendingLocationToggle
        pendingLocationToggle = null
        when {
            target == "ride" && fineGranted -> {
                if (!vm.settings.value.autoRideLoggingEnabled) vm.toggleAutoRideLogging()
            }
            target == "pin" && anyGranted -> {
                if (!vm.settings.value.autoParkingPinEnabled) vm.toggleAutoParkingPin()
            }
            target == "ride" && !fineGranted -> {
                vm.postBanner("Allow precise location to record rides automatically")
            }
            target == "pin" && !anyGranted -> {
                vm.postBanner("Allow location access to save parking location")
            }
        }
    }

    WarmScreenShell(
        title = "Settings", root = true
    ) {
        SectionTitle("Bike & riding")
        MinimalListCard(RideIcons.Garage, title = "Bike details",
            subtitle = "${settings.bikeModel} · ${"%,d".format(settings.odometerKm)} km", onClick = { onNavigate("bike_setup") })
        MinimalListCard(RideIcons.Navigation, title = "Cluster & navigation",
            subtitle = "${settings.clusterMode.label} · ${settings.navProvider.label}", onClick = { onNavigate("onboarding") })
        MinimalListCard(RideIcons.Notifications, title = "Calls & messages",
            subtitle = "", onClick = { onNavigate("alerts") })
        MotoveynToggleRow(
            title = "Connect on ignition",
            subtitle = "",
            checked = settings.autoConnectOnIgnition,
            onCheckedChange = { vm.toggleAutoConnect() }
        )
        MotoveynToggleRow(
            title = "Record rides automatically",
            subtitle = if (settings.autoRideLoggingEnabled && !hw.locationPermissionGranted) {
                "Precise location permission needed"
            } else "",
            checked = settings.autoRideLoggingEnabled && hw.locationPermissionGranted,
            onCheckedChange = { enabled ->
                if (enabled && !vm.hasFineLocationPermission()) {
                    pendingLocationToggle = "ride"
                    locationPermLauncher.launch(
                        arrayOf(
                            android.Manifest.permission.ACCESS_FINE_LOCATION,
                            android.Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                } else if (enabled != settings.autoRideLoggingEnabled) {
                    vm.toggleAutoRideLogging()
                }
            }
        )
        MotoveynToggleRow(
            title = "Save parking location",
            subtitle = if (settings.autoParkingPinEnabled && !hw.locationPermissionGranted) {
                "Location permission needed"
            } else "",
            checked = settings.autoParkingPinEnabled && hw.locationPermissionGranted,
            onCheckedChange = { enabled ->
                if (enabled && !vm.hasAnyLocationPermission()) {
                    pendingLocationToggle = "pin"
                    locationPermLauncher.launch(
                        arrayOf(
                            android.Manifest.permission.ACCESS_FINE_LOCATION,
                            android.Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                } else if (enabled != settings.autoParkingPinEnabled) {
                    vm.toggleAutoParkingPin()
                }
            }
        )

        SectionTitle("Appearance & region")
        // Material You Dynamic Color & OLED Dark Mode
        MotoveynToggleRow(
            title = "Dynamic color",
            subtitle = "",
            checked = settings.dynamicMaterialYou,
            onCheckedChange = { vm.toggleDynamicMaterialYou() }
        )

        MotoveynToggleRow(
            title = "OLED Dark Mode",
            subtitle = "",
            checked = settings.oledDarkMode,
            onCheckedChange = { vm.toggleOledDarkMode() }
        )

        // Currency Switcher Card (LKR / INR)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = colors.bento
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Currency", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)

                Row(modifier = Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyOption.entries.forEach { opt ->
                        val selected = settings.currency == opt
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .selectable(selected, role = Role.RadioButton) { vm.setCurrency(opt) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) colors.accent else colors.card,
                            border = BorderStroke(1.dp, if (selected) colors.accent else colors.controlStroke)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(opt.symbol, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (selected) colors.onAccent else colors.inkPrimary)
                                Text(opt.code, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (selected) colors.onAccent else colors.inkPrimary)
                                Text(opt.displayName, fontSize = 11.sp, color = if (selected) colors.onAccent else colors.inkSecondary)
                            }
                        }
                    }
                }
            }
        }

        SectionTitle("Data & support")
        MinimalListCard(RideIcons.Shield, title = "Backup & restore", subtitle = "Encrypted offline backups",
            onClick = { onNavigate("backup") })
        MinimalListCard(RideIcons.MonitorHeart, title = "Bluetooth diagnostics", subtitle = "Test turns, calls and export logs",
            onClick = { onNavigate("diagnostics") })
        MinimalListCard(RideIcons.Phone, title = "Status & SOS", subtitle = "Permissions and emergency contacts",
            onClick = { onNavigate("emergency") })
    }
}

@Composable
fun AlertSettingsScreen(vm: MotoveynViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val requiredPhonePermissions = arrayOf(
        android.Manifest.permission.READ_PHONE_STATE,
        android.Manifest.permission.READ_CALL_LOG,
        android.Manifest.permission.ANSWER_PHONE_CALLS
    )
    val requestedPhonePermissions = requiredPhonePermissions + android.Manifest.permission.READ_CONTACTS
    fun hasPerm(p: String) = context.checkSelfPermission(p) == android.content.pm.PackageManager.PERMISSION_GRANTED
    fun hasCorePhoneAccess() = requiredPhonePermissions.all(::hasPerm)
    var corePhoneAccess by remember { mutableStateOf(hasCorePhoneAccess()) }
    var contactsAccess by remember { mutableStateOf(hasPerm(android.Manifest.permission.READ_CONTACTS)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        corePhoneAccess = hasCorePhoneAccess()
        contactsAccess = hasPerm(android.Manifest.permission.READ_CONTACTS)
        onPauseOrDispose { }
    }
    val requestPhone = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val coreOk = hasCorePhoneAccess()
        val contactsOk = hasPerm(android.Manifest.permission.READ_CONTACTS)
        corePhoneAccess = coreOk
        contactsAccess = contactsOk
        if (coreOk && !vm.settings.value.cellularCallerIdEnabled) vm.toggleCellularCalls()
        if (!coreOk) {
            vm.postBanner("Allow Phone and Call Log permissions for caller ID and handlebar controls")
        } else if (!contactsOk) {
            vm.postBanner("Phone numbers enabled. Allow Contacts to show saved caller names.")
        }
    }

    WarmScreenShell(
        title = "Calls & messages",
        topIcon1 = RideIcons.ArrowBack, topIcon1Desc = "Back", onTopIcon1 = onBack,
        topIcon2 = RideIcons.Check, topIcon2Desc = "Done", onTopIcon2 = onBack
    ) {
        SectionTitle("Calls")
        MotoveynToggleRow(
            title = "WhatsApp voice calls",
            subtitle = "Show the caller and answer from the handlebar",
            checked = settings.whatsappCallsEnabled,
            onCheckedChange = { vm.toggleWhatsappCalls() }
        )
        MotoveynToggleRow(
            title = "Cellular caller ID",
            subtitle = when {
                !corePhoneAccess -> "Requires Phone, Call Log & Answer Calls permissions"
                !contactsAccess -> "Showing numbers only. Allow Contacts for names."
                else -> "Forward caller names & missed calls via BLE"
            },
            checked = settings.cellularCallerIdEnabled && corePhoneAccess,
            onCheckedChange = { enabled ->
                if (enabled && (!hasCorePhoneAccess() || !contactsAccess)) {
                    requestPhone.launch(requestedPhonePermissions)
                } else if (enabled != settings.cellularCallerIdEnabled) {
                    vm.toggleCellularCalls()
                }
            }
        )
        SectionTitle("Message alerts")
        MotoveynToggleRow(
            title = "Quiet Ride Mode (DND)",
            subtitle = "Pause chat alerts during navigation",
            checked = settings.quietRideMode,
            onCheckedChange = { vm.toggleQuietRideMode() }
        )
        MotoveynToggleRow(
            title = "WhatsApp Message Alerts",
            subtitle = "Show sender name on LCD for 5 seconds",
            checked = settings.whatsappAlertsEnabled,
            onCheckedChange = { vm.toggleWhatsappAlerts() }
        )
        MotoveynToggleRow(
            title = "SMS Alerts",
            subtitle = "Forward incoming SMS sender to cluster LCD",
            checked = settings.smsAlertsEnabled,
            onCheckedChange = { vm.toggleSmsAlerts() }
        )
        MotoveynToggleRow(
            title = "Telegram Alerts",
            subtitle = "Show Telegram message sender on LCD",
            checked = settings.telegramAlertsEnabled,
            onCheckedChange = { vm.toggleTelegramAlerts() }
        )
    }
}

/**
 * Screen 07: Onboarding & NS200 Bike Setup Wizard.
 */
@Composable
fun OnboardingScreen(
    vm: MotoveynViewModel,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val settings by vm.settings.collectAsState()
    val hw by vm.hardware.collectAsState()
    var pendingLocationToggle by remember { mutableStateOf<String?>(null) }
    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        vm.refreshLiveDeviceState()
        val fineGranted = results[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
        val anyGranted = fineGranted || results[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted) vm.bleManager.refreshRideService()
        val target = pendingLocationToggle
        pendingLocationToggle = null
        when {
            target == "ride" && fineGranted -> {
                if (!vm.settings.value.autoRideLoggingEnabled) vm.toggleAutoRideLogging()
            }
            target == "pin" && anyGranted -> {
                if (!vm.settings.value.autoParkingPinEnabled) vm.toggleAutoParkingPin()
            }
            target == "ride" && !fineGranted -> {
                vm.postBanner("Allow precise location to record rides automatically")
            }
            target == "pin" && !anyGranted -> {
                vm.postBanner("Allow location access to save parking location")
            }
        }
    }

    WarmScreenShell(
        title = "Cluster & navigation",
        topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = RideIcons.Bluetooth,
        topIcon2Desc = "Pair",
        onTopIcon2 = { onNavigate("scanner") }
    ) {
        MotoveynToggleRow(
            title = "Turn reminder",
            subtitle = "Blink within 100 m of a turn on supported clusters",
            checked = settings.proximityBlinkUnder100m,
            onCheckedChange = { vm.toggleProximityBlink() }
        )

        MinimalListCard(RideIcons.Navigation, title = "Saved destinations",
            subtitle = "Set Home and Work", onClick = { onNavigate("navhub") })
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.bento) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Motorcycle Model", fontSize = 11.sp, color = colors.inkSecondary)
                Text(settings.bikeModel, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                Text("199.5cc · 12L Tank · OTC Engineering BLE", fontSize = 11.sp, color = colors.inkSecondary)
            }
        }

        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.bento) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Instrument Cluster Display", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClusterMode.entries.forEach { mode ->
                        val active = settings.clusterMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { vm.setClusterMode(mode) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) colors.inkPrimary else colors.card
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(mode.label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (active) colors.onInkPrimary else colors.inkPrimary)
                                Text(mode.subtitle, fontSize = 9.sp, color = if (active) colors.onInkPrimary.copy(alpha = 0.75f) else colors.inkSecondary)
                            }
                        }
                    }
                }
                Text("TFT-only Wi-Fi screens auto-hidden in LCD mode.", fontSize = 10.sp, color = colors.inkSecondary)
            }
        }

        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.bento) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Preferred Navigation App", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NavProvider.entries.forEach { prov ->
                        val active = settings.navProvider == prov
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { vm.setNavProvider(prov) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) colors.inkPrimary else colors.card
                        ) {
                            Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text(prov.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (active) colors.onInkPrimary else colors.inkPrimary)
                            }
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { onNavigate("scanner") },
            shape = RoundedCornerShape(16.dp),
            color = colors.inkPrimary
        ) {
            Box(modifier = Modifier.padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                Text("Scan & Pair Pulsar NS200 →", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onInkPrimary)
            }
        }
    }
}

/**
 * Screen 11: Backup, Restore & QR Migration (AES-256-GCM + PBKDF2).
 */
@Composable
fun BackupPrivacyScreen(
    vm: MotoveynViewModel,
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    var password by remember { mutableStateOf("") }
    val busy by vm.backupBusy.collectAsState()
    var pending by remember { mutableStateOf<android.net.Uri?>(null) }
    pending?.let { file ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Restore this backup?") },
            text = { Text("This replaces your current records, settings and vault. Save a backup first if you want to keep them.") },
            confirmButton = { TextButton(onClick = {
                pending = null
                vm.importEncryptedBackup(file, password)
            }) { Text("Restore") } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } }
        )
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pending = uri
        }
    }

    WarmScreenShell(
        title = "Backup & restore",
        topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = RideIcons.Lock,
        topIcon2Desc = "Export",
        onTopIcon2 = { vm.exportEncryptedBackup(password) }
    ) {
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            Icon(RideIcons.Shield, null, tint = colors.accent, modifier = Modifier.size(52.dp))
        }
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.bento) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Encrypted .pnav Vault", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    AccentPill(text = "AES-256-GCM")
                }
                OutlinedTextField(
                    value = password,
                    enabled = !busy,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Password
                    ),
                    onValueChange = { password = it },
                    placeholder = { Text("Passphrase (4+ characters)", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.card,
                        unfocusedContainerColor = colors.card,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.strokeSubtle,
                        focusedTextColor = colors.inkPrimary,
                        unfocusedTextColor = colors.inkPrimary,
                        focusedPlaceholderColor = colors.inkSecondary,
                        unfocusedPlaceholderColor = colors.inkSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !busy) { vm.exportEncryptedBackup(password) },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.accent
                    ) {
                        Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            Text("Export .pnav", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onAccent)
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !busy) {
                                if (password.length < 4) {
                                    vm.postBanner("Enter backup passphrase (4+ chars) first")
                                } else {
                                    restorePicker.launch(arrayOf("*/*"))
                                }
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.strokeSubtle)
                    ) {
                        Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            Text("Restore .pnav", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.card,
            border = BorderStroke(1.dp, colors.strokeSubtle)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (busy) "Processing backup…" else "What’s included", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                Text(
                    "Records, settings, maintenance, diagnostics and vault files are encrypted together. Keep the passphrase safe. Android permissions and Bluetooth pairing may need to be set up again.",
                    fontSize = 11.sp,
                    color = colors.inkSecondary
                )
            }
        }
    }
}

/**
 * Screen 12: BLE Diagnostics, NS200 LCD Simulator & PII-Redacted Packet Inspector.
 */
@Composable
fun DiagnosticsScreen(
    vm: MotoveynViewModel,
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val logs by vm.packetLogs.collectAsState()

    WarmScreenShell(
        title = "Diagnostics",
        topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = RideIcons.PlayArrow,
        topIcon2Desc = "Simulate Turn",
        onTopIcon2 = { vm.simulateTurn(Maneuver.TURN_RIGHT, 85) }
    ) {
        val link by vm.bleLinkState.collectAsState()
        val bike by vm.connectedDeviceName.collectAsState()
        MinimalListCard(RideIcons.Bluetooth, title = bike.ifBlank { "Pulsar NS200" },
            subtitle = "Bluetooth connection", trailingText = link.name.lowercase().replaceFirstChar { it.uppercase() })
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.bento) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("NS200 LCD Simulator", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    AccentPill(text = "OTC BLE")
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "Left" to { vm.simulateTurn(Maneuver.TURN_LEFT, 220) },
                        "Right" to { vm.simulateTurn(Maneuver.TURN_RIGHT, 180) },
                        "U-Turn" to { vm.simulateTurn(Maneuver.U_TURN_RIGHT, 120) }
                    ).forEach { (lbl, act) ->
                        Surface(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = act),
                            shape = RoundedCornerShape(12.dp),
                            color = colors.card
                        ) {
                            Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { vm.simulateTurn(Maneuver.ROUNDABOUT_RIGHT, 140, exit = 2) },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.card
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text("Exit 2", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { vm.simulateTurn(Maneuver.TURN_RIGHT, 65) },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.accent
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text("<100m Blink", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.onAccent)
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { vm.simulateWhatsAppCall() },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.inkPrimary
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text("WA Call", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.onInkPrimary)
                        }
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { vm.stopNavigation() },
                    shape = RoundedCornerShape(12.dp),
                    color = colors.card
                ) {
                    Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text("Stop Nav / Clear LCD", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
                    }
                }
            }
        }

        // Protocol Packet Inspector Console
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.lcdBg
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("PROTOCOL INSPECTOR", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                    Text("PII REDACTED", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFFA6A6A0))
                }
                logs.take(12).forEach { log ->
                    Text(
                        text = "${log.direction} ${log.opcode}  ${log.summary}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = if (log.isAccent) colors.accent else Color(0xFFEAEAE6)
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { vm.exportDebugLog() },
            shape = RoundedCornerShape(16.dp),
            color = colors.bento
        ) {
            Box(modifier = Modifier.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                Text("Export & Share Redacted Debug Log", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
            }
        }
    }
}

/**
 * Screen 15: Non-Blocking Warnings & Emergency SOS / Roadside Quick-Dial.
 */
@Composable
fun WarningsEmergencyScreen(
    vm: MotoveynViewModel,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val settings by vm.settings.collectAsState()
    val hw by vm.hardware.collectAsState()
    var pendingShareAfterGrant by remember { mutableStateOf(false) }
    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        vm.refreshLiveDeviceState()
        val fineGranted = results[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
        val anyGranted = fineGranted || results[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted) vm.bleManager.refreshRideService()
        val shouldShare = pendingShareAfterGrant
        pendingShareAfterGrant = false
        if (shouldShare && anyGranted) {
            vm.shareLiveLocation()
        } else if (!anyGranted) {
            vm.postBanner("Allow Location access to share GPS coordinates")
        }
    }

    WarmScreenShell(
        title = "Status & SOS",
        topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = RideIcons.Phone,
        topIcon2Desc = "Call SOS",
        onTopIcon2 = { vm.dialEmergency(settings.currency.sosNumber) }
    ) {
        SectionTitle("Phone status")
        MinimalListCard(RideIcons.Bluetooth, title = "Bluetooth", subtitle = "",
            trailingText = if (hw.bluetoothOn) "On" else "Off", onClick = vm::openBluetoothSettings)
        MinimalListCard(
            RideIcons.LocationOn,
            title = "Location",
            subtitle = "",
            trailingText = when {
                !hw.locationPermissionGranted -> "Allow"
                hw.locationOn -> "On"
                else -> "Off"
            },
            onClick = {
                if (!hw.locationPermissionGranted) {
                    locationPermLauncher.launch(
                        arrayOf(
                            android.Manifest.permission.ACCESS_FINE_LOCATION,
                            android.Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                } else {
                    vm.openLocationSettings()
                }
            }
        )
        MinimalListCard(RideIcons.Notifications, title = "Notification access", subtitle = "",
            trailingText = if (hw.notificationAccessGranted) "Allowed" else "Set up", onClick = vm::openNotificationListenerSettings)
        SectionTitle("Emergency contacts")
        // Disconnected Offline-Capable Card
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.bento) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pulsar NS200 · Ready Offline", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    Text("Navigation & logs stay available offline", fontSize = 10.sp, color = colors.inkSecondary)
                }
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { onNavigate("scanner") },
                    shape = RoundedCornerShape(999.dp),
                    color = colors.inkPrimary
                ) {
                    Text("Retry", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.onInkPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
        }

        Text("Emergency & Roadside Assist", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable { vm.dialEmergency(settings.currency.sosNumber) },
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFFC62828)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Call Police / Emergency SOS", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Sri Lanka: 119 · India: 112", fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f))
                }
                Icon(RideIcons.Phone, contentDescription = "SOS", tint = Color.White)
            }
        }

        MinimalListCard(
            icon = RideIcons.Phone,
            title = "Ambulance (Suwa Seriya)",
            subtitle = "Free emergency medical response",
            trailingText = settings.currency.ambulanceNumber,
            onClick = { vm.dialEmergency(settings.currency.ambulanceNumber) }
        )
        MinimalListCard(
            icon = RideIcons.Phone,
            title = "Bajaj Roadside Assistance",
            subtitle = "24×7 breakdown & towing support",
            trailingText = settings.currency.rsaNumber,
            onClick = { vm.dialEmergency(settings.currency.rsaNumber) }
        )
        MinimalListCard(
            icon = RideIcons.LocationOn,
            title = "Share Live GPS Location",
            subtitle = "Send coordinates via WhatsApp / SMS",
            trailingText = "Share",
            onClick = {
                if (!vm.hasAnyLocationPermission()) {
                    pendingShareAfterGrant = true
                    locationPermLauncher.launch(
                        arrayOf(
                            android.Manifest.permission.ACCESS_FINE_LOCATION,
                            android.Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                } else {
                    vm.shareLiveLocation()
                }
            }
        )
    }
}
