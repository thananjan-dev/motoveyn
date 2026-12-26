package com.motoveyn.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motoveyn.app.model.FuelGaugeEstimate
import com.motoveyn.app.model.ServiceType
import com.motoveyn.app.ui.components.MatchFuelBarsSheetContent
import com.motoveyn.app.ui.components.Ns200FuelClusterCard
import com.motoveyn.app.ui.theme.LocalMotoveynColors
import com.motoveyn.app.ui.theme.MotoveynTheme

private val sampleActiveEstimate = FuelGaugeEstimate(
    hasBaseline = true,
    bars = 5,
    remainingLiters = 7.5,
    dteKm = 315,
    effectiveMileageKmPerL = 42.0,
    usesRealMileage = true,
    isReserve = false,
    isFreshlySynced = false,
    syncedByRefuel = true,
    kmSinceAnchor = 189,
    anchorOdoKm = 12_100
)

private val sampleReserveEstimate = FuelGaugeEstimate(
    hasBaseline = true,
    bars = 1,
    remainingLiters = 1.5,
    dteKm = 63,
    effectiveMileageKmPerL = 42.0,
    usesRealMileage = true,
    isReserve = true,
    isFreshlySynced = false,
    syncedByRefuel = false,
    kmSinceAnchor = 378,
    anchorOdoKm = 12_100
)

private val sampleEmptyEstimate = FuelGaugeEstimate(
    hasBaseline = false,
    bars = 0,
    remainingLiters = 0.0,
    dteKm = 0,
    effectiveMileageKmPerL = 42.0,
    usesRealMileage = false,
    isReserve = false,
    isFreshlySynced = false,
    syncedByRefuel = false,
    kmSinceAnchor = 0,
    anchorOdoKm = -1
)

@Composable
private fun PreviewFrame(darkTheme: Boolean, content: @Composable () -> Unit) {
    MotoveynTheme(darkTheme = darkTheme, dynamicColor = false) {
        val c = LocalMotoveynColors.current
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.canvas)
                .padding(16.dp)
        ) {
            content()
        }
    }
}

@Preview(showBackground = true, widthDp = 412, name = "Fuel Gauge · Dark")
@Composable
fun FuelHeroDarkPreview() {
    PreviewFrame(darkTheme = true) {
        Ns200FuelClusterCard(
            estimate = sampleActiveEstimate,
            tankLiters = 12.0,
            odometerKm = 12_289,
            onStepBars = {},
            onOpenMatchSheet = {},
            onMarkFull = {},
            onLogRefuel = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, name = "Fuel Gauge · Light")
@Composable
fun FuelHeroLightPreview() {
    PreviewFrame(darkTheme = false) {
        Ns200FuelClusterCard(
            estimate = sampleActiveEstimate,
            tankLiters = 12.0,
            odometerKm = 12_289,
            onStepBars = {},
            onOpenMatchSheet = {},
            onMarkFull = {},
            onLogRefuel = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, name = "Fuel Reserve · Dark")
@Composable
fun FuelReserveDarkPreview() {
    PreviewFrame(darkTheme = true) {
        Ns200FuelClusterCard(
            estimate = sampleReserveEstimate,
            tankLiters = 12.0,
            odometerKm = 12_478,
            onStepBars = {},
            onOpenMatchSheet = {},
            onMarkFull = {},
            onLogRefuel = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, name = "Fuel Reserve · Light")
@Composable
fun FuelReserveLightPreview() {
    PreviewFrame(darkTheme = false) {
        Ns200FuelClusterCard(
            estimate = sampleReserveEstimate,
            tankLiters = 12.0,
            odometerKm = 12_478,
            onStepBars = {},
            onOpenMatchSheet = {},
            onMarkFull = {},
            onLogRefuel = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, name = "Fuel Empty · Dark")
@Composable
fun FuelEmptyDarkPreview() {
    PreviewFrame(darkTheme = true) {
        Ns200FuelClusterCard(
            estimate = sampleEmptyEstimate,
            tankLiters = 12.0,
            odometerKm = 12_289,
            onStepBars = {},
            onOpenMatchSheet = {},
            onMarkFull = {},
            onLogRefuel = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, name = "Fuel Empty · Light")
@Composable
fun FuelEmptyLightPreview() {
    PreviewFrame(darkTheme = false) {
        Ns200FuelClusterCard(
            estimate = sampleEmptyEstimate,
            tankLiters = 12.0,
            odometerKm = 12_289,
            onStepBars = {},
            onOpenMatchSheet = {},
            onMarkFull = {},
            onLogRefuel = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, name = "Match Fuel Bars Sheet · Dark")
@Composable
fun MatchFuelBarsSheetDarkPreview() {
    MotoveynTheme(darkTheme = true, dynamicColor = false) {
        MatchFuelBarsSheetContent(
            initialBars = 5,
            tankLiters = 12.0,
            effectiveMileageKmPerL = 42.0,
            onSaveBars = {},
            onSaveLiters = {},
            onDismiss = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, name = "Match Fuel Bars Sheet · Light")
@Composable
fun MatchFuelBarsSheetLightPreview() {
    MotoveynTheme(darkTheme = false, dynamicColor = false) {
        MatchFuelBarsSheetContent(
            initialBars = 5,
            tankLiters = 12.0,
            effectiveMileageKmPerL = 42.0,
            onSaveBars = {},
            onSaveLiters = {},
            onDismiss = {}
        )
    }
}

@Composable
private fun GarageOilPreviewCard() {
    val c = LocalMotoveynColors.current
    val oilInterval = ServiceType.ENGINE_OIL.defaultIntervalKm
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = c.bento
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Pulsar NS200", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.inkPrimary)
                    Text("Engine oil every ${"%,d".format(oilInterval)} km", fontSize = 12.sp, color = c.inkSecondary)
                }
                Text("12,289 km", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Engine oil · 20W-50 (${"%,d".format(oilInterval)} km)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
                    Text("1,400 km left", fontSize = 12.sp, color = c.inkSecondary)
                }
                Box(Modifier.fillMaxWidth().height(6.dp).background(c.strokeSubtle, CircleShape)) {
                    Box(Modifier.fillMaxWidth(0.44f).height(6.dp).background(c.action, CircleShape))
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, name = "Garage Oil Card · Dark")
@Composable
fun GarageOilCardDarkPreview() {
    PreviewFrame(darkTheme = true) { GarageOilPreviewCard() }
}

@Preview(showBackground = true, widthDp = 412, name = "Garage Oil Card · Light")
@Composable
fun GarageOilCardLightPreview() {
    PreviewFrame(darkTheme = false) { GarageOilPreviewCard() }
}

@Preview(showBackground = true, widthDp = 412, fontScale = 1.3f, name = "Fuel Gauge · Dark 1.3x Font")
@Composable
fun FuelHeroDarkFont13Preview() {
    PreviewFrame(darkTheme = true) {
        Ns200FuelClusterCard(
            estimate = sampleActiveEstimate,
            tankLiters = 12.0,
            odometerKm = 12_289,
            onStepBars = {},
            onOpenMatchSheet = {},
            onMarkFull = {},
            onLogRefuel = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 840, heightDp = 412, name = "Fuel Gauge · Landscape Rail")
@Composable
fun FuelHeroLandscapeRailPreview() {
    MotoveynTheme(darkTheme = true, dynamicColor = false) {
        val c = LocalMotoveynColors.current
        Row(modifier = Modifier.background(c.canvas)) {
            com.motoveyn.app.ui.components.MotoveynNavigationRail(
                currentRoute = "fuel",
                onNavigate = {},
                onShortcut = {},
                onSelect = {}
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Ns200FuelClusterCard(
                    estimate = sampleActiveEstimate,
                    tankLiters = 12.0,
                    odometerKm = 12_289,
                    onStepBars = {},
                    onOpenMatchSheet = {},
                    onMarkFull = {},
                    onLogRefuel = {}
                )
            }
        }
    }
}
