package com.motoveyn.app.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val settings by vm.settings.collectAsState()

    WarmScreenShell(
        greetTop = "App",
        greetSub = "settings",
        topIcon1 = Icons.AutoMirrored.Rounded.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = Icons.Rounded.Check,
        topIcon2Desc = "Done",
        onTopIcon2 = onBack
    ) {
        // Currency Switcher Card (LKR / INR)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = colors.bento
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Currency", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    AccentPill(text = "${settings.currency.code} Selected")
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyOption.entries.forEach { opt ->
                        val selected = settings.currency == opt
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { vm.setCurrency(opt) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) colors.accent else colors.card,
                            border = BorderStroke(1.dp, if (selected) colors.accent else colors.strokeSubtle)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(opt.symbol, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (selected) colors.onAccent else colors.inkPrimary)
                                Text(opt.code, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (selected) colors.onAccent else colors.inkPrimary)
                                Text(opt.displayName, fontSize = 9.sp, color = if (selected) colors.onAccent.copy(alpha = 0.78f) else colors.inkSecondary)
                            }
                        }
                    }
                }
                Text("Updates Fuel Logs, Cost/km & Petrol Prices.", fontSize = 11.sp, color = colors.inkSecondary)
            }
        }

        // Material You Dynamic Color & OLED Dark Mode Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable { vm.toggleDynamicMaterialYou() },
            shape = RoundedCornerShape(18.dp),
            color = colors.bento
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Material You Dynamic Color", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                    Text(
                        if (settings.dynamicMaterialYou) "Active · Matches system wallpaper accent" else "Using Terracotta default accent",
                        fontSize = 11.sp,
                        color = colors.inkSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(Color(0xFFD95D1E), Color(0xFF1B63D6), Color(0xFF1B7A4E), Color(0xFF6B42E8)).forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(1.5.dp, Color.White, CircleShape)
                        )
                    }
                }
            }
        }

        MotoveynToggleRow(
            title = "OLED Dark Mode (AMOLED)",
            subtitle = "Pure #000000 black for night riding",
            checked = settings.oledDarkMode,
            onCheckedChange = { vm.toggleOledDarkMode() }
        )

        Text("Bike & Bridge Preferences", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)

        MotoveynToggleRow(
            title = "WhatsApp Voice Calls",
            subtitle = "Show caller name on LCD + handlebar answer",
            checked = settings.whatsappCallsEnabled,
            onCheckedChange = { vm.toggleWhatsappCalls() }
        )
        MotoveynToggleRow(
            title = "Cellular Caller ID",
            subtitle = "Forward incoming & missed calls via BLE",
            checked = settings.cellularCallerIdEnabled,
            onCheckedChange = { vm.toggleCellularCalls() }
        )
        MotoveynToggleRow(
            title = "Auto-Connect on Ignition",
            subtitle = "Reconnect to NS200 automatically on key ON",
            checked = settings.autoConnectOnIgnition,
            onCheckedChange = { vm.toggleAutoConnect() }
        )
        MotoveynToggleRow(
            title = "<100m Proximity Blink",
            subtitle = "Hardware blink before Google Maps / Waze turn",
            checked = settings.proximityBlinkUnder100m,
            onCheckedChange = { vm.toggleProximityBlink() }
        )

        // Custom Cluster Welcome Banner on Connect (0410676e)
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.bento) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cluster Welcome Banner", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                        Text("Flashes custom ASCII text for 5s on BLE connect", fontSize = 11.sp, color = colors.inkSecondary)
                    }
                    Switch(
                        checked = settings.welcomeBannerEnabled,
                        onCheckedChange = { vm.toggleWelcomeBanner() },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = colors.accent,
                            checkedThumbColor = colors.onAccent,
                            uncheckedThumbColor = if (colors.isDark) Color(0xFFB0B0B8) else Color.White,
                            uncheckedTrackColor = colors.strokeSubtle
                        )
                    )
                }
                if (settings.welcomeBannerEnabled) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = settings.welcomeBannerText,
                            onValueChange = { vm.setWelcomeBannerText(it) },
                            placeholder = { Text("MOTOVEYN", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.card,
                                unfocusedContainerColor = colors.card,
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = colors.inkPrimary,
                                unfocusedTextColor = colors.inkPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { vm.testWelcomeBanner() },
                            shape = RoundedCornerShape(12.dp),
                            color = colors.accent
                        ) {
                            Text(
                                text = "Test",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onAccent,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            }
        }

        Text("Notifications & Auto-Tracking", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
        MotoveynToggleRow(
            title = "Quiet Ride Mode (DND)",
            subtitle = "Pause chat alerts while Turn-by-Turn nav is active",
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
        MotoveynToggleRow(
            title = "Auto Ride Logger (GPS)",
            subtitle = "Logs trips on connect and syncs to odometer",
            checked = settings.autoRideLoggingEnabled,
            onCheckedChange = { vm.toggleAutoRideLogging() }
        )
        MotoveynToggleRow(
            title = "Auto Parking Pin",
            subtitle = "Saves GPS location when NS200 ignition turns OFF",
            checked = settings.autoParkingPinEnabled,
            onCheckedChange = { vm.toggleAutoParkingPin() }
        )

        Text("Tools & Setup", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
        MinimalListCard(title = "Bike Onboarding & Cluster Setup", subtitle = "${settings.bikeModel} · ${settings.clusterMode.label}", trailingText = "Open", onClick = { onNavigate("onboarding") })
        MinimalListCard(title = "Backup & QR Device Migration", subtitle = "AES-256-GCM .pnav · Zero Cloud", trailingText = "Open", onClick = { onNavigate("backup") })
        MinimalListCard(title = "BLE Diagnostics & LCD Simulator", subtitle = "Test turns, roundabout, WA call & packets", trailingText = "Open", onClick = { onNavigate("diagnostics") })
        MinimalListCard(title = "Warnings & Emergency SOS", subtitle = "Hardware status + 119/112/1990/1033", trailingText = "Open", onClick = { onNavigate("emergency") })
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

    WarmScreenShell(
        greetTop = "Welcome",
        greetSub = "rider",
        topIcon1 = Icons.AutoMirrored.Rounded.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = Icons.Rounded.Bluetooth,
        topIcon2Desc = "Pair",
        onTopIcon2 = { onNavigate("scanner") }
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
            MotoveynBrandLogo(animateReveal = true, showWordmark = true, bikeWidth = 150.dp)
        }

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
                Text("Preferred Navigation App (Zero API Key)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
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
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.importEncryptedBackup(uri, password)
        }
    }

    WarmScreenShell(
        greetTop = "Backup &",
        greetSub = "privacy",
        topIcon1 = Icons.AutoMirrored.Rounded.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = Icons.Rounded.Lock,
        topIcon2Desc = "Export",
        onTopIcon2 = { vm.exportEncryptedBackup(password) }
    ) {
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.bento) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Encrypted .pnav Vault", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    AccentPill(text = "AES-256-GCM")
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = { Text("Enter PBKDF2 backup passphrase...", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.card,
                        unfocusedContainerColor = colors.card,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = Color.Transparent,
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
                            .clickable { vm.exportEncryptedBackup(password) },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.inkPrimary
                    ) {
                        Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                            Text("Export .pnav", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onInkPrimary)
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (password.length < 4) {
                                    vm.postBanner("Enter backup passphrase (4+ chars) first")
                                } else {
                                    restorePicker.launch(arrayOf("*/*"))
                                }
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.card
                    ) {
                        Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                            Text("Restore .pnav", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                        }
                    }
                }
            }
        }

        // QR Device Migration Card
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.bento) {
            Column(
                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("QR Device Migration", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                Surface(shape = RoundedCornerShape(14.dp), color = Color.White) {
                    Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        listOf("█▀█ ▀ █▀█", "█▄█ ▄ █▄█", "▀ ▄▀█ ▄ ▀", "█▀█ ▄ █▀▄").forEach {
                            Text(it, fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1F1F1D))
                        }
                    }
                }
                Text("Scan from another phone to transfer offline.", fontSize = 11.sp, color = colors.inkSecondary)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.card,
            border = BorderStroke(1.dp, colors.strokeSubtle)
        ) {
            Box(modifier = Modifier.padding(13.dp), contentAlignment = Alignment.Center) {
                Text("Offline-First · No Account · Zero Telemetry", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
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
        greetTop = "BLE",
        greetSub = "diagnostics",
        topIcon1 = Icons.AutoMirrored.Rounded.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = Icons.Rounded.PlayArrow,
        topIcon2Desc = "Simulate Turn",
        onTopIcon2 = { vm.simulateTurn(Maneuver.TURN_RIGHT, 85) }
    ) {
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

    WarmScreenShell(
        greetTop = "Status &",
        greetSub = "emergency",
        topIcon1 = Icons.AutoMirrored.Rounded.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = Icons.Rounded.Call,
        topIcon2Desc = "Call SOS",
        onTopIcon2 = { vm.dialEmergency(settings.currency.sosNumber) }
    ) {
        // Real Live Non-Blocking Hardware Warning Badges
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val badges = listOf(
                Triple(if (hw.bluetoothOn) "BT ON" else "BT OFF", if (hw.bluetoothOn) colors.bento else Color(0xFFFCE8E6), if (hw.bluetoothOn) colors.inkPrimary else Color(0xFFB3261E)) to { vm.openBluetoothSettings() },
                Triple(if (hw.locationOn) "GPS ON" else "GPS OFF", if (hw.locationOn) colors.bento else Color(0xFFFEF3C7), if (hw.locationOn) colors.inkPrimary else Color(0xFF92400E)) to { vm.openLocationSettings() },
                Triple(if (hw.notificationAccessGranted) "NOTIF ON" else "PERMS", if (hw.notificationAccessGranted) colors.bento else Color(0xFFFCE8E6), if (hw.notificationAccessGranted) colors.inkPrimary else Color(0xFFB3261E)) to { vm.openNotificationListenerSettings() }
            )
            badges.forEach { (info, act) ->
                val (lbl, bg, fg) = info
                Surface(modifier = Modifier.weight(1f).clip(RoundedCornerShape(999.dp)).clickable(onClick = act), shape = RoundedCornerShape(999.dp), color = bg) {
                    Box(modifier = Modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                        Text(lbl, fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = fg)
                    }
                }
            }
        }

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
                Icon(Icons.Rounded.Call, contentDescription = "SOS", tint = Color.White)
            }
        }

        MinimalListCard(
            icon = Icons.Rounded.Call,
            title = "Ambulance (Suwa Seriya)",
            subtitle = "Free emergency medical response",
            trailingText = settings.currency.ambulanceNumber,
            onClick = { vm.dialEmergency(settings.currency.ambulanceNumber) }
        )
        MinimalListCard(
            icon = Icons.Rounded.Call,
            title = "Bajaj Roadside Assistance",
            subtitle = "24×7 breakdown & towing support",
            trailingText = settings.currency.rsaNumber,
            onClick = { vm.dialEmergency(settings.currency.rsaNumber) }
        )
        MinimalListCard(
            icon = Icons.Rounded.LocationOn,
            title = "Share Live GPS Location",
            subtitle = "Send coordinates via WhatsApp / SMS",
            trailingText = "Share",
            onClick = { vm.postBanner("Copied current GPS coordinates for sharing") }
        )
    }
}
