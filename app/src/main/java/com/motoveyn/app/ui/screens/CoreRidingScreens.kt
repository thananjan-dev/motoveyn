package com.motoveyn.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TurnRight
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.motoveyn.app.ble.BleLinkState
import com.motoveyn.app.ui.components.AccentPill
import com.motoveyn.app.ui.components.BentoMetricTile
import com.motoveyn.app.ui.components.MinimalListCard
import com.motoveyn.app.ui.components.WarmScreenShell
import com.motoveyn.app.ui.theme.LocalMotoveynColors
import com.motoveyn.app.viewmodel.MotoveynViewModel

/**
 * Screen 01 (Home Cockpit) & Screen 14 (OLED Dark Mode).
 * 100% live device state — zero mock music, zero fake BLE, zero fake nav.
 */
@Composable
fun HomeScreen(
    vm: MotoveynViewModel,
    onNavigate: (String) -> Unit
) {
    val colors = LocalMotoveynColors.current
    val settings by vm.settings.collectAsState()
    val linkState by vm.bleLinkState.collectAsState()
    val connectedBike by vm.connectedDeviceName.collectAsState()
    val hw by vm.hardware.collectAsState()
    val nav by vm.liveNav.collectAsState()
    val media by vm.media.collectAsState()
    val fuelEntries by vm.fuelEntries.collectAsState()
    val parkingPin by vm.parkingPin.collectAsState()
    val liveRide by vm.liveRide.collectAsState()

    val validMpgs = fuelEntries.filter { it.mileageKmPerL > 0 }
    val avgMpg = if (validMpgs.isNotEmpty()) validMpgs.map { it.mileageKmPerL }.average() else 0.0
    val estRangeKm = if (avgMpg > 0) (avgMpg * settings.tankLiters).toInt() else 0

    val hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greetingSub = when (hourOfDay) {
        in 5..11 -> "morning"
        in 12..16 -> "afternoon"
        in 17..20 -> "evening"
        else -> "night"
    }

    WarmScreenShell(
        greetTop = "Good",
        greetSub = greetingSub,
        topIcon1 = Icons.Rounded.Settings,
        topIcon1Desc = "Settings",
        onTopIcon1 = { onNavigate("settings") },
        topIcon2 = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
        topIcon2Desc = "Toggle OLED Dark Mode",
        onTopIcon2 = { vm.toggleOledDarkMode() }
    ) {
        // Non-blocking hardware readiness chips (only shown when something needs enabling)
        if (!hw.bluetoothOn || !hw.locationOn || !hw.notificationAccessGranted) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!hw.bluetoothOn) {
                    Surface(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(999.dp)).clickable { vm.openBluetoothSettings() },
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFFCE8E6)
                    ) {
                        Box(modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp), contentAlignment = Alignment.Center) {
                            Text("Turn on Bluetooth", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB3261E), maxLines = 1)
                        }
                    }
                }
                if (!hw.locationOn) {
                    Surface(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(999.dp)).clickable { vm.openLocationSettings() },
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFFEF3C7)
                    ) {
                        Box(modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp), contentAlignment = Alignment.Center) {
                            Text("Turn on Location", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF92400E), maxLines = 1)
                        }
                    }
                }
                if (!hw.notificationAccessGranted) {
                    Surface(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(999.dp)).clickable { vm.openNotificationListenerSettings() },
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFFCE8E6)
                    ) {
                        Box(modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp), contentAlignment = Alignment.Center) {
                            Text("Allow Notifications", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB3261E), maxLines = 1)
                        }
                    }
                }
            }
        }

        // Bike Title + Real BLE Link State Pill + '+' Pair Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Pulsar NS200", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                val pillLabel = when (linkState) {
                    BleLinkState.CONNECTED -> "Connected · ${connectedBike.ifBlank { "NS200" }}"
                    BleLinkState.SCANNING -> "Scanning BLE..."
                    BleLinkState.CONNECTING -> "Connecting..."
                    BleLinkState.DISCONNECTED -> "Not Connected · Tap to Pair"
                }
                AccentPill(
                    text = pillLabel,
                    pulse = linkState == BleLinkState.CONNECTED,
                    useDark = linkState == BleLinkState.DISCONNECTED,
                    onClick = { onNavigate("scanner") }
                )
                if (liveRide.isRecording) {
                    Text(
                        text = "Recording ride · ${"%.1f".format(liveRide.distanceKm)} km · ${liveRide.currentSpeedKmh.toInt()} km/h",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(colors.bento)
                    .clickable { onNavigate("scanner") },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Scan & Pair Bike", tint = colors.inkPrimary, modifier = Modifier.size(22.dp))
            }
        }

        // Two Live Bento Tiles (Real Nav State + Real Computed Fuel Range / Phone Battery)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BentoMetricTile(
                titleLine1 = "Next",
                titleLine2 = "turn",
                valueText = if (nav.isActive) "${nav.distanceMeters}m" else "Idle",
                subtitle = if (nav.isActive) nav.streetName.ifBlank { nav.maneuver.label } else "Start ${settings.navProvider.label}",
                ringProgress = if (nav.isActive) (if (nav.distanceMeters < 100) 0.92f else 0.65f) else 0.08f,
                useAccentRing = nav.isActive,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate("navhub") }
            )
            BentoMetricTile(
                titleLine1 = "Fuel",
                titleLine2 = "range",
                valueText = if (estRangeKm > 0) "${estRangeKm}km" else "-- km",
                subtitle = if (avgMpg > 0) "${"%.1f".format(avgMpg)} km/L · ${hw.phoneBatteryPct}% bat" else "Log fuel · ${hw.phoneBatteryPct}% bat",
                ringProgress = if (estRangeKm > 0) (estRangeKm / 480f).coerceIn(0.15f, 1f) else (hw.phoneBatteryPct / 100f),
                useAccentRing = false,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate("fuel") }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Cluster & Riding", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
            Text(
                text = "Diagnostics",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = colors.accent,
                modifier = Modifier.clickable { onNavigate("diagnostics") }
            )
        }

        MinimalListCard(
            icon = Icons.Rounded.TurnRight,
            title = "${settings.navProvider.label} Turn-by-Turn",
            subtitle = when {
                !hw.notificationAccessGranted -> "Allow Notification Access to mirror turns"
                nav.isActive -> "${nav.maneuver.label} in ${nav.distanceMeters}m"
                else -> "Ready · Start a route in ${settings.navProvider.label}"
            },
            trailingIcon = Icons.Rounded.MoreVert,
            onClick = {
                if (!hw.notificationAccessGranted) vm.openNotificationListenerSettings()
                else onNavigate("navhub")
            }
        )

        MinimalListCard(
            icon = Icons.Rounded.Call,
            title = "WhatsApp & Cellular Calls",
            subtitle = when {
                !hw.notificationAccessGranted -> "Allow Notification Access for WhatsApp calls"
                settings.whatsappCallsEnabled -> "Mirrors caller ID & handlebar answer"
                else -> "WhatsApp calls paused in Settings"
            },
            trailingIcon = Icons.Rounded.MoreVert,
            onClick = { onNavigate("call") }
        )

        // Auto Parking Pin ("Find My NS200") Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.bento
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(colors.card),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = if (parkingPin != null) colors.accent else colors.inkPrimary, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Find My NS200", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                    val pin = parkingPin
                    Text(
                        text = if (pin != null) {
                            val t = SimpleDateFormat("dd MMM · HH:mm", Locale.US).format(Date(pin.timestampMs))
                            "Parked $t · ${pin.label.ifBlank { "GPS saved" }}"
                        } else {
                            "Auto-pins GPS on ignition OFF"
                        },
                        fontSize = 11.sp,
                        color = colors.inkSecondary
                    )
                }
                if (parkingPin != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { vm.openWalkBackToBike() },
                            shape = RoundedCornerShape(999.dp),
                            color = colors.accent
                        ) {
                            Text(
                                text = "Walk Back",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onAccent,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { vm.clearParkingPin() },
                            shape = RoundedCornerShape(999.dp),
                            color = colors.card,
                            border = BorderStroke(1.dp, colors.strokeSubtle)
                        ) {
                            Text(
                                text = "Clear",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { vm.pinBikeNow() },
                        shape = RoundedCornerShape(999.dp),
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.strokeSubtle)
                    ) {
                        Text(
                            text = "Pin Now",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.inkPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // REAL Media Control Card (Reads actual MediaSessionManager; shows idle state when nothing is playing!)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable {
                    if (!hw.notificationAccessGranted) vm.openNotificationListenerSettings()
                    else vm.refreshLiveDeviceState()
                },
            shape = RoundedCornerShape(20.dp),
            color = colors.bento
        ) {
            if (!media.hasActiveSession) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(colors.card),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("No media playing", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                        Text(
                            if (hw.notificationAccessGranted) "Play music in Spotify or YouTube Music"
                            else "Grant Notification Access to control music",
                            fontSize = 11.sp,
                            color = colors.inkSecondary
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(media.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary, maxLines = 1)
                            Text("${media.artist} · ${media.sourceApp}", fontSize = 11.sp, color = colors.inkSecondary, maxLines = 1)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape).background(if (colors.isDark) colors.card else Color.White).clickable { vm.skipPrevTrack() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                modifier = Modifier.size(38.dp).clip(CircleShape).background(colors.accent).clickable { vm.togglePlayPause() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape).background(if (colors.isDark) colors.card else Color.White).clickable { vm.skipNextTrack() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)).background(colors.ringTrack)) {
                        Box(modifier = Modifier.fillMaxWidth(media.progress).height(4.dp).clip(RoundedCornerShape(999.dp)).background(colors.accent))
                    }
                }
            }
        }
    }
}

/**
 * Screen 02: Real WhatsApp & Cellular Call Bridge (Idle when no real call is active).
 */
@Composable
fun CallBridgeScreen(
    vm: MotoveynViewModel,
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val call by vm.liveCall.collectAsState()
    val hw by vm.hardware.collectAsState()

    WarmScreenShell(
        greetTop = if (call.hasCall) (if (call.isActive) "Active" else "Incoming") else "Call",
        greetSub = if (call.hasCall) "call" else "bridge",
        topIcon1 = Icons.AutoMirrored.Rounded.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = Icons.Rounded.Call,
        topIcon2Desc = "Send Test Call",
        onTopIcon2 = { vm.simulateWhatsAppCall() }
    ) {
        if (!hw.notificationAccessGranted) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { vm.openNotificationListenerSettings() },
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFFCE8E6)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Notification Access Required", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB3261E))
                    Text("Tap here to enable Motoveyn so WhatsApp calls can mirror caller ID & handlebar controls to your NS200 LCD.", fontSize = 11.sp, color = Color(0xFF7A1C16))
                }
            }
        }

        // Live NS200 Segmented LCD Preview Card
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.bento) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("NS200 LCD Cluster Status", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.inkSecondary)
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = colors.lcdBg) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = when {
                                    call.isActive -> "ACTIVE CALL"
                                    call.isRinging -> "INCOMING CALL"
                                    else -> "LISTENING"
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent
                            )
                            Text(
                                text = if (call.hasCall) call.lcdDisplayName else "NO ACTIVE CALL",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Text("BLE 0x0210", fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = Color(0xFFA6A6A0))
                    }
                }
            }
        }

        if (call.hasCall) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { vm.answerCall() },
                shape = RoundedCornerShape(18.dp),
                color = colors.inkPrimary
            ) {
                Box(modifier = Modifier.padding(vertical = 17.dp), contentAlignment = Alignment.Center) {
                    Text(if (call.isActive) "Call Active" else "Answer Call", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onInkPrimary)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { vm.declineCall() },
                    shape = RoundedCornerShape(16.dp),
                    color = colors.accent
                ) {
                    Box(modifier = Modifier.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        Text("Decline", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onAccent)
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable {
                        vm.declineCall()
                        vm.postBanner("Call declined")
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = colors.bento
                ) {
                    Box(modifier = Modifier.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        Text("Dismiss", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                    }
                }
            }
        } else {
            MinimalListCard(
                iconText = "WA",
                title = "WhatsApp Voice & Video Calls",
                subtitle = "Automatically sends caller name to NS200 LCD when ringing",
                trailingText = if (hw.notificationAccessGranted) "Ready" else "Setup",
                onClick = { if (!hw.notificationAccessGranted) vm.openNotificationListenerSettings() }
            )
        }

        MinimalListCard(
            iconText = "M",
            title = "Handlebar Switchgear",
            subtitle = "Short M: Answer · Long M: Decline",
            trailingText = "BLE"
        )
    }
}

/**
 * Screen 08: Navigation Hub & Search (Real Google Maps / Waze Intents + Persisted Recents).
 */
@Composable
fun NavigationHubScreen(
    vm: MotoveynViewModel,
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val nav by vm.liveNav.collectAsState()
    val isTbtActive by vm.isTbtActive.collectAsState()
    val recents by vm.recentDestinations.collectAsState()
    var searchQuery by remember { mutableStateOf("") }

    WarmScreenShell(
        greetTop = "Navigate",
        greetSub = "anywhere",
        topIcon1 = Icons.AutoMirrored.Rounded.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = Icons.Rounded.TurnRight,
        topIcon2Desc = "Launch Navigation",
        onTopIcon2 = { if (searchQuery.isNotBlank()) vm.launchExternalNavigation(searchQuery) }
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Where are you riding?", fontSize = 13.sp, color = colors.inkSecondary) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.inkSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.bento,
                unfocusedContainerColor = colors.bento,
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = colors.inkPrimary,
                unfocusedTextColor = colors.inkPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        if (searchQuery.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { vm.launchExternalNavigation(searchQuery) },
                shape = RoundedCornerShape(16.dp),
                color = colors.accent
            ) {
                Box(modifier = Modifier.padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                    Text("Start Navigation", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onAccent)
                }
            }
        }

        if (nav.isActive || isTbtActive) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.bento) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (nav.isActive) "Active: ${nav.maneuver.label} in ${nav.distanceMeters}m" else "Cluster Nav Active",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        if (nav.streetName.isNotBlank()) {
                            Text(nav.streetName, fontSize = 12.sp, color = colors.inkSecondary)
                        }
                    }
                    Surface(
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { vm.stopNavigation() },
                        shape = RoundedCornerShape(999.dp),
                        color = colors.accent
                    ) {
                        Text(
                            text = "Stop Nav",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Text("Quick Shortcuts", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Home" to "Home", "Work" to "Work", "Petrol" to "petrol station near me").forEach { (lbl, q) ->
                Surface(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { vm.launchExternalNavigation(q) },
                    shape = RoundedCornerShape(14.dp),
                    color = colors.bento
                ) {
                    Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                        Text(lbl, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Nearest Hospital" to "hospital near me", "Bajaj Service" to "Bajaj service center near me").forEach { (lbl, q) ->
                Surface(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { vm.launchExternalNavigation(q) },
                    shape = RoundedCornerShape(14.dp),
                    color = colors.bento
                ) {
                    Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                        Text(lbl, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                    }
                }
            }
        }

        Text("Recent Destinations", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
        if (recents.isEmpty()) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = colors.bento) {
                Text("No recent searches yet. Type a destination or tap a shortcut above.", fontSize = 12.sp, color = colors.inkSecondary, modifier = Modifier.padding(14.dp))
            }
        } else {
            recents.forEach { dest ->
                MinimalListCard(
                    title = dest.name,
                    subtitle = dest.subtitle,
                    trailingIcon = if (dest.isFavorite) Icons.Rounded.Star else Icons.Rounded.TurnRight,
                    onClick = { vm.launchExternalNavigation(dest.name) }
                )
            }
        }
    }
}

/**
 * Screen 13: Real BLE Device Scanner with Runtime Android 12+ Permission Launcher.
 */
@Composable
fun BleScannerScreen(
    vm: MotoveynViewModel,
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val bikes by vm.discoveredBikes.collectAsState()
    val linkState by vm.bleLinkState.collectAsState()
    val connectedName by vm.connectedDeviceName.collectAsState()
    val connectedAddress by vm.connectedDeviceAddress.collectAsState()
    val otcReady by vm.otcReady.collectAsState()
    val mtu by vm.negotiatedMtu.collectAsState()
    val hw by vm.hardware.collectAsState()
    val settings by vm.settings.collectAsState()

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.any { it }
        if (granted) {
            vm.bleManager.startScan()
        } else {
            vm.postBanner("Bluetooth & Location permissions are needed to scan BLE")
        }
    }

    fun requestAndScan() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permLauncher.launch(perms)
    }

    WarmScreenShell(
        greetTop = "Scan &",
        greetSub = "pair bike",
        topIcon1 = Icons.Rounded.Refresh,
        topIcon1Desc = "Scan BLE",
        onTopIcon1 = { requestAndScan() },
        topIcon2 = Icons.AutoMirrored.Rounded.ArrowBack,
        topIcon2Desc = "Back",
        onTopIcon2 = onBack
    ) {
        if (!hw.bluetoothOn) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { vm.openBluetoothSettings() },
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFFCE8E6)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Bluetooth is OFF", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB3261E))
                    Text("Tap here to turn on Bluetooth before scanning.", fontSize = 11.sp, color = Color(0xFF7A1C16))
                }
            }
        }

        if (linkState == BleLinkState.CONNECTED) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = colors.accent
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Connected · ${connectedName.ifBlank { "Pulsar NS200" }}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onAccent
                        )
                        Text(
                            text = if (otcReady) "OTC Cluster Ready · MTU $mtu · Bat ${hw.phoneBatteryPct}%" else "Discovering OTC cluster service...",
                            fontSize = 11.sp,
                            color = colors.onAccent.copy(alpha = 0.88f)
                        )
                    }
                    Surface(
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { onBack() },
                        shape = RoundedCornerShape(999.dp),
                        color = colors.onAccent
                    ) {
                        Text(
                            text = "Done",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.bento) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Nearby BLE Devices", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                    Text("Turn NS200 ignition ON and tap Scan", fontSize = 11.sp, color = colors.inkSecondary)
                }
                val statusBadge = when {
                    linkState == BleLinkState.CONNECTED && otcReady -> "Ready"
                    linkState == BleLinkState.CONNECTED -> "Linking"
                    linkState == BleLinkState.CONNECTING -> "Connecting"
                    linkState == BleLinkState.SCANNING -> "Scanning"
                    else -> "Offline"
                }
                AccentPill(
                    text = statusBadge,
                    pulse = linkState == BleLinkState.SCANNING || linkState == BleLinkState.CONNECTED
                )
            }
        }

        Text("Found Devices (${bikes.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)

        if (bikes.isEmpty()) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.bento) {
                Text(
                    if (linkState == BleLinkState.SCANNING) "Scanning for nearby Bluetooth devices..."
                    else "Turn your NS200 ignition ON, then tap Scan for Bike.",
                    fontSize = 12.sp,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            bikes.forEach { bike ->
                val isThisConnected = linkState == BleLinkState.CONNECTED && bike.address == connectedAddress
                val isThisConnecting = linkState == BleLinkState.CONNECTING && bike.address == connectedAddress
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            if (isThisConnected) {
                                vm.postBanner("Already connected to ${bike.name}")
                            } else if (!isThisConnecting) {
                                vm.bleManager.connectToBike(bike)
                                vm.postBanner("Connecting to ${bike.name}...")
                            }
                        },
                    shape = RoundedCornerShape(18.dp),
                    color = colors.card,
                    border = BorderStroke(1.dp, if (isThisConnected) colors.accent else colors.strokeSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val bars = when {
                            bike.rssi > -60 -> 4
                            bike.rssi > -72 -> 3
                            bike.rssi > -85 -> 2
                            else -> 1
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                            for (i in 1..4) {
                                Box(
                                    modifier = Modifier.width(4.dp).height((4 + i * 4).dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(if (i <= bars) colors.accent else colors.bento)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bike.name, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                            Text("${bike.clusterHint} · ${bike.rssi} dBm · ${bike.address}", fontSize = 10.sp, color = colors.inkSecondary)
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isThisConnected) colors.accent else colors.inkPrimary
                        ) {
                            Text(
                                text = when {
                                    isThisConnected -> "Connected"
                                    isThisConnecting -> "Connecting..."
                                    else -> "Connect"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isThisConnected) colors.onAccent else colors.onInkPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = colors.bento) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Reconnect on Ignition", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                    Text("Connects automatically on key ON", fontSize = 10.sp, color = colors.inkSecondary)
                }
                Switch(
                    checked = settings.autoConnectOnIgnition,
                    onCheckedChange = { vm.toggleAutoConnect() },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = colors.accent,
                        checkedThumbColor = colors.onAccent,
                        uncheckedThumbColor = if (colors.isDark) Color(0xFFB0B0B8) else Color.White,
                        uncheckedTrackColor = colors.strokeSubtle
                    )
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { requestAndScan() },
                shape = RoundedCornerShape(16.dp),
                color = colors.accent
            ) {
                Box(modifier = Modifier.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                    Text(if (linkState == BleLinkState.SCANNING) "Scan Again" else "Scan for Bike", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onAccent)
                }
            }
            if (linkState == BleLinkState.CONNECTED || linkState == BleLinkState.SCANNING) {
                Surface(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { vm.bleManager.disconnect() },
                    shape = RoundedCornerShape(16.dp),
                    color = colors.bento
                ) {
                    Box(modifier = Modifier.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        Text(if (linkState == BleLinkState.SCANNING) "Stop Scan" else "Disconnect", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                    }
                }
            }
        }
    }
}
