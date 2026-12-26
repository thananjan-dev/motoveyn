package com.motoveyn.app.ui.screens

import com.motoveyn.app.ui.components.RideIcons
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.scale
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
import com.motoveyn.app.model.NavigationShortcut
import com.motoveyn.app.model.estimateFuelGauge
import com.motoveyn.app.ui.components.AccentPill
import com.motoveyn.app.ui.components.Metric
import com.motoveyn.app.model.Maneuver
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.motoveyn.app.R
import com.motoveyn.app.ui.components.MinimalListCard
import com.motoveyn.app.ui.components.WarmScreenShell
import com.motoveyn.app.ui.theme.LocalMotoveynColors
import com.motoveyn.app.viewmodel.MotoveynViewModel

// A diffuse pool of light separates the dark frame and wheels from the OLED canvas.
private fun Modifier.bikeLighting(dark: Boolean) = drawWithCache {
    val center = Offset(size.width * .5f, size.height * .55f)
    val radius = minOf(size.width * .52f, size.height * .94f)
    val light = Brush.radialGradient(
        0f to Color(0xFF545961),
        .55f to Color(0xA33C4148),
        1f to Color(0x003C4148),
        center = center, radius = radius
    )
    onDrawBehind {
        if (dark) {
            scale(1f, size.height * .54f / radius, center) {
                drawCircle(light, radius, center)
            }
        }
    }
}

@Composable
private fun NavigationSummary(nav: com.motoveyn.app.model.NavigationState, provider: String, onClick: () -> Unit) {
    val c = LocalMotoveynColors.current
    val arrow = when (nav.maneuver) {
        Maneuver.TURN_LEFT -> RideIcons.TurnLeft
        Maneuver.TURN_RIGHT -> RideIcons.TurnRight
        Maneuver.TURN_SLIGHT_LEFT -> RideIcons.TurnSlightLeft
        Maneuver.TURN_SLIGHT_RIGHT -> RideIcons.TurnSlightRight
        Maneuver.TURN_SHARP_LEFT -> RideIcons.TurnSharpLeft
        Maneuver.TURN_SHARP_RIGHT -> RideIcons.TurnSharpRight
        Maneuver.KEEP_LEFT -> RideIcons.ForkLeft
        Maneuver.KEEP_RIGHT -> RideIcons.ForkRight
        Maneuver.U_TURN_LEFT -> RideIcons.UTurnLeft
        Maneuver.U_TURN_RIGHT -> RideIcons.UTurnRight
        Maneuver.ROUNDABOUT_LEFT -> RideIcons.RoundaboutLeft
        Maneuver.ROUNDABOUT_RIGHT -> RideIcons.RoundaboutRight
        Maneuver.DESTINATION_REACHED -> RideIcons.Flag
        Maneuver.STRAIGHT -> RideIcons.Straight
        Maneuver.UNKNOWN -> RideIcons.Navigation
    }
    val instruction = when {
        !nav.isActive -> "Where are you riding?"
        nav.maneuver == Maneuver.UNKNOWN || nav.distanceMeters <= 0 -> nav.maneuver.label
        else -> "${nav.maneuver.label} in ${nav.distanceMeters} m"
    }
    Surface(onClick = onClick, color = c.bento, shape = RoundedCornerShape(20.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 19.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(if (nav.isActive) arrow else RideIcons.Navigation, null, tint = c.accent, modifier = Modifier.size(34.dp))
            Column(Modifier.weight(1f)) {
                Text(instruction, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
                Text(if (nav.isActive) listOf(nav.streetName, nav.etaText).filter { it.isNotBlank() }
                    .joinToString(" · ").ifBlank { provider } else "Navigate with $provider",
                    fontSize = 13.sp, color = c.inkSecondary)
            }
        }
    }
}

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

    val validMpgs = remember(fuelEntries) { fuelEntries.filter { it.mileageKmPerL > 0 } }
    val avgMpg = remember(validMpgs) { if (validMpgs.isNotEmpty()) validMpgs.map { it.mileageKmPerL }.average() else 0.0 }
    val fuelEstimate = remember(settings, fuelEntries) { estimateFuelGauge(settings, fuelEntries) }
    val estRangeKm = when {
        fuelEstimate.hasBaseline -> fuelEstimate.dteKm
        avgMpg > 0 -> (avgMpg * settings.tankLiters).toInt()
        else -> 0
    }

    var pendingPinAfterGrant by remember { mutableStateOf(false) }
    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        vm.refreshLiveDeviceState()
        val fineGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val anyGranted = fineGranted || results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted) {
            vm.bleManager.refreshRideService()
        }
        val shouldPin = pendingPinAfterGrant
        pendingPinAfterGrant = false
        if (shouldPin && anyGranted) {
            vm.pinBikeNow()
        } else if (!fineGranted) {
            vm.postBanner("Allow precise location for ride logging and parking pin")
        }
    }
    val needsLocationPerm = !hw.locationPermissionGranted &&
        (settings.autoRideLoggingEnabled || settings.autoParkingPinEnabled)

    WarmScreenShell(
        title = "Pulsar NS200", root = true,
        headerStatus = {
            val connected = linkState == BleLinkState.CONNECTED
            Row(Modifier.clickable { onNavigate("scanner") }.heightIn(min = 48.dp).padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (connected) Box(Modifier.size(7.dp).background(
                    if (colors.isDark) Color(0xFF77CF9C) else Color(0xFF227449), CircleShape))
                Text(when (linkState) {
                    BleLinkState.CONNECTED -> "Connected"
                    BleLinkState.SCANNING -> "Scanning…"
                    BleLinkState.CONNECTING -> "Connecting…"
                    BleLinkState.DISCONNECTED -> "Pair bike"
                }, color = if (connected) colors.inkSecondary else colors.accent,
                    fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    ) {
        if (liveRide.isRecording) {
            Text("Recording ride · ${"%.1f".format(liveRide.distanceKm)} km · ${liveRide.currentSpeedKmh.toInt()} km/h",
                color = colors.accent, fontWeight = FontWeight.SemiBold)
        }
        Image(painterResource(R.drawable.ns200_profile), "Pulsar NS200 · Pair bike", modifier = Modifier
            .fillMaxWidth().height(if (liveRide.isRecording) 150.dp else 181.dp)
            .bikeLighting(colors.isDark)
            .clickable { onNavigate("scanner") })
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Metric("Odometer", "%,d km".format(settings.odometerKm), Modifier.weight(1f).clickable { onNavigate("garage") })
            Box(Modifier.width(1.dp).height(40.dp).background(colors.strokeSubtle))
            Metric("Est. range", if (estRangeKm > 0) "$estRangeKm km" else "Log fuel",
                Modifier.weight(1f).clickable { onNavigate("fuel") }.padding(start = 18.dp))
        }
        NavigationSummary(nav, settings.navProvider.label) { onNavigate("navhub") }
        if (!hw.bluetoothOn || !hw.locationOn || !hw.notificationAccessGranted || needsLocationPerm) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!hw.bluetoothOn) SetupAction("Turn on Bluetooth", Modifier.weight(1f).fillMaxHeight()) { vm.openBluetoothSettings() }
                if (!hw.locationPermissionGranted) {
                    SetupAction("Allow location", Modifier.weight(1f).fillMaxHeight()) {
                        locationPermLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        )
                    }
                } else if (!hw.locationOn) {
                    SetupAction("Turn on location", Modifier.weight(1f).fillMaxHeight()) { vm.openLocationSettings() }
                }
                if (!hw.notificationAccessGranted) SetupAction("Allow notifications", Modifier.weight(1f).fillMaxHeight()) { vm.openNotificationListenerSettings() }
            }
        }
        MinimalListCard(
            icon = RideIcons.Phone,
            title = "Calls & messages",
            subtitle = when {
                !hw.notificationAccessGranted -> "Allow Notification Access for WhatsApp calls"
                settings.whatsappCallsEnabled -> "Phone and WhatsApp"
                else -> "WhatsApp calls paused in Settings"
            },
            trailingIcon = RideIcons.ChevronRight,
            onClick = { onNavigate("call") }
        )

        if (media.hasActiveSession) {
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
                                modifier = Modifier.size(48.dp).clip(CircleShape).clickable { vm.skipPrevTrack() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(RideIcons.SkipPrevious, contentDescription = "Previous", tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                modifier = Modifier.size(48.dp).clip(CircleShape).background(colors.accent).clickable { vm.togglePlayPause() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (media.isPlaying) RideIcons.Pause else RideIcons.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Box(
                                modifier = Modifier.size(48.dp).clip(CircleShape).clickable { vm.skipNextTrack() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(RideIcons.SkipNext, contentDescription = "Next", tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)).background(colors.ringTrack)) {
                        Box(modifier = Modifier.fillMaxWidth(media.progress).height(4.dp).clip(RoundedCornerShape(999.dp)).background(colors.accent))
                    }
                }
            }
        } else {
            MinimalListCard(RideIcons.MusicNote, title = "Media controls",
                subtitle = if (hw.notificationAccessGranted) "No music playing" else "Allow notification access to control music",
                onClick = { if (hw.notificationAccessGranted) vm.refreshLiveDeviceState() else vm.openNotificationListenerSettings() })
        }
        MinimalListCard(RideIcons.LocationOn, title = "Find my bike",
            subtitle = parkingPin?.let { pin ->
                val time = SimpleDateFormat("dd MMM · HH:mm", Locale.US).format(Date(pin.timestampMs))
                "Parked $time · ${pin.label.ifBlank { "GPS saved" }}"
            } ?: "Save your current parking location",
            trailingText = if (parkingPin == null) "Pin now" else "Walk back",
            onClick = {
                if (parkingPin == null) {
                    if (!vm.hasFineLocationPermission()) {
                        pendingPinAfterGrant = true
                        locationPermLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        )
                    } else {
                        vm.pinBikeNow()
                    }
                } else {
                    vm.openWalkBackToBike()
                }
            })
        if (parkingPin != null) TextButton(onClick = { vm.clearParkingPin() }) { Text("Clear parking pin") }

        MinimalListCard(if (colors.isDark) RideIcons.LightMode else RideIcons.DarkMode,
            title = if (colors.isDark) "Use light mode" else "Use dark mode", subtitle = "",
            onClick = vm::toggleOledDarkMode)
        MinimalListCard(RideIcons.MonitorHeart, title = "Diagnostics", subtitle = "${connectedBike.ifBlank { "Bluetooth" }} · Phone ${hw.phoneBatteryPct}%",
            onClick = { onNavigate("diagnostics") })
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
        title = if (call.isRinging) "Incoming call" else if (call.isActive) "Active call" else "Calls",
        topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = RideIcons.Phone,
        topIcon2Desc = "Send Test Call",
        onTopIcon2 = { vm.simulateWhatsAppCall() }
    ) {
        if (!hw.notificationAccessGranted) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { vm.openNotificationListenerSettings() },
                shape = RoundedCornerShape(18.dp),
                color = colors.errorContainer
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Notification Access Required", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.onErrorContainer)
                    Text("Tap here to enable Motoveyn so WhatsApp calls can mirror caller ID & handlebar controls to your NS200 LCD.", fontSize = 11.sp, color = colors.onErrorContainer.copy(alpha = 0.88f))
                }
            }
        }

        if (call.hasCall) {
            Column(Modifier.fillMaxWidth().padding(vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(96.dp).background(colors.accentContainer, CircleShape), contentAlignment = Alignment.Center) {
                    Text(call.callerName.split(" ").mapNotNull { it.firstOrNull() }.take(2).joinToString("").uppercase(),
                        fontSize = 33.sp, fontWeight = FontWeight.Bold, color = colors.onAccentContainer)
                }
                Text(call.callerName.ifBlank { "Unknown caller" }, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                Text("Cluster display · ${call.lcdDisplayName}", color = colors.inkSecondary)
                Row(Modifier.fillMaxWidth().padding(top = 26.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf(false, true).forEach { answer ->
                        if (!answer || call.isRinging) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.size(62.dp).clip(CircleShape)
                                    .background(if (answer) Color(0xFF218850) else Color(0xFFC63D39))
                                    .clickable { if (answer) vm.answerCall() else vm.declineCall() },
                                    contentAlignment = Alignment.Center) {
                                    Icon(if (answer) RideIcons.Phone else RideIcons.CallEnd,
                                        if (answer) "Answer" else "End call", tint = Color.White)
                                }
                                Text(if (answer) "Answer" else if (call.isActive) "End call" else "Decline", color = colors.inkPrimary)
                            }
                        }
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
internal fun ShortcutEditor(vm: MotoveynViewModel, shortcut: NavigationShortcut, dismiss: () -> Unit) {
    val saved = remember(shortcut) { vm.shortcutAddress(shortcut) }
    var address by remember(shortcut) { mutableStateOf(saved) }
    AlertDialog(
        onDismissRequest = { dismiss() },
        title = { Text("Set ${shortcut.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Choose ${shortcut.label} in Google Maps, or save an address on this phone for one-tap navigation.")
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Full address or coordinates") },
                    singleLine = true,
                    isError = NavigationShortcut.fromQuery(address) != null
                )
                TextButton(onClick = { dismiss(); vm.openGoogleMaps() }) {
                    Text("Open Google Maps")
                }
                if (saved.isNotBlank()) {
                    TextButton(onClick = { vm.saveShortcut(shortcut, ""); dismiss() }) {
                        Text("Remove saved address")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = address.isNotBlank() && NavigationShortcut.fromQuery(address) == null,
                onClick = {
                    vm.saveShortcut(shortcut, address)
                    dismiss()
                    vm.launchExternalNavigation(shortcut.label)
                }
            ) { Text("Save and navigate") }
        },
        dismissButton = { TextButton(onClick = { dismiss() }) { Text("Cancel") } }
    )
}

@Composable
fun NavigationHubScreen(
    vm: MotoveynViewModel,
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val nav by vm.liveNav.collectAsState()
    val isTbtActive by vm.isTbtActive.collectAsState()
    val recents by vm.recentDestinations.collectAsState()
    val pendingDest by vm.pendingSharedDestination.collectAsState()
    var searchQuery by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<NavigationShortcut?>(null) }

    LaunchedEffect(pendingDest) {
        val dest = pendingDest
        if (!dest.isNullOrBlank()) {
            searchQuery = dest
            vm.clearPendingSharedDestination()
            vm.postBanner("Destination loaded. Tap Start Navigation to ride.")
        }
    }

    fun navigate(query: String) {
        val shortcut = NavigationShortcut.fromQuery(query)
        if (shortcut != null && vm.shortcutAddress(shortcut).isBlank()) editing = shortcut
        else vm.launchExternalNavigation(query)
    }

    editing?.let { shortcut -> ShortcutEditor(vm, shortcut) { editing = null } }

    WarmScreenShell(
        title = "Navigate",
        topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = RideIcons.TurnRight,
        topIcon2Desc = "Launch Navigation",
        onTopIcon2 = { if (searchQuery.isNotBlank()) navigate(searchQuery) }
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Where are you riding?", fontSize = 13.sp, color = colors.inkSecondary) },
            leadingIcon = { Icon(RideIcons.Search, contentDescription = null, tint = colors.inkSecondary) },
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
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { navigate(searchQuery) },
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

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Quick Shortcuts", modifier = Modifier.weight(1f), fontSize = 14.sp,
                fontWeight = FontWeight.Bold, color = colors.inkPrimary)
            NavigationShortcut.entries.forEach { shortcut ->
                TextButton(onClick = { editing = shortcut }) { Text("Edit ${shortcut.label}", fontSize = 12.sp) }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Home" to RideIcons.Home, "Work" to RideIcons.Work,
                "Petrol" to RideIcons.LocalGasStation).forEach { (label, icon) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(colors.bento)
                    .clickable { navigate(if (label == "Petrol") "petrol station near me" else label) }
                    .padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(icon, null, tint = colors.accent)
                    Text(label, color = colors.inkPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Nearest Hospital" to "hospital near me", "Bajaj Service" to "Bajaj service center near me").forEach { (lbl, q) ->
                Surface(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { navigate(q) },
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
                    trailingIcon = if (dest.isFavorite) RideIcons.Star else RideIcons.TurnRight,
                    onClick = { navigate(dest.name) }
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
        vm.refreshLiveDeviceState()
        vm.bleManager.refreshRideService()
        val btGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            results[Manifest.permission.BLUETOOTH_SCAN] == true &&
                results[Manifest.permission.BLUETOOTH_CONNECT] == true
        } else {
            results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        }
        if (btGranted) {
            vm.bleManager.startScan()
        } else {
            vm.postBanner("Bluetooth permissions are needed to scan BLE")
        }
    }

    fun requestAndScan() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
                if (settings.autoRideLoggingEnabled || settings.autoParkingPinEnabled) {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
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
        title = "Pair bike",
        topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = RideIcons.Refresh,
        topIcon2Desc = "Scan BLE",
        onTopIcon2 = { requestAndScan() }
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(RideIcons.Bluetooth, null, tint = colors.accent, modifier = Modifier.size(48.dp))
            Text(connectedName.ifBlank { "Pulsar NS200" }, color = colors.inkPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        if (!hw.bluetoothOn) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { vm.openBluetoothSettings() },
                shape = RoundedCornerShape(18.dp),
                color = colors.errorContainer
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Bluetooth is OFF", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.onErrorContainer)
                    Text("Tap here to turn on Bluetooth before scanning.", fontSize = 11.sp, color = colors.onErrorContainer.copy(alpha = 0.88f))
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

@Composable
private fun SetupAction(label: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalMotoveynColors.current
    Surface(
        modifier = modifier.heightIn(min = 48.dp),
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = colors.accentContainer
    ) {
        Box(Modifier.padding(6.dp), contentAlignment = Alignment.Center) {
            Text(
                label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = colors.onAccentContainer
            )
        }
    }
}
