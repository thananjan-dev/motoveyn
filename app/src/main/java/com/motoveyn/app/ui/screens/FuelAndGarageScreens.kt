package com.motoveyn.app.ui.screens

import com.motoveyn.app.ui.components.RideIcons
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.motoveyn.app.ui.components.Metric
import com.motoveyn.app.ui.components.SectionTitle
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
import com.motoveyn.app.model.NS200_FUEL_BAR_COUNT
import com.motoveyn.app.model.applyRefuelToSettings
import com.motoveyn.app.model.estimateFuelGauge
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
import com.motoveyn.app.ui.components.EaseOutSnappy
import com.motoveyn.app.ui.components.MatchFuelBarsSheet
import com.motoveyn.app.ui.components.MinimalListCard
import com.motoveyn.app.ui.components.MotoveynToggleRow
import com.motoveyn.app.ui.components.Ns200FuelClusterCard
import com.motoveyn.app.ui.components.WarmScreenShell
import com.motoveyn.app.ui.components.pressScale
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.Role
import com.motoveyn.app.ui.theme.LocalMotoveynColors
import com.motoveyn.app.viewmodel.MotoveynViewModel
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Screen 03: Fuel & Efficiency (Live USD / LKR / INR formatting + staggered bar chart).
 */
private val AppSettingsState.litrePrice: Double
    get() = if (currency == CurrencyOption.LKR) petrolPriceLkr else currency.defaultPetrolPrice

private val PRICE_INPUT_REGEX = Regex("[0-9]{0,5}([.][0-9]{0,2})?")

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
                    onValueChange = { if (PRICE_INPUT_REGEX.matches(it)) value = it },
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
    val sorted = remember(entries, sortMode) { vm.sortedFuelEntries() }

    val validMpgs = remember(entries) { entries.filter { it.mileageKmPerL > 0 } }
    val avgMpg = remember(validMpgs) { if (validMpgs.isNotEmpty()) validMpgs.map { it.mileageKmPerL }.average() else 0.0 }
    val costPerKm = if (avgMpg > 0) settings.litrePrice / avgMpg else 0.0
    val fuelEstimate = remember(settings, entries) { estimateFuelGauge(settings, entries) }

    var showMatchSheet by rememberSaveable { mutableStateOf(false) }
    var showSortChips by rememberSaveable { mutableStateOf(false) }
    var animateBars by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateBars = true }

    if (showMatchSheet) {
        MatchFuelBarsSheet(
            initialBars = if (fuelEstimate.hasBaseline) fuelEstimate.bars else 4,
            tankLiters = settings.tankLiters,
            effectiveMileageKmPerL = fuelEstimate.effectiveMileageKmPerL,
            onSaveBars = vm::setFuelBarBaseline,
            onSaveLiters = vm::setFuelLitersBaseline,
            onDismiss = { showMatchSheet = false }
        )
    }

    WarmScreenShell(
        title = "Fuel",
        root = true
    ) {
        Ns200FuelClusterCard(
            estimate = fuelEstimate,
            tankLiters = settings.tankLiters,
            odometerKm = settings.odometerKm,
            onStepBars = vm::stepFuelBars,
            onOpenMatchSheet = { showMatchSheet = true },
            onMarkFull = vm::markFullTankNow,
            onLogRefuel = { onNavigate("logrefuel") }
        )

        // Animated 6-Refuel Bar Chart Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.bento
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Metric("Average mileage", if (avgMpg > 0) "%.1f km/L".format(avgMpg) else "--")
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
                        fontSize = 12.sp,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    val maxVal = chartEntries.maxOfOrNull { it.mileageKmPerL } ?: 40.0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 116.dp),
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
                                else -> colors.accent.copy(alpha = 0.4f)
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("%.1f".format(item.mileageKmPerL), fontSize = 12.sp, color = colors.inkPrimary)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height(animHeight.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(barColor)
                                )
                                Text(
                                    text = item.dateLabel.split(" ").take(2).joinToString(" "),
                                    fontSize = 11.sp,
                                    color = colors.inkSecondary
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Metric("Cost per km", if (costPerKm > 0) settings.currency.formatPerKm(costPerKm) else "--", Modifier.weight(1f))
                    if (settings.currency == CurrencyOption.LKR) PetrolPrice(settings, vm::setPetrolPrice)
                    else AccentPill(text = "${settings.currency.code} · ${settings.currency.formatAmount(settings.litrePrice)} / L",
                        onClick = { onNavigate("settings") })
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Recent refuels (${sortMode.label})", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { showSortChips = !showSortChips }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (showSortChips) "Done" else "Sort",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent
                )
            }
        }

        if (showSortChips) {
            val row1 = listOf(FuelSortMode.NEWEST, FuelSortMode.OLDEST, FuelSortMode.ODOMETER)
            val row2 = listOf(FuelSortMode.EXPENSE, FuelSortMode.EFFICIENCY)
            Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row1.forEach { m ->
                        val sel = sortMode == m
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .selectable(selected = sel, role = Role.RadioButton) { vm.setFuelSortMode(m) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (sel) colors.accent else Color.Transparent,
                            border = if (sel) null else BorderStroke(1.dp, colors.controlStroke)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                                Text(m.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (sel) colors.onAccent else colors.inkPrimary)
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
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .selectable(selected = sel, role = Role.RadioButton) { vm.setFuelSortMode(m) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (sel) colors.accent else Color.Transparent,
                            border = if (sel) null else BorderStroke(1.dp, colors.controlStroke)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                                Text(m.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (sel) colors.onAccent else colors.inkPrimary)
                            }
                        }
                    }
                }
            }
        }

        if (sorted.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onNavigate("logrefuel") },
                shape = RoundedCornerShape(18.dp),
                color = colors.bento
            ) {
                Text(
                    "No refuels logged yet. Tap Log refuel to record your first fill.",
                    fontSize = 13.sp,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            sorted.forEach { item ->
                MinimalListCard(
                    title = item.dateLabel,
                    subtitle = "${"%.1f".format(item.liters)} L · ${"%,d".format(item.odometerKm)} km · " +
                        if (item.mileageKmPerL > 0) "${"%.1f".format(item.mileageKmPerL)} km/L" else "Baseline",
                    trailingText = settings.currency.formatAmount(item.expense)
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
    val entries by vm.fuelEntries.collectAsState()

    var refuelDate by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var litersText by rememberSaveable { mutableStateOf("10.0") }
    var manualExpense by rememberSaveable { mutableStateOf<String?>(null) }
    val expenseText = manualExpense ?: litersText.toDoubleOrNull()?.let { it * settings.litrePrice }
        ?.takeIf { it.isFinite() }?.priceText().orEmpty()
    var odoText by rememberSaveable { mutableStateOf("${settings.odometerKm}") }
    var isFullTank by rememberSaveable { mutableStateOf(true) }

    val parsedLitres = litersText.toDoubleOrNull()
    val parsedOdo = odoText.toIntOrNull()
    val currentEstimate = remember(settings, entries) { estimateFuelGauge(settings, entries) }
    val previewAfterSave = remember(settings, entries, parsedLitres, parsedOdo, isFullTank) {
        if (parsedLitres != null && parsedLitres > 0.0 && parsedOdo != null && parsedOdo > 0) {
            val nextSettings = applyRefuelToSettings(settings, entries, parsedLitres, parsedOdo, isFullTank)
            estimateFuelGauge(nextSettings, entries)
        } else {
            null
        }
    }

    fun saveRefuel() {
        val litres = litersText.toDoubleOrNull()
        val expense = expenseText.toDoubleOrNull()
        val odo = odoText.toIntOrNull()
        if (litres == null || !litres.isFinite() || litres <= 0 || expense == null || !expense.isFinite() || expense < 0) {
            vm.postBanner("Enter valid litres and expense")
            return
        }
        if (odo == null || odo <= 0) {
            vm.postBanner("Enter a valid odometer reading")
            return
        }
        if (vm.addFuelEntry(
                refuelDate = refuelDate,
                liters = litres,
                expense = expense,
                odometerKm = odo,
                isFullTank = isFullTank
            )
        ) {
            onBack()
        }
    }

    WarmScreenShell(
        title = "Log refuel",
        topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = RideIcons.Check,
        topIcon2Desc = "Save",
        onTopIcon2 = ::saveRefuel
    ) {
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.bento,
            unfocusedContainerColor = colors.bento,
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.controlStroke,
            errorBorderColor = colors.onErrorContainer,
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = expenseText,
                onValueChange = { manualExpense = it },
                label = { Text("Expense (${settings.currency.symbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = odoText,
            onValueChange = { odoText = it.filter(Char::isDigit) },
            label = { Text("Odometer Reading (km)") },
            supportingText = {
                Text(
                    text = if (parsedOdo != null && parsedOdo > 0 && parsedOdo < settings.odometerKm) {
                        "Earlier than current odometer (${"%,d".format(settings.odometerKm)} km). Saved as past refuel."
                    } else {
                        "Must be at or above ${"%,d".format(settings.odometerKm)} km to sync today's gauge."
                    }
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = odoText.isNotEmpty() && (odoText.toIntOrNull()?.let { it <= 0 } ?: true),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        // Auto-sync fuel gauge card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.bento
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MotoveynToggleRow(
                    title = "Full tank (set to 8/8 bars)",
                    subtitle = if (isFullTank) {
                        "Resets your fuel gauge to full on save"
                    } else {
                        "Partial fill adds litres onto your current estimate"
                    },
                    checked = isFullTank,
                    onCheckedChange = { isFullTank = it }
                )

                val isPastRefuel = parsedOdo != null && parsedOdo > 0 && parsedOdo < settings.odometerKm
                val previewText = when {
                    isPastRefuel -> "Past refuel · History updated without changing today's gauge"
                    previewAfterSave != null -> {
                        val beforeLabel = if (currentEstimate.hasBaseline) "${currentEstimate.bars}/$NS200_FUEL_BAR_COUNT" else "unset"
                        "Sync preview · $beforeLabel \u2192 ${previewAfterSave.bars}/$NS200_FUEL_BAR_COUNT bars · " +
                            "${"%.1f".format(previewAfterSave.remainingLiters)} L · ${previewAfterSave.dteKm} km"
                    }
                    else -> "Enter litres and odometer to preview gauge sync"
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isPastRefuel) colors.neutralContainer else colors.okContainer
                ) {
                    Text(
                        text = previewText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isPastRefuel) colors.onNeutralContainer else colors.onOkContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }
        }

        val saveInt = remember { MutableInteractionSource() }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .pressScale(true, saveInt)
                .clip(RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = saveInt,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = ::saveRefuel
                ),
            shape = RoundedCornerShape(16.dp),
            color = colors.action
        ) {
            Box(modifier = Modifier.padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                Text("Save refuel", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onAction)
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
    val chainSet = settings.lastChainLubeOdoKm >= 0
    val oilSet = settings.lastEngineOilOdoKm >= 0
    val airSet = settings.lastAirFilterOdoKm >= 0

    val oilInterval = ServiceType.ENGINE_OIL.defaultIntervalKm
    val chainPct = if (chainSet) (settings.chainLubeKmSince / 500f).coerceIn(0f, 1f) else 0f
    val oilPct = if (oilSet) (settings.engineOilKmSince / oilInterval.toFloat()).coerceIn(0f, 1f) else 0f
    val airPct = if (airSet) (settings.airFilterKmSince / 10000f).coerceIn(0f, 1f) else 0f

    val chainRem = (500 - settings.chainLubeKmSince).coerceAtLeast(0)
    val oilRem = (oilInterval - settings.engineOilKmSince).coerceAtLeast(0)
    val airRem = (10000 - settings.airFilterKmSince).coerceAtLeast(0)

    WarmScreenShell(
        title = "Garage", root = true,
        topIcon2 = RideIcons.Add,
        topIcon2Desc = "Log service",
        onTopIcon2 = { onNavigate("service_new/default") }
    ) {
        val tasks by vm.repairTasks.collectAsState()
        Column(Modifier.fillMaxWidth().background(colors.bento, RoundedCornerShape(20.dp)).padding(16.dp)) {
            Row(Modifier.fillMaxWidth().clickable { onNavigate("bike_setup") }.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Pulsar NS200", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    Text(if (settings.purchaseDate.isBlank()) "Bike setup" else "Bought ${settings.purchaseDate}",
                        fontSize = 12.sp, color = colors.inkSecondary)
                }
                Text("${"%,d".format(settings.odometerKm)} km", color = colors.inkPrimary, fontWeight = FontWeight.SemiBold)
            }
            MaintenanceProgress("Chain lubrication", chainSet, chainRem, chainPct) { onNavigate("service_new/CHAIN_LUBE") }
            MaintenanceProgress("Engine oil · 20W-50 (${"%,d".format(oilInterval)} km)", oilSet, oilRem, oilPct) { onNavigate("service_new/ENGINE_OIL") }
            MaintenanceProgress("Air filter", airSet, airRem, airPct) { onNavigate("service_new/AIR_FILTER") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween) {
            SectionTitle("Maintenance")
            TextButton(onClick = { onNavigate("service_new/default") }) { Text("Log service") }
        }
        MinimalListCard(RideIcons.Build, title = "Service history",
            subtitle = serviceRecords.firstOrNull()?.let { "Last service · ${it.dateLabel}" } ?: "No records yet",
            trailingText = if (serviceRecords.size == 1) "1 entry" else "${serviceRecords.size} entries", onClick = { onNavigate("history") })
        MinimalListCard(RideIcons.Check, title = "Repair checklist", subtitle = "",
            trailingText = "${tasks.count { !it.isDone }} open", onClick = { onNavigate("repairs") })
        SectionTitle("Bike records")
        MinimalListCard(RideIcons.Route, title = "Ride history", subtitle = "",
            trailingText = if (rides.size == 1) "1 ride" else "${rides.size} rides", onClick = { onNavigate("rides") })
        MinimalListCard(RideIcons.Lock, title = "Document vault", subtitle = "",
            trailingText = if (docs.size == 1) "1 file" else "${docs.size} files", onClick = { onNavigate("vault") })
        MinimalListCard(RideIcons.MenuBook, title = "Owner’s manual", subtitle = "",
            onClick = { onNavigate("manual") })
        MinimalListCard(RideIcons.Warning, title = "Status & SOS", subtitle = "",
            onClick = { onNavigate("emergency") })
        SectionTitle("Service reminders")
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

    }
}

@Composable
private fun MaintenanceProgress(title: String, known: Boolean, remaining: Int, progress: Float, onClick: () -> Unit) {
    val c = LocalMotoveynColors.current
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 49.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, Modifier.weight(1f), color = c.inkPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(if (!known) "Set up" else if (remaining == 0) "Due now" else "${"%,d".format(remaining)} km left",
                color = c.inkSecondary, fontSize = 12.sp)
        }
        Box(Modifier.fillMaxWidth().height(6.dp).background(c.strokeSubtle, CircleShape)) {
            Box(Modifier.fillMaxWidth(progress).height(6.dp).background(c.action, CircleShape))
        }
    }
}

@Composable
fun RideHistoryScreen(vm: MotoveynViewModel, onBack: () -> Unit) {
    val colors = LocalMotoveynColors.current
    val settings by vm.settings.collectAsState()
    val rides by vm.rideTrips.collectAsState()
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

    WarmScreenShell(title = "Ride history", topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back", onTopIcon1 = onBack, topIcon2 = RideIcons.Check,
        topIcon2Desc = "Done", onTopIcon2 = onBack) {
        Column(Modifier.fillMaxWidth().background(colors.bento, RoundedCornerShape(20.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Metric("Recorded distance", "%,.1f km".format(rides.sumOf { it.distanceKm }))
            val minutes = rides.sumOf { it.durationMin }
            Row {
                Metric("Rides", rides.size.toString(), Modifier.weight(1f))
                Metric("Time riding", "${minutes / 60} h ${minutes % 60} min", Modifier.weight(1f))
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
            Text("Recorded rides", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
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
            rides.forEach { ride ->
                MinimalListCard(
                    title = "${"%.1f".format(ride.distanceKm)} km · ${ride.durationMin} min",
                    subtitle = "${ride.dateLabel} · Avg ${ride.avgSpeedKmh.toInt()} · Top ${ride.topSpeedKmh.toInt()} km/h",
                    trailingText = "Delete",
                    onClick = { pendingDelete = ride }
                )
            }
        }

    }
}

@Composable
fun ServiceHistoryScreen(vm: MotoveynViewModel, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val records by vm.serviceRecords.collectAsState()
    WarmScreenShell(title = "Service history", topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back", onTopIcon1 = onBack, topIcon2 = RideIcons.Add,
        topIcon2Desc = "Log service", onTopIcon2 = { onNavigate("service_new/default") }) {
        settings.nextService(records)?.let { next ->
            Metric("Next service", next.type.label)
            Text(if (next.remainingKm < 0) "${-next.remainingKm} km overdue" else "${next.remainingKm} km remaining",
                color = LocalMotoveynColors.current.inkSecondary)
        }
        SectionTitle("Service records")
        if (records.isEmpty()) Text("Tap + to log your first service.", color = LocalMotoveynColors.current.inkSecondary)
        records.forEach { rec ->
            MinimalListCard(iconText = rec.type.shortCode, title = rec.type.label,
                subtitle = "${rec.dateLabel} · ${rec.odometerKm} km" + if (rec.notes.isBlank()) "" else " · ${rec.notes}",
                trailingText = if (rec.cost > 0) settings.currency.formatAmount(rec.cost) else "Edit",
                onClick = { onNavigate("service_edit/${rec.id}") })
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
    fun saveService() {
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
    WarmScreenShell(
        title = if (editId != null) "Edit service" else "Log service",
        topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = RideIcons.Check,
        topIcon2Desc = "Save service",
        onTopIcon2 = ::saveService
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
        Surface(onClick = ::saveService, color = colors.action, shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                Text(if (editId == null) "Save service" else "Save changes", color = colors.onAction, fontWeight = FontWeight.Bold)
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
                            Icon(RideIcons.Edit, contentDescription = "Edit ${rec.type.label}", tint = colors.inkSecondary)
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
        var expiryDateStr by rememberSaveable(editingId, uri?.toString()) {
            mutableStateOf(
                existing?.expiryEpochMs?.takeIf { it > 0L }?.let {
                    Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toString()
                }.orEmpty()
            )
        }
        var confirmRemove by rememberSaveable(editingId) { mutableStateOf(false) }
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
            confirmRemove = false
            editingId = null
            pendingUri = null
        }
        if (confirmRemove && existing != null) {
            AlertDialog(
                onDismissRequest = { confirmRemove = false },
                title = { Text("Remove document?") },
                text = { Text("Remove '${existing.title}' from the Document Vault? Any backup copy stored inside Motoveyn will also be deleted.") },
                confirmButton = {
                    TextButton(onClick = {
                        vm.removeVaultDocument(existing.id)
                        dismiss()
                    }) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmRemove = false }) { Text("Cancel") }
                }
            )
        } else {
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
                        GarageDateField("Expiry date", expiryDateStr, allowClear = true, allowFuture = true) {
                            expiryDateStr = it
                        }
                        if (existing != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TextButton(onClick = { docPicker.launch(arrayOf("application/pdf", "image/*")) }) {
                                    Text(if (uri == null) "Replace file" else "File selected · Change")
                                }
                                TextButton(onClick = { confirmRemove = true }) {
                                    Text("Remove document", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(enabled = !name.isNullOrBlank(), onClick = {
                        val title = name.orEmpty().trim()
                        val expiryMs = if (expiryDateStr.isNotBlank()) {
                            runCatching {
                                LocalDate.parse(expiryDateStr).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                            }.getOrDefault(0L)
                        } else 0L
                        if (existing != null) vm.editVaultDocument(existing.id, title, uri, expiryMs)
                        else if (uri != null) vm.addVaultDocument(title, "Stored locally · Tap to open", uri, expiryMs)
                        dismiss()
                    }) { Text(if (existing == null) "Add" else "Save") }
                },
                dismissButton = { TextButton(onClick = { dismiss() }) { Text("Cancel") } }
            )
        }
    }

    WarmScreenShell(
        title = "Document vault",
        topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = RideIcons.Lock,
        topIcon2Desc = "Backup Vault",
        onTopIcon2 = { onNavigate("backup") }
    ) {
        Column(Modifier.fillMaxWidth().background(colors.bento, RoundedCornerShape(20.dp)).padding(16.dp)) {
            MinimalListCard(RideIcons.Lock, title = if (docs.size == 1) "1 saved document" else "${docs.size} saved documents",
                subtitle = "Encrypted on this phone · AES-256")
            docs.firstOrNull()?.let { Text("Latest · ${it.title}", fontSize = 13.sp, color = colors.inkSecondary) }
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
                            Icon(RideIcons.Edit, contentDescription = "Rename ${doc.title}", tint = colors.inkPrimary)
                        }
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                vm.setDocumentExpiry(doc.id, doc.extendedExpiryByOneYear())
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
                color = colors.action
            ) {
                Box(modifier = Modifier.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                    Text("Add document", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onAction)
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
        title = "Repairs",
        topIcon1 = RideIcons.ArrowBack,
        topIcon1Desc = "Back",
        onTopIcon1 = onBack,
        topIcon2 = RideIcons.Add,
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
                            Icon(RideIcons.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(15.dp))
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
