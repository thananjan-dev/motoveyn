package com.motoveyn.app.ui.screens

import com.motoveyn.app.ui.components.RideIcons
import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motoveyn.app.model.ServiceType
import com.motoveyn.app.ui.components.WarmScreenShell
import com.motoveyn.app.ui.theme.LocalMotoveynColors
import com.motoveyn.app.viewmodel.MotoveynViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun BikeSetupScreen(vm: MotoveynViewModel, firstRun: Boolean, onClose: () -> Unit) {
    val colors = LocalMotoveynColors.current
    val settings by vm.settings.collectAsState()
    val records by vm.serviceRecords.collectAsState()
    var purchase by rememberSaveable { mutableStateOf(settings.purchaseDate) }
    var current by rememberSaveable { mutableStateOf(settings.odometerKm.takeIf { it > 0 }?.toString().orEmpty()) }
    var previous by rememberSaveable { mutableStateOf("") }
    var serviced by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(ServiceType.FULL_SERVICE) }
    val odometer = if (current.isBlank()) settings.odometerKm else current.toIntOrNull()
    val reading = previous.toIntOrNull()
    val error = when {
        odometer == null || odometer < settings.odometerKm -> "Enter at least ${settings.odometerKm} km for the current odometer."
        reading == null && (previous.isNotBlank() || serviced.isNotBlank()) -> "Enter the odometer at the previous service."
        reading != null && reading > odometer -> "The service reading cannot exceed the current odometer."
        reading != null && records.any { it.odometerKm == reading && it.type == type } -> "That service is already in your history."
        else -> null
    }
    fun save() {
        if (error != null || odometer == null) return
        vm.saveBikeSetup(purchase, odometer, reading, type, serviced)
        if (!firstRun) onClose()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .then(if (firstRun) Modifier.navigationBarsPadding() else Modifier)
    ) {
        WarmScreenShell(
            title = "Bike details",
            topIcon1 = if (firstRun) RideIcons.Close else RideIcons.ArrowBack,
            topIcon1Desc = if (firstRun) "Skip setup" else "Back",
            onTopIcon1 = onClose,
            topIcon2 = RideIcons.Check,
            topIcon2Desc = "Save bike details",
            onTopIcon2 = ::save
        ) {
            Text(settings.bikeModel, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = colors.inkPrimary)
            GarageDateField("Purchase date", purchase) { purchase = it }
            KmField("Current odometer (km)", current) { current = it }
            Text("Previous service", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.inkPrimary)
            Text(
                "Optional. Add the last service to start reminders. You can add more records in Garage.",
                color = colors.inkSecondary, fontSize = 13.sp
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ServiceType.NORMAL_SERVICE, ServiceType.FULL_SERVICE).forEach { option ->
                    val selected = option == type
                    Surface(
                        selected = selected, onClick = { type = option }, modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp), color = if (selected) colors.accent else colors.bento
                    ) {
                        Box(Modifier.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                            Text(option.label, color = if (selected) colors.onAccent else colors.inkPrimary, fontSize = 13.sp)
                        }
                    }
                }
            }
            GarageDateField("Service date", serviced) { serviced = it }
            KmField("Odometer at service (km)", previous) { previous = it }
            if (error != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        error,
                        color = colors.onErrorContainer,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
            Surface(
                onClick = ::save, enabled = error == null, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp), color = if (error == null) colors.action else colors.bento
            ) {
                Box(Modifier.padding(15.dp), contentAlignment = Alignment.Center) {
                    Text("Save bike details", fontWeight = FontWeight.Bold,
                        color = if (error == null) colors.onAction else colors.inkSecondary)
                }
            }
            if (firstRun) {
                TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Set up later") }
            }
        }
    }
}

@Composable
private fun KmField(label: String, value: String, onChange: (String) -> Unit) {
    val colors = LocalMotoveynColors.current
    OutlinedTextField(
        value = value, onValueChange = { onChange(it.filter(Char::isDigit)) },
        label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.bento,
            unfocusedContainerColor = colors.bento,
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.controlStroke,
            focusedTextColor = colors.inkPrimary,
            unfocusedTextColor = colors.inkPrimary,
            focusedLabelColor = colors.accent,
            unfocusedLabelColor = colors.inkSecondary
        )
    )
}

@Composable
internal fun GarageDateField(
    label: String,
    value: String,
    allowClear: Boolean = true,
    allowFuture: Boolean = false,
    onChange: (String) -> Unit
) {
    val colors = LocalMotoveynColors.current
    val context = LocalContext.current
    val date = runCatching { LocalDate.parse(value) }.getOrNull()
    val initial = date ?: LocalDate.now()
    Surface(
        onClick = {
            val theme = if (colors.isDark) android.R.style.Theme_Material_Dialog_Alert
                else android.R.style.Theme_Material_Light_Dialog_Alert
            DatePickerDialog(context, theme, { _, year, month, day ->
                onChange(LocalDate.of(year, month + 1, day).toString())
            }, initial.year, initial.monthValue - 1, initial.dayOfMonth).apply {
                if (!allowFuture) datePicker.maxDate = System.currentTimeMillis()
                if (allowClear && date != null) setButton(DatePickerDialog.BUTTON_NEUTRAL, "Clear") { _, _ -> onChange("") }
                show()
            }
        },
        shape = RoundedCornerShape(14.dp), color = colors.bento
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = colors.inkPrimary, fontSize = 14.sp)
            Text(date?.format(DateTimeFormatter.ofPattern("dd MMM yyyy")) ?: "Choose date",
                color = colors.accent, fontSize = 14.sp)
        }
    }
}
