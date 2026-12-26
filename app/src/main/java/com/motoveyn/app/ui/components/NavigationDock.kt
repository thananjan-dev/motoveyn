package com.motoveyn.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.draw.drawBehind
import com.motoveyn.app.model.NavigationShortcut
import com.motoveyn.app.ui.screens.ShortcutEditor
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.displayCutoutPadding
import com.motoveyn.app.ui.theme.LocalMotoveynColors
import com.motoveyn.app.viewmodel.MotoveynViewModel

internal val LocalTabReselection = compositionLocalOf { 0 }

private data class DockTab(val route: String, val title: String, val icon: ImageVector)
private val tabs = listOf(
    DockTab("home", "Home", RideIcons.Home),
    DockTab("fuel", "Fuel", RideIcons.LocalGasStation),
    DockTab("garage", "Garage", RideIcons.Garage),
    DockTab("settings", "Settings", RideIcons.Settings)
)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MotoveynBottomBar(
    currentRoute: String,
    onNavigate: () -> Unit,
    onShortcut: (String) -> Unit,
    onSelect: (String) -> Unit
) {
    val colors = LocalMotoveynColors.current
    val haptics = LocalHapticFeedback.current
    val index = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val select by rememberUpdatedState<(Int) -> Unit> { i ->
        if (i in tabs.indices) {
            if (i != index) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelect(tabs[i].route)
        }
    }
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.widthIn(max = 480.dp).fillMaxWidth()
            .shadow(if (colors.isDark) 2.dp else 4.dp, RoundedCornerShape(38.dp), clip = false)
            .background(colors.dock, RoundedCornerShape(38.dp))
            .pointerInput(index) {
                var dx = 0f
                detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = {
                    if (kotlin.math.abs(dx) >= 32.dp.toPx()) select(index + if (dx < 0) 1 else -1)
                }) { change, delta -> change.consume(); dx += delta }
            }.padding(horizontal = 7.dp, vertical = 7.dp)) {
            val slot = maxWidth / 5
            val reducedMotion = rememberReducedMotion()
            val x by animateDpAsState(
                slot * (if (index < 2) index else index + 1),
                if (reducedMotion) snap() else tween(210, easing = EaseOutSnappy),
                label = "Selected destination"
            )
            Box(Modifier.matchParentSize().offset(x = x)) {
                Box(Modifier.width(slot).fillMaxHeight().background(
                    colors.accentContainer, RoundedCornerShape(30.dp)))
            }
            Row(Modifier.fillMaxWidth().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEachIndexed { i, tab ->
                    if (i == 2) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            IconButton(onClick = onNavigate, modifier = Modifier.offset(y = (-14).dp)
                                .size(slot.coerceIn(48.dp, 54.dp))
                                .drawBehind { drawCircle(colors.canvas, radius = size.minDimension / 2 + 5.dp.toPx()) }
                                .background(colors.action, CircleShape)) {
                                Icon(RideIcons.Navigation, "Navigate", tint = colors.onAction,
                                    modifier = Modifier.size(27.dp))
                            }
                        }
                    }
                    val selected = index == i
                    val shortcut = when (tab.route) {
                        "fuel" -> "Log refuel" to "logrefuel"
                        "garage" -> "Log service" to "service_new/default"
                        else -> null
                    }
                    val tint = if (selected) colors.onAccentContainer else colors.inkSecondary
                    Column(Modifier.weight(1f).heightIn(min = 60.dp).clip(RoundedCornerShape(30.dp))
                        .semantics { this.selected = selected }
                        .combinedClickable(
                            role = Role.Tab,
                            onClick = { select(i) },
                            onLongClickLabel = shortcut?.first,
                            onLongClick = shortcut?.let { action -> { onShortcut(action.second) } }
                        ),
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(tab.icon, null, tint = tint, modifier = Modifier.size(23.dp))
                        Text(tab.title, color = tint, fontSize = 12.sp, lineHeight = 15.sp,
                            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MotoveynNavigationRail(
    currentRoute: String,
    onNavigate: () -> Unit,
    onShortcut: (String) -> Unit,
    onSelect: (String) -> Unit
) {
    val colors = LocalMotoveynColors.current
    val haptics = LocalHapticFeedback.current
    val index = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val select by rememberUpdatedState<(Int) -> Unit> { i ->
        if (i in tabs.indices) {
            if (i != index) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelect(tabs[i].route)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(colors.dock)
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .width(88.dp)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconButton(
            onClick = onNavigate,
            modifier = Modifier
                .size(52.dp)
                .background(colors.action, CircleShape)
        ) {
            Icon(RideIcons.Navigation, "Navigate", tint = colors.onAction, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.weight(1f))
        Column(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabs.forEachIndexed { i, tab ->
                val selected = index == i
                val shortcut = when (tab.route) {
                    "fuel" -> "Log refuel" to "logrefuel"
                    "garage" -> "Log service" to "service_new/default"
                    else -> null
                }
                val tint = if (selected) colors.onAccentContainer else colors.inkSecondary
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (selected) colors.accentContainer else androidx.compose.ui.graphics.Color.Transparent)
                        .semantics { this.selected = selected }
                        .combinedClickable(
                            role = Role.Tab,
                            onClick = { select(i) },
                            onLongClickLabel = shortcut?.first,
                            onLongClick = shortcut?.let { action -> { onShortcut(action.second) } }
                        )
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(tab.icon, null, tint = tint, modifier = Modifier.size(22.dp))
                    Text(
                        tab.title,
                        color = tint,
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutePicker(vm: MotoveynViewModel, dismiss: () -> Unit, openHub: () -> Unit) {
    val colors = LocalMotoveynColors.current
    val recent by vm.recentDestinations.collectAsState()
    var editing by remember { mutableStateOf<NavigationShortcut?>(null) }
    editing?.let { shortcut ->
        ShortcutEditor(vm, shortcut, dismiss)
        return
    }

    fun launch(query: String) {
        val shortcut = NavigationShortcut.fromQuery(query)
        if (shortcut != null && vm.shortcutAddress(shortcut).isBlank()) editing = shortcut
        else {
            dismiss()
            vm.launchExternalNavigation(query)
        }
    }
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = colors.sheet,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Navigate", modifier = Modifier.weight(1f), fontSize = 24.sp,
                    fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                IconButton(
                    onClick = dismiss,
                    modifier = Modifier.size(48.dp).border(1.dp, colors.controlStroke, CircleShape)
                ) { Icon(RideIcons.Close, "Close", tint = colors.inkPrimary) }
            }
            Surface(onClick = openHub, color = colors.bento, shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(RideIcons.Search, null, tint = colors.inkSecondary)
                    Text("Where are you riding?", color = colors.inkSecondary)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Home" to RideIcons.Home, "Work" to RideIcons.Work,
                    "Petrol" to RideIcons.LocalGasStation).forEach { (label, icon) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(colors.bento)
                        .clickable { launch(if (label == "Petrol") "petrol station near me" else label) }
                        .padding(vertical = 15.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(icon, null, tint = colors.accent)
                        Text(label, color = colors.inkPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (recent.isNotEmpty()) SectionTitle("Recent destinations")
            recent.take(4).forEach { item ->
                MinimalListCard(icon = RideIcons.History, title = item.name, subtitle = "",
                    onClick = { launch(item.name) })
            }
            TextButton(onClick = openHub) { Text("All destinations and shortcuts") }
        }
    }
}
