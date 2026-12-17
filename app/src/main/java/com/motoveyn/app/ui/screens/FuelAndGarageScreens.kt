package com.motoveyn.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motoveyn.app.model.FuelSortMode
import com.motoveyn.app.model.CurrencyOption
import com.motoveyn.app.model.AppSettingsState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.motoveyn.app.model.RideTrip
import com.motoveyn.app.model.ServiceType
import com.motoveyn.app.model.isNs200Bs6
import com.motoveyn.app.model.nextService
import com.motoveyn.app.model.baseline
import com.motoveyn.app.model.scheduled
import com.motoveyn.app.model.ServiceRecord
import com.motoveyn.app.model.afterServiceChange
import com.motoveyn.app.ui.components.AccentPill
import com.motoveyn.app.ui.components.BentoMetricTile
import com.motoveyn.app.ui.components.EaseOutSnappy
import com.motoveyn.app.ui.components.MinimalListCard
import com.motoveyn.app.ui.components.WarmScreenShell
import com.motoveyn.app.ui.theme.LocalMotoveynColors
import com.motoveyn.app.viewmodel.MotoveynViewModel
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.IconButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Screen 03: Fuel & Efficiency (Live USD / LKR / INR formatting + staggered bar chart).
 */
private val AppSettingsState.litrePrice: Double
    get() = if (currency == CurrencyOption.LKR) petrolPriceLkr else currency.defaultPetrolPrice

private fun Double.priceText() = java.math.BigDecimal.valueOf(this)
    .setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

@Composable
private fun PetrolPrice(settings: AppSettingsState, save: (Double) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val price = settings.litrePrice.priceText()
    AccentPill(text = "Rs. $price / L  ·  Edit", onClick = { editing = true })
    if (!editing) return
    var value by rememberSaveable { mutableStateOf(price) }
    val amount = value.toDoubleOrNull()?.takeIf { it in 0.01..99999.99 }
    AlertDialog(
        onDismissRequest = { editing = false },
        title = { Text("Petrol price") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("CPC prices from 30 Nov 2026. Choose a grade or enter the price at your pump.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((grade, rate) in listOf(92 to CurrencyOption.LKR.defaultPetrolPrice, 95 to 490.0)) {
                        FilterChip(selected = amount == rate, onClick = { value = rate.priceText() },
                            label = { Text("$grade · Rs. ${rate.priceText()}") })
                    }
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = { if (it.matches(Regex("[0-9]{0,5}([.][0-9]{0,2})?"))) value = it },
                    label = { Text("Rupees per litre") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Text("Saved refuel expenses stay unchanged.")
            }
        },
        confirmButton = {
            TextButton(enabled = amount != null, onClick = { amount?.let(save); editing = false }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } }
    )
}

@Composable
fun FuelScreen(
    vm: MotoveynViewModel,
    onNavigate: (String) -> Unit
) {
    val colors = LocalMotoveynColors.current
    val settings by vm.settings.collectAsState()
    val entries by vm.fuelEntries.collectAsState()
    val sortMode by vm.fuelSortMode.collectAsState()
    val sorted = vm.sortedFuelEntries()

    val validMpgs = entries.filter { it.mileageKmPerL > 0 }
    val avgMpg = if (validMpgs.isNotEmpty()) validMpgs.map { it.mileageKmPerL }.average() else 0.0
    val costPerKm = if (avgMpg > 0) settings.litrePrice / avgMpg else 0.0

    var animateBars by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateBars = true }

    WarmScreenShell(
        greetTop = "Fuel &",
        greetSub = "efficiency",
        topIcon1 = Icons.Rounded.Settings,
        topIcon1Desc = "Settings",
        onTopIcon1 = { onNavigate("settings") },
        topIcon2 = Icons.Rounded.Add,
        topIcon2Desc = "Log Refuel",
        onTopIcon2 = { onNavigate("logrefuel") }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("NS200 Fuel Log", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                if (settings.currency == CurrencyOption.LKR) PetrolPrice(settings, vm::setPetrolPrice)
                else AccentPill(
                    text = "${settings.currency.code} · ${settings.currency.formatAmount(settings.litrePrice)} / L",
                    onClick = { onNavigate("settings") }
                )
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(colors.bento)
                    .clickable { onNavigate("logrefuel") },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Refuel", tint = colors.inkPrimary, modifier = Modifier.size(22.dp))
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BentoMetricTile(
                titleLine1 = "Average",
                titleLine2 = "mileage",
                valueText = if (avgMpg > 0) "%.1f".format(avgMpg) else "--",
                subtitle = if (avgMpg > 0) "km/L · ${validMpgs.size} fills" else "Log 2 fills to compute",
                ringProgress = if (avgMpg > 0) (avgMpg / 48.0).toFloat() else 0.08f,
                useAccentRing = false,
                modifier = Modifier.weight(1f)
            )
            BentoMetricTile(
                titleLine1 = "Cost per",
                titleLine2 = "kilometer",
                valueText = if (costPerKm > 0) settings.currency.formatPerKm(costPerKm) else "--",
                subtitle = "${settings.currency.code} · ${settings.currency.displayName}",
                ringProgress = if (costPerKm > 0) 0.58f else 0.08f,
                useAccentRing = true,
                modifier = Modifier.weight(1f)
            )
        }

        // Animated 6-Refuel Bar Chart Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.bento
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val chartEntries = validMpgs.sortedByDescending { it.timestampMs }.take(6).reversed()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Last 6 Refuels (km/L)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                    val peak = chartEntries.maxOfOrNull { it.mileageKmPerL }
                    Text(
                        if (peak != null) "${"%.1f".format(peak)} peak" else "No data yet",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (peak != null) colors.accent else colors.inkSecondary
                    )
                }
                if (chartEntries.isEmpty()) {
                    Text(
                        "Log at least 2 refuels to see your real NS200 mileage trend.",
                        fontSize = 11.sp,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    val maxVal = chartEntries.maxOfOrNull { it.mileageKmPerL } ?: 40.0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        chartEntries.forEachIndexed { idx, item ->
                            val frac = ((item.mileageKmPerL / maxVal).toFloat()).coerceIn(0.35f, 1f)
                            val animHeight by animateFloatAsState(
                                targetValue = if (animateBars) frac * 70f else 10f,
                                animationSpec = tween(260, delayMillis = idx * 45, easing = EaseOutSnappy),
                                label = "bar$idx"
                            )
                            val barColor = when (idx) {
                                chartEntries.lastIndex -> colors.accent
                                chartEntries.lastIndex - 1 -> colors.inkPrimary
                                else -> colors.strokeSubtle
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(animHeight.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(barColor)
                                )
                                Text(
                                    text = item.dateLabel.substringAfter(" ").take(3),
                                    fontSize = 10.sp,
                                    color = colors.inkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Recent Refuels (${sortMode.label})", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
            Text(
                "Sort / Add",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent,
                modifier = Modifier.clickable { onNavigate("logrefuel") }
            )
        }

        if (sorted.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onNavigate("logrefuel") },
                shape = RoundedCornerShape(18.dp),
                color = colors.bento
            ) {
                Text("No refuels logged yet. Tap + to record your first NS200 refill.", fontSize = 12.sp, color = colors.inkSecondary, modifier = Modifier.padding(16.dp))
            }
        } else {
            sorted.forEach { item ->
                MinimalListCard(
                    icon = Icons.Rounded.LocalGasStation,
                    title = "${"%.1f".format(item.liters)} L · ${settings.currency.formatAmount(item.expense)}",
                    subtitle = "${item.dateLabel} · ${if (item.mileageKmPerL > 0) "${"%.1f".format(item.mileageKmPerL)} km/L" else "Baseline"} · ${"%,d".format(item.odometerKm)} km",
                    trailingIcon = Icons.Rounded.MoreVert
                )
            }
        }
    }
}

/**
 * Screen 09: Log & Backdate Refuel + 5-Way Sort Controls.
 */
@Composable
fun LogRefuelScreen(
    vm: MotoveynViewModel,
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val settings by vm.settings.collectAsState()
    val sortMode by vm.fuelSortMode.collectAsState()

    var refuelDate by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var litersText by remember { mutableStateOf("10.0") }
    var manualExpense by remember { mutableStateOf<String?>(null) }
    val expenseText = manualExpense ?: litersText.toDoubleOrNull()?.let { it * settings.litrePrice }
        ?.takeIf { it.isFinite() }?.priceText().orEmpty()
    var odoText by remember { mutableStateOf("${settings.odometerKm + 380}") }

    fun saveRefuel() {
        val litres = litersText.toDoubleOrNull()
        val expense = expenseText.toDoubleOrNull()
        if (litres == null || !litres.isFinite() || litres <= 0 || expense == null || !expense.isFinite() || expense < 0) {
            vm.postBanner("Enter valid litres and expense")
            return
        }
        vm.addFuelEntry(
            refuelDate = refuelDate,
            liters = litres,
            expense = expense,
            odometerKm = odoText.toIntOrNull() ?: (settings.odometerKm + 380)
        )
        onBack()
    }

    WarmScreenShell(
        greetTop = "Log",
        greetSub = "refuel",
        topIcon1 = Icons.AutoMirrored.Rounded.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = Icons.Rounded.Check,
        topIcon2Desc = "Save",
        onTopIcon2 = ::saveRefuel
    ) {
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.bento,
            unfocusedContainerColor = colors.bento,
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = Color.Transparent,
            focusedTextColor = colors.inkPrimary,
            unfocusedTextColor = colors.inkPrimary,
            focusedLabelColor = colors.accent,
            unfocusedLabelColor = colors.inkSecondary
        )
        GarageDateField("Refuel date", refuelDate.toString(), allowClear = false) {
            refuelDate = LocalDate.parse(it)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = litersText,
                onValueChange = { litersText = it },
                label = { Text("Litres (L)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = expenseText,
                onValueChange = { manualExpense = it },
                label = { Text("Expense (${settings.currency.symbol})") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = odoText,
            onValueChange = { odoText = it },
            label = { Text("Odometer Reading (km)") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Sort Fuel History By", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)

        val row1 = listOf(FuelSortMode.NEWEST, FuelSortMode.OLDEST, FuelSortMode.ODOMETER)
        val row2 = listOf(FuelSortMode.EXPENSE, FuelSortMode.EFFICIENCY)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row1.forEach { m ->
                val sel = sortMode == m
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { vm.setFuelSortMode(m) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (sel) colors.accent else colors.bento
                ) {
                    Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                        Text(m.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (sel) colors.onAccent else colors.inkPrimary)
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row2.forEach { m ->
                val sel = sortMode == m
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { vm.setFuelSortMode(m) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (sel) colors.accent else colors.bento
                ) {
                    Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                        Text(m.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (sel) colors.onAccent else colors.inkPrimary)
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = ::saveRefuel),
            shape = RoundedCornerShape(16.dp),
            color = colors.accent
        ) {
            Box(modifier = Modifier.padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                Text("Save Refuel Entry", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onAccent)
            }
        }
    }
}

/**
 * Screen 04: Garage, Maintenance (Chain Lube, Engine Oil, Air Filter Inspection) & Digital Glovebox.
 */
@Composable
fun GarageScreen(
    vm: MotoveynViewModel,
    onNavigate: (String) -> Unit
) {
    val colors = LocalMotoveynColors.current
    val settings by vm.settings.collectAsState()
    val docs by vm.vaultDocs.collectAsState()
    val serviceRecords by vm.serviceRecords.collectAsState()
    val tyre by vm.tyrePressure.collectAsState()
    val rides by vm.rideTrips.collectAsState()
    var showTyreEditor by remember { mutableStateOf(false) }
    var frontInput by remember(tyre) { mutableStateOf(tyre.frontPsi.toInt().toString()) }
    var rearInput by remember(tyre) { mutableStateOf(tyre.rearPsi.toInt().toString()) }

    val next = settings.nextService(serviceRecords)
    var pendingDelete by remember { mutableStateOf<RideTrip?>(null) }
    pendingDelete?.let { ride ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete ride?") },
            text = {
                Text("Remove the ${"%.1f".format(ride.distanceKm)} km ride from ${ride.dateLabel}? Your odometer and service schedule will stay the same.")
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteRide(ride.id)
                    pendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    val chainSet = settings.lastChainLubeOdoKm >= 0
    val oilSet = settings.lastEngineOilOdoKm >= 0
    val airSet = settings.lastAirFilterOdoKm >= 0

    val chainPct = if (chainSet) (settings.chainLubeKmSince / 500f).coerceIn(0f, 1f) else 0f
    val oilPct = if (oilSet) (settings.engineOilKmSince / 5000f).coerceIn(0f, 1f) else 0f
    val airPct = if (airSet) (settings.airFilterKmSince / 10000f).coerceIn(0f, 1f) else 0f

    val chainRem = (500 - settings.chainLubeKmSince).coerceAtLeast(0)
    val oilRem = (5000 - settings.engineOilKmSince).coerceAtLeast(0)
    val airRem = (10000 - settings.airFilterKmSince).coerceAtLeast(0)

    WarmScreenShell(
        greetTop = "My",
        greetSub = "garage",
        topIcon1 = Icons.Rounded.Settings,
        topIcon1Desc = "Settings",
        onTopIcon1 = { onNavigate("settings") },
        topIcon2 = Icons.Rounded.Warning,
        topIcon2Desc = "Warnings & Emergency SOS",
        onTopIcon2 = { onNavigate("emergency") }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("NS200 BS6 · 2025", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                Text(
                    text = if (settings.purchaseDate.isBlank()) "Bike setup" else "Bought ${settings.purchaseDate} · Edit",
                    color = colors.accent,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable { onNavigate("bike_setup") }.padding(vertical = 6.dp)
                )
                AccentPill(
                    text = "${"%,d".format(settings.odometerKm)} km · ${tyre.frontPsi.toInt()}/${tyre.rearPsi.toInt()} PSI",
                    useDark = true,
                    onClick = { onNavigate("service_log") }
                )
            }
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onNavigate("service_log") },
                shape = CircleShape,
                color = colors.bento
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, contentDescription = "Log Service", tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (settings.isNs200Bs6) {
            val detail = when {
                next == null -> "Log a normal or full service to start reminders"
                next.remainingKm < 0 -> "${"%,d".format(-next.remainingKm)} km overdue"
                next.remainingKm == 0L -> "Due now"
                else -> "${"%,d".format(next.remainingKm)} km remaining"
            }
            MinimalListCard(
                title = next?.let { "${it.type.label} at ${"%,d".format(it.dueKm)} km" } ?: "Next service",
                subtitle = detail,
                trailingText = "Log",
                onClick = { onNavigate("service_log") }
            )
            val last = settings.baseline(serviceRecords)
            var editing by rememberSaveable { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    last?.let { "Last ${if (it.full) "full" else "normal"} · ${"%,d".format(it.km)} km" }
                        ?: "Already serviced?",
                    fontSize = 13.sp, color = colors.inkSecondary, modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { editing = true }) {
                    Text(if (last == null) "Set baseline" else "Edit baseline", color = colors.accent)
                }
            }
            if (editing) {
                var full by rememberSaveable { mutableStateOf(last?.full ?: true) }
                var km by rememberSaveable { mutableStateOf(last?.km?.toString().orEmpty()) }
                val reading = km.toIntOrNull()
                val valid = reading != null && reading in 0..settings.odometerKm
                AlertDialog(
                    onDismissRequest = { editing = false },
                    title = { Text("Last service") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Current odometer · ${"%,d".format(settings.odometerKm)} km")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(false, true).forEach { choice ->
                                    FilterChip(selected = choice == full, onClick = { full = choice },
                                        label = { Text(if (choice) "Full" else "Normal") })
                                }
                            }
                            OutlinedTextField(km, { km = it.filter(Char::isDigit) },
                                label = { Text("Odometer at service (km)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true, isError = km.isNotEmpty() && !valid)
                            Text(when {
                                !valid -> "Enter a reading up to ${"%,d".format(settings.odometerKm)} km."
                                else -> "${if (full) "Normal" else "Full"} service due at ${"%,d".format(reading.toLong() + ServiceType.NORMAL_SERVICE.defaultIntervalKm)} km."
                            })
                            Text("Only reminders change. Your service history stays the same.", fontSize = 13.sp)
                            if (settings.serviceBaselineKm >= 0) {
                                TextButton(onClick = { vm.useServiceHistory(); editing = false }) { Text("Use service history") }
                            }
                        }
                    },
                    confirmButton = { TextButton(enabled = valid, onClick = {
                        reading?.let { vm.saveServiceBaseline(it, full) }
                        editing = false
                    }) { Text("Save") } },
                    dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } }
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BentoMetricTile(
                titleLine1 = "Chain",
                titleLine2 = "lube",
                valueText = if (chainSet) "${(chainPct * 100).toInt()}%" else "--",
                subtitle = when {
                    !chainSet -> "Tap to log"
                    chainRem == 0 -> "${settings.chainLubeKmSince}/500 km · Overdue"
                    else -> "${settings.chainLubeKmSince}/500 km · $chainRem left"
                },
                ringProgress = chainPct,
                useAccentRing = true,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate("service_new/CHAIN_LUBE") }
            )
            BentoMetricTile(
                titleLine1 = "Engine",
                titleLine2 = "oil",
                valueText = if (oilSet) "${(oilPct * 100).toInt()}%" else "--",
                subtitle = when {
                    !oilSet -> "Tap to log"
                    oilRem == 0 -> "20W-50 · Change due"
                    else -> "20W-50 · ${"%,d".format(oilRem)} left"
                },
                ringProgress = oilPct,
                useAccentRing = false,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate("service_new/ENGINE_OIL") }
            )
        }

        // Air Filter Inspection Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable { onNavigate("service_new/AIR_FILTER") },
            shape = RoundedCornerShape(20.dp),
            color = colors.bento
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Air Filter Inspection", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                        Text(
                            text = when {
                                !airSet -> "Tap to log an inspection"
                                airRem == 0 -> "${"%,d".format(settings.airFilterKmSince)} / 10,000 km · Clean/Replace now"
                                else -> "${"%,d".format(settings.airFilterKmSince)} / 10,000 km · Clean in ${"%,d".format(airRem)} km"
                            },
                            fontSize = 11.sp,
                            color = colors.inkSecondary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.strokeSubtle)
                    ) {
                        Text(
                            text = if (!airSet) "Log" else if (airRem == 0) "Due" else "${(airPct * 100).toInt()}% · OK",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (airSet && airRem == 0) colors.accent else colors.inkPrimary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.ringTrack)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(airPct)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.inkPrimary)
                    )
                }
            }
        }

        // NS200 Cold Tyre Pressure Card (Recommended: 25 Front / 28–32 Rear PSI)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.bento
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("NS200 Tyre Pressure", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                        val daysAgo = if (tyre.lastCheckedMs > 0L) {
                            ((System.currentTimeMillis() - tyre.lastCheckedMs) / 86_400_000L).toInt()
                        } else -1
                        Text(
                            text = when {
                                daysAgo < 0 -> "Rec: 25 F / 28–32 R PSI · Tap to log check"
                                daysAgo == 0 -> "${tyre.frontPsi.toInt()} F / ${tyre.rearPsi.toInt()} R PSI · Checked today"
                                else -> "${tyre.frontPsi.toInt()} F / ${tyre.rearPsi.toInt()} R PSI · Checked ${daysAgo}d ago"
                            },
                            fontSize = 11.sp,
                            color = if (daysAgo >= 14) colors.accent else colors.inkSecondary
                        )
                    }
                    Surface(
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { showTyreEditor = !showTyreEditor },
                        shape = RoundedCornerShape(999.dp),
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.strokeSubtle)
                    ) {
                        Text(
                            text = if (showTyreEditor) "Close" else "Log PSI",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.inkPrimary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }
                if (showTyreEditor) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = frontInput,
                            onValueChange = { frontInput = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Front PSI", fontSize = 10.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.card,
                                unfocusedContainerColor = colors.card,
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.strokeSubtle,
                                focusedTextColor = colors.inkPrimary,
                                unfocusedTextColor = colors.inkPrimary,
                                focusedLabelColor = colors.accent,
                                unfocusedLabelColor = colors.inkSecondary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = rearInput,
                            onValueChange = { rearInput = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Rear PSI", fontSize = 10.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.card,
                                unfocusedContainerColor = colors.card,
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.strokeSubtle,
                                focusedTextColor = colors.inkPrimary,
                                unfocusedTextColor = colors.inkPrimary,
                                focusedLabelColor = colors.accent,
                                unfocusedLabelColor = colors.inkSecondary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                                vm.updateTyrePressure(
                                    frontInput.toDoubleOrNull() ?: 25.0,
                                    rearInput.toDoubleOrNull() ?: 30.0
                                )
                                showTyreEditor = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = colors.accent
                        ) {
                            Text(
                                text = "Save",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onAccent,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Auto-Logged Rides Section
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Recent Rides", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
            Text(
                text = if (settings.autoRideLoggingEnabled) "Auto-BLE GPS" else "Paused",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (settings.autoRideLoggingEnabled) colors.accent else colors.inkSecondary
            )
        }
        if (rides.isEmpty()) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = colors.bento) {
                Text(
                    text = "Trips record automatically whenever your NS200 connects and sync directly to your odometer.",
                    fontSize = 12.sp,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            rides.take(3).forEach { ride ->
                MinimalListCard(
                    title = "${"%.1f".format(ride.distanceKm)} km · ${ride.durationMin} min",
                    subtitle = "${ride.dateLabel} · Avg ${ride.avgSpeedKmh.toInt()} · Top ${ride.topSpeedKmh.toInt()} km/h",
                    trailingText = "Delete",
                    onClick = { pendingDelete = ride }
                )
            }
        }

        // Service Records & Repairs header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Service Records", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Repairs",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.inkSecondary,
                    modifier = Modifier.clickable { onNavigate("repairs") }
                )
                Text(
                    text = "Log service →",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    modifier = Modifier.clickable { onNavigate("service_log") }
                )
            }
        }

        if (serviceRecords.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onNavigate("service_log") },
                shape = RoundedCornerShape(18.dp),
                color = colors.bento
            ) {
                Text(
                    text = "Tap to log your first service.",
                    fontSize = 12.sp,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            serviceRecords.take(3).forEach { rec ->
                MinimalListCard(
                    iconText = rec.type.shortCode,
                    title = rec.type.label,
                    subtitle = "${rec.dateLabel} · ${"%,d".format(rec.odometerKm)} km" + if (rec.notes.isNotBlank()) " · ${rec.notes}" else "",
                    trailingText = if (rec.cost > 0) "${settings.currency.symbol} ${"%,.0f".format(rec.cost)}" else "Logged",
                    onClick = { onNavigate("service_edit/${rec.id}") }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Digital Glovebox", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
            Text(
                text = "Open Vault →",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent,
                modifier = Modifier.clickable { onNavigate("vault") }
            )
        }

        MinimalListCard(
            title = "Owner’s manual",
            subtitle = "Pulsar NS200 BS6 · Dual-channel ABS",
            trailingText = "Read offline",
            onClick = { onNavigate("manual") }
        )

        if (docs.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onNavigate("vault") },
                shape = RoundedCornerShape(18.dp),
                color = colors.bento
            ) {
                Text("No documents stored yet. Tap here to upload RC, Insurance, PUC or License.", fontSize = 12.sp, color = colors.inkSecondary, modifier = Modifier.padding(14.dp))
            }
        } else {
            docs.take(3).forEach { doc ->
                MinimalListCard(
                    iconText = doc.shortCode,
                    title = doc.title,
                    subtitle = doc.subtitle,
                    trailingIcon = Icons.Rounded.MoreVert,
                    onClick = { onNavigate("vault") }
                )
            }
        }
    }
}

@Composable
fun ServiceLogScreen(
    vm: MotoveynViewModel,
    initialType: String? = null,
    editId: String? = null,
    onEdit: (String) -> Unit = {},
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val settings by vm.settings.collectAsState()
    val records by vm.serviceRecords.collectAsState()
    val original = records.firstOrNull { it.id == editId }
    val next = settings.nextService(records)
    var selectedType by rememberSaveable { mutableStateOf(original?.type
        ?: ServiceType.entries.find { it.name == initialType } ?: next?.type
        ?: if (settings.isNs200Bs6) ServiceType.NORMAL_SERVICE else ServiceType.ENGINE_OIL) }
    var serviceDate by rememberSaveable {
        mutableStateOf(if (original == null) LocalDate.now().toString()
            else original.timestampMs.takeIf { it > 0 }?.let {
                java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
            }.orEmpty())
    }
    var serviceOdoText by rememberSaveable { mutableStateOf(original?.odometerKm?.toString()
        ?: settings.odometerKm.takeIf { it > 0 }?.toString().orEmpty()) }
    var costText by rememberSaveable { mutableStateOf(original?.cost?.takeIf { it > 0 }?.priceText().orEmpty()) }
    var notesText by rememberSaveable { mutableStateOf(original?.notes.orEmpty()) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    if (deleting && original != null) {
        AlertDialog(onDismissRequest = { deleting = false }, title = { Text("Delete service?") },
            text = { Text("${original.type.label} at ${"%,d".format(original.odometerKm)} km will be removed and reminders recalculated.") },
            confirmButton = { TextButton(onClick = {
                deleting = false
                vm.deleteServiceRecord(original.id)
                onBack()
            }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } })
    }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.bento,
        unfocusedContainerColor = colors.bento,
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = Color.Transparent,
        focusedTextColor = colors.inkPrimary,
        unfocusedTextColor = colors.inkPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.inkSecondary,
        cursorColor = colors.accent
    )

    val odo = serviceOdoText.toIntOrNull()
    val cost = if (costText.isBlank()) 0.0 else costText.toDoubleOrNull()
    val validCost = cost != null && cost.isFinite() && cost >= 0
    WarmScreenShell(
        greetTop = if (editId == null) "Log" else "Edit",
        greetSub = "service",
        topIcon1 = Icons.AutoMirrored.Rounded.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = Icons.Rounded.Check,
        topIcon2Desc = "Save service",
        onTopIcon2 = {
            when {
                odo == null -> vm.postBanner("Enter a valid odometer reading")
                !validCost -> vm.postBanner("Enter a valid cost or leave it blank")
                else -> {
                    vm.addServiceRecord(selectedType, serviceDate.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) },
                        odo, cost, notesText, editId)
                    onBack()
                }
            }
        }
    ) {
        Text("Service Type", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)

        val components = listOf(ServiceType.CHAIN_LUBE, ServiceType.ENGINE_OIL, ServiceType.AIR_FILTER)
        val scheduledWork = buildList {
            if (settings.isNs200Bs6) add(ServiceType.NORMAL_SERVICE)
            add(ServiceType.FULL_SERVICE)
            add(ServiceType.OTHER)
        }
        for (types in listOf(scheduledWork, components)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                types.forEach { t ->
                    val sel = selectedType == t
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { selectedType = t },
                        shape = RoundedCornerShape(999.dp),
                        color = if (sel) colors.accent else colors.bento
                    ) {
                        Box(modifier = Modifier.padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                            Text(t.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (sel) colors.onAccent else colors.inkPrimary)
                        }
                    }
                }
            }
        }

        GarageDateField("Service date", serviceDate, allowClear = false) {
            serviceDate = it
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = serviceOdoText,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = serviceOdoText.isNotEmpty() && odo == null,
                onValueChange = { serviceOdoText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Odometer (km)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = costText,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = !validCost,
                onValueChange = { costText = it },
                label = { Text("Cost (${settings.currency.symbol})") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = notesText,
            onValueChange = { notesText = it },
            label = { Text("Notes (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        if (selectedType.scheduled && settings.isNs200Bs6 && odo != null) {
            val draft = ServiceRecord(editId.orEmpty(), selectedType, "", 0L, odo, 0.0, "")
            val proposed = listOf(draft) + records.filterNot { it.id == editId }
            val preview = settings.afterServiceChange(proposed, original, draft).nextService(proposed)
            if (preview != null) {
                Text("Next ${preview.type.label.lowercase()} at ${"%,d".format(preview.dueKm)} km",
                    color = colors.inkSecondary, fontSize = 13.sp)
            }
        }
        if (editId != null) {
            TextButton(onClick = { deleting = true }) { Text("Delete record") }
            return@WarmScreenShell
        }

        // Service History list
        Text("Service History (${records.size})", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary, modifier = Modifier.padding(top = 6.dp))
        if (records.isEmpty()) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.bento) {
                Text(
                    text = "No service entries yet. Log a service above to start your maintenance history.",
                    fontSize = 12.sp,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            records.forEach { rec ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.strokeSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.bento),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(rec.type.shortCode, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.type.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                            Text(
                                text = "${rec.dateLabel} · ${"%,d".format(rec.odometerKm)} km" + if (rec.notes.isNotBlank()) "\n${rec.notes}" else "",
                                fontSize = 11.sp,
                                color = colors.inkSecondary
                            )
                        }
                        if (rec.cost > 0) {
                            Text("${settings.currency.symbol} ${"%,.0f".format(rec.cost)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
                        }
                        IconButton(onClick = { onEdit(rec.id) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit ${rec.type.label}", tint = colors.inkSecondary)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 06: Dedicated Document Vault (Digital Glovebox — AES-256 Offline).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentVaultScreen(
    vm: MotoveynViewModel,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val docs by vm.vaultDocs.collectAsState()
    val resolver = LocalContext.current.contentResolver
    var pendingUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingUri = uri
    }
    val existing = docs.firstOrNull { it.id == editingId }
    val uri = pendingUri
    if (uri != null || existing != null) {
        var name by rememberSaveable(editingId) { mutableStateOf(existing?.title) }
        LaunchedEffect(uri) {
            if (uri != null && name == null) {
                val displayName = withContext(Dispatchers.IO) {
                    runCatching {
                        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { if (it.moveToFirst()) it.getString(0) else null }
                    }.getOrNull()
                }
                name = displayName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Bike Document"
            }
        }
        fun dismiss() {
            editingId = null
            pendingUri = null
        }
        AlertDialog(
            onDismissRequest = { dismiss() },
            title = { Text(if (existing == null) "Add document" else "Edit document") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name.orEmpty(),
                        onValueChange = { name = it },
                        enabled = name != null,
                        label = { Text("Document name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Insurance", "RC Book", "Driving License", "PUC", "Revenue License").forEach { preset ->
                            FilterChip(
                                selected = name == preset,
                                onClick = { name = preset },
                                enabled = name != null,
                                label = { Text(preset) }
                            )
                        }
                    }
                    if (existing != null) {
                        TextButton(onClick = { docPicker.launch(arrayOf("application/pdf", "image/*")) }) {
                            Text(if (uri == null) "Replace file" else "File selected · Change")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !name.isNullOrBlank(), onClick = {
                    val title = name.orEmpty().trim()
                    if (existing != null) vm.editVaultDocument(existing.id, title, uri)
                    else if (uri != null) vm.addVaultDocument(title, "Stored locally · Tap to open", uri)
                    dismiss()
                }) { Text(if (existing == null) "Add" else "Save") }
            },
            dismissButton = { TextButton(onClick = { dismiss() }) { Text("Cancel") } }
        )
    }

    WarmScreenShell(
        greetTop = "Document",
        greetSub = "vault",
        topIcon1 = Icons.AutoMirrored.Rounded.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = Icons.Rounded.Lock,
        topIcon2Desc = "Backup Vault",
        onTopIcon2 = { onNavigate("backup") }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Digital Glovebox", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
            AccentPill(text = "AES-256 Offline")
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BentoMetricTile(
                titleLine1 = "Stored",
                titleLine2 = "docs",
                valueText = "${docs.size} / 6",
                subtitle = if (docs.isEmpty()) "0 files stored" else "${docs.size} encrypted locally",
                ringProgress = (docs.size / 6f).coerceIn(0f, 1f),
                useAccentRing = false,
                modifier = Modifier.weight(1f)
            )
            BentoMetricTile(
                titleLine1 = "Latest",
                titleLine2 = "document",
                valueText = if (docs.isEmpty()) "--" else docs.first().shortCode,
                subtitle = if (docs.isEmpty()) "No documents yet" else docs.first().title,
                ringProgress = if (docs.isEmpty()) 0f else 1f,
                useAccentRing = true,
                modifier = Modifier.weight(1f)
            )
        }

        Text("Saved Documents", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
        if (docs.isEmpty()) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.bento) {
                Text("No documents stored yet. Tap \"+ Upload PDF / Photo\" to add your RC Book, Insurance, PUC, or Driving License.", fontSize = 12.sp, color = colors.inkSecondary, modifier = Modifier.padding(16.dp))
            }
        } else {
            docs.forEach { doc ->
                val expiryText = if (doc.expiryEpochMs > 0L) {
                    val daysLeft = ((doc.expiryEpochMs - System.currentTimeMillis()) / 86_400_000L).toInt()
                    when {
                        daysLeft < 0 -> "Expired ${-daysLeft}d ago"
                        daysLeft == 0 -> "Expires today"
                        else -> "Expires in ${daysLeft}d"
                    }
                } else {
                    "No expiry set"
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { vm.openVaultDocument(doc) },
                    shape = RoundedCornerShape(16.dp),
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.strokeSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(colors.bento),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(doc.shortCode, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(doc.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                            Text("${doc.subtitle} · $expiryText", fontSize = 11.sp, color = colors.inkSecondary)
                        }
                        IconButton(onClick = { editingId = doc.id }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename ${doc.title}", tint = colors.inkPrimary)
                        }
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                val oneYear = System.currentTimeMillis() + 365L * 86_400_000L
                                vm.setDocumentExpiry(doc.id, oneYear)
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = colors.bento
                        ) {
                            Text(
                                text = if (doc.expiryEpochMs > 0L) "+1 Yr" else "Set 1Yr",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accent,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { docPicker.launch(arrayOf("application/pdf", "image/*")) },
                shape = RoundedCornerShape(16.dp),
                color = colors.accent
            ) {
                Box(modifier = Modifier.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                    Text("+ Upload PDF / Photo", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onAccent)
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onNavigate("backup") },
                shape = RoundedCornerShape(16.dp),
                color = colors.bento
            ) {
                Box(modifier = Modifier.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                    Text("Backup .pnav", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                }
            }
        }
    }
}

/**
 * Screen 10: Repair Tasks & Issues Checklist.
 */
@Composable
fun RepairChecklistScreen(
    vm: MotoveynViewModel,
    onBack: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val tasks by vm.repairTasks.collectAsState()
    var newTaskTitle by remember { mutableStateOf("") }

    val openCount = tasks.count { !it.isDone }
    val doneCount = tasks.count { it.isDone }

    WarmScreenShell(
        greetTop = "Repair",
        greetSub = "checklist",
        topIcon1 = Icons.AutoMirrored.Rounded.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = Icons.Rounded.Add,
        topIcon2Desc = "Add Task",
        onTopIcon2 = {
            if (newTaskTitle.isNotBlank()) {
                vm.addRepairTask(newTaskTitle, "Added from checklist")
                newTaskTitle = ""
            }
        }
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(18.dp), color = colors.bento) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Open Issues", fontSize = 11.sp, color = colors.inkSecondary)
                    Text("$openCount", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                    Text(if (openCount == 0) "All clear" else "Needs attention", fontSize = 10.sp, color = colors.inkSecondary)
                }
            }
            Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(18.dp), color = colors.bento) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Completed", fontSize = 11.sp, color = colors.inkSecondary)
                    Text("$doneCount", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    Text(if (doneCount == 0) "None yet" else "Done", fontSize = 10.sp, color = colors.inkSecondary)
                }
            }
        }

        OutlinedTextField(
            value = newTaskTitle,
            onValueChange = { newTaskTitle = it },
            placeholder = { Text("Add repair task (e.g. Clutch cable lube)...", fontSize = 12.sp) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.bento,
                unfocusedContainerColor = colors.bento,
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = colors.inkPrimary,
                unfocusedTextColor = colors.inkPrimary,
                focusedPlaceholderColor = colors.inkSecondary,
                unfocusedPlaceholderColor = colors.inkSecondary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        tasks.forEach { task ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { vm.toggleRepairTask(task.id) },
                shape = RoundedCornerShape(16.dp),
                color = colors.card,
                border = BorderStroke(1.dp, colors.strokeSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (task.isDone) colors.accent else colors.bento)
                            .border(1.dp, if (task.isDone) colors.accent else colors.strokeSubtle, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (task.isDone) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(15.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (task.isDone) colors.inkMuted else colors.inkPrimary)
                        Text(task.subtitle, fontSize = 11.sp, color = colors.inkSecondary)
                    }
                    Text(
                        text = if (task.isDone) "Remove" else "Done",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (task.isDone) colors.inkMuted else colors.accent,
                        modifier = Modifier.clickable {
                            if (task.isDone) vm.removeRepairTask(task.id) else vm.toggleRepairTask(task.id)
                        }
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable {
                    val title = newTaskTitle.ifBlank { "Check coolant level" }
                    vm.addRepairTask(title, "NS200 maintenance note")
                    newTaskTitle = ""
                },
            shape = RoundedCornerShape(16.dp),
            color = colors.inkPrimary
        ) {
            Box(modifier = Modifier.padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                Text("+ Add Repair Task", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onInkPrimary)
            }
        }
    }
}
