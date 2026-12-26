package com.motoveyn.app.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motoveyn.app.model.FuelGaugeEstimate
import com.motoveyn.app.model.NS200_FUEL_BAR_COUNT
import com.motoveyn.app.model.barsForLiters
import com.motoveyn.app.model.litersForBars
import com.motoveyn.app.ui.theme.LocalMotoveynColors
import kotlin.math.roundToInt

private val LITRES_INPUT_REGEX = Regex("[0-9]{0,2}([.][0-9]{0,2})?")

@Composable
fun rememberReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return false
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun Modifier.pressScale(
    enabled: Boolean,
    interactionSource: MutableInteractionSource
): Modifier {
    val reducedMotion = rememberReducedMotion()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) 0.96f else 1f,
        animationSpec = if (reducedMotion) snap() else tween(150, easing = FastOutSlowInEasing),
        label = "pressScale"
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

private enum class FuelStatusKind { RESERVE, SYNCED, ESTIMATED }

/**
 * Authentic 2025 DPMC Pulsar NS200 BS6 8-bar LCD fuel gauge:
 * - 1 wide top-flared chamfered bar (F / Bar 8)
 * - 5 equal vertical rectangular bars (Bars 3..7)
 * - 2 angled lower parallelogram bars (E / Bars 1..2)
 * - Iconic `/` -> `|` -> `\` rail, italic F / E, vertical FUEL legend, and pump glyph.
 */
@Composable
fun Ns200FuelGaugeCanvas(
    bars: Int,
    hasBaseline: Boolean,
    isReserve: Boolean,
    staggerFill: Boolean,
    modifier: Modifier = Modifier,
    onBarSelected: ((Int) -> Unit)? = null
) {
    val colors = LocalMotoveynColors.current
    val reducedMotion = rememberReducedMotion()
    val haptics = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()

    val effectiveBars = if (hasBaseline) bars.coerceIn(0, NS200_FUEL_BAR_COUNT) else 0

    // Reserve blink: 1200ms period (600ms half-cycle), frozen at 1f under reduced motion.
    val pulseAlpha = if (isReserve && hasBaseline && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "reservePulse")
        infinite.animateFloat(
            initialValue = 1f,
            targetValue = 0.32f,
            animationSpec = infiniteRepeatable(
                animation = tween(600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "reserveAlpha"
        ).value
    } else {
        1f
    }

    // Track per-bar fill progress (index 0 = Bar 1 bottom, index 7 = Bar 8 top).
    val barAlphas = Array(NS200_FUEL_BAR_COUNT) { idx ->
        val isLit = idx < effectiveBars
        val target = if (isLit) 1f else 0f
        val delay = if (staggerFill && isLit) idx * 45 else 0
        val duration = if (staggerFill) 140 else 120
        animateFloatAsState(
            targetValue = target,
            animationSpec = if (reducedMotion) snap() else tween(
                durationMillis = duration,
                delayMillis = delay,
                easing = EaseOutSnappy
            ),
            label = "fuelBar$idx"
        ).value
    }

    val density = LocalDensity.current
    val legendFontSize = with(density) { 10.5.dp.toSp() }
    val verticalLegendFontSize = with(density) { 7.5.dp.toSp() }
    val labelF = remember(textMeasurer, colors.lcdMuted, legendFontSize) {
        textMeasurer.measure(
            text = "F",
            style = TextStyle(
                color = colors.lcdMuted,
                fontSize = legendFontSize,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                fontFamily = FontFamily.SansSerif
            )
        )
    }
    val labelE = remember(textMeasurer, colors.lcdMuted, colors.lcdAlert, isReserve, hasBaseline, legendFontSize) {
        textMeasurer.measure(
            text = "E",
            style = TextStyle(
                color = if (isReserve && hasBaseline) colors.lcdAlert else colors.lcdMuted,
                fontSize = legendFontSize,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                fontFamily = FontFamily.SansSerif
            )
        )
    }
    val labelFuel = remember(textMeasurer, colors.lcdMuted, verticalLegendFontSize) {
        textMeasurer.measure(
            text = "FUEL",
            style = TextStyle(
                color = colors.lcdMuted,
                fontSize = verticalLegendFontSize,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
                fontFamily = FontFamily.SansSerif
            )
        )
    }

    val interactiveModifier = if (onBarSelected != null) {
        modifier
            .pointerInput(onBarSelected) {
                detectTapGestures { offset ->
                    val fracY = (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                    val selected = when {
                        fracY >= 0.90f -> 0
                        else -> {
                            val normalized = 1f - (fracY / 0.90f)
                            (normalized * NS200_FUEL_BAR_COUNT).roundToInt().coerceIn(0, NS200_FUEL_BAR_COUNT)
                        }
                    }
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBarSelected(selected)
                }
            }
            .semantics {
                contentDescription = "NS200 8-bar fuel gauge, $effectiveBars of $NS200_FUEL_BAR_COUNT bars lit. Tap a level to match."
            }
    } else {
        modifier.semantics {
            contentDescription = if (hasBaseline) {
                "NS200 fuel gauge showing $effectiveBars of $NS200_FUEL_BAR_COUNT bars"
            } else {
                "NS200 fuel gauge not set yet"
            }
        }
    }

    Canvas(modifier = interactiveModifier) {
        // Virtual coordinate system 98 x 116 mapped with aspect-safe scaling.
        val vw = 98f
        val vh = 116f
        val s = minOf(size.width / vw, size.height / vh)
        val ox = (size.width - vw * s) * 0.5f
        val oy = (size.height - vh * s) * 0.5f

        fun px(x: Float) = ox + x * s
        fun py(y: Float) = oy + y * s

        // Iconic `/` -> `|` -> `\` spine rail
        val railPath = Path().apply {
            moveTo(px(34f), py(8f))
            lineTo(px(27f), py(20f))
            lineTo(px(27f), py(73f))
            lineTo(px(38f), py(95.5f))
        }
        drawPath(
            path = railPath,
            color = colors.lcdRail,
            style = Stroke(width = 2.2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Italic F (top left) & E (bottom left)
        drawText(
            textLayoutResult = labelF,
            topLeft = Offset(px(14f), py(5f))
        )
        drawText(
            textLayoutResult = labelE,
            topLeft = Offset(px(15f), py(72.5f))
        )

        // Vertical FUEL legend along the middle rail
        val fuelCx = px(15f)
        val fuelCy = py(44f)
        rotate(degrees = -90f, pivot = Offset(fuelCx, fuelCy)) {
            drawText(
                textLayoutResult = labelFuel,
                topLeft = Offset(
                    fuelCx - labelFuel.size.width * 0.5f,
                    fuelCy - labelFuel.size.height * 0.5f
                )
            )
        }

        // Fuel pump icon at bottom-left
        val pumpColor = if (isReserve && hasBaseline) {
            colors.lcdAlert.copy(alpha = pulseAlpha)
        } else {
            colors.lcdMuted
        }
        val pumpStroke = Stroke(width = 1.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = pumpColor,
            topLeft = Offset(px(10f), py(94f)),
            size = Size(10f * s, 12.5f * s),
            cornerRadius = CornerRadius(1.5f * s, 1.5f * s),
            style = pumpStroke
        )
        drawLine(
            color = pumpColor,
            start = Offset(px(12f), py(98.5f)),
            end = Offset(px(18f), py(98.5f)),
            strokeWidth = 1.4f * s,
            cap = StrokeCap.Round
        )
        // Hose & nozzle
        val hose = Path().apply {
            moveTo(px(20f), py(98.5f))
            lineTo(px(22.5f), py(98.5f))
            lineTo(px(23.5f), py(103.5f))
            lineTo(px(23.5f), py(97f))
            lineTo(px(21.5f), py(94.5f))
        }
        drawPath(hose, color = pumpColor, style = pumpStroke)

        // Base tick next to rail
        drawLine(
            color = colors.lcdRail,
            start = Offset(px(28f), py(102.5f)),
            end = Offset(px(79f), py(102.5f)),
            strokeWidth = 1.4f * s,
            cap = StrokeCap.Round
        )

        // Build exact 8 NS200 BS6 segments (idx 0 = bottom Bar 1, idx 7 = top Bar 8)
        fun segPath(idx: Int): Path = Path().apply {
            when (idx) {
                // Bar 1 (E): lower angled parallelogram
                0 -> {
                    moveTo(px(39f), py(87f))
                    lineTo(px(71f), py(87f))
                    lineTo(px(75.5f), py(95.5f))
                    lineTo(px(43.5f), py(95.5f))
                    close()
                }
                // Bar 2: second angled parallelogram following the lower `\` rail
                1 -> {
                    moveTo(px(34.5f), py(75.8f))
                    lineTo(px(66.5f), py(75.8f))
                    lineTo(px(70f), py(83.8f))
                    lineTo(px(38f), py(83.8f))
                    close()
                }
                // Bars 3..7: five equal horizontal rectangular bars (uniform 3.2u gap)
                in 2..6 -> {
                    val topY = 64.5f - (idx - 2) * 11.2f
                    val botY = topY + 8.0f
                    moveTo(px(33f), py(topY))
                    lineTo(px(67f), py(topY))
                    lineTo(px(67f), py(botY))
                    lineTo(px(33f), py(botY))
                    close()
                }
                // Bar 8 (F): wide top-flared chamfered bar
                else -> {
                    moveTo(px(40f), py(8f))
                    lineTo(px(88f), py(8f))
                    lineTo(px(81.5f), py(16.5f))
                    lineTo(px(34.5f), py(16.5f))
                    close()
                }
            }
        }

        for (idx in 0 until NS200_FUEL_BAR_COUNT) {
            val path = segPath(idx)
            // Always draw ghost unlit LCD track underneath for authentic segmented hardware look.
            drawPath(path = path, color = colors.lcdGhost)

            val anim = barAlphas[idx]
            if (anim > 0.01f) {
                val baseColor = when {
                    isReserve && idx == 0 -> colors.lcdAlert.copy(alpha = anim * pulseAlpha)
                    else -> colors.lcdLit.copy(alpha = anim)
                }
                drawPath(path = path, color = baseColor)
            }
        }
    }
}

@Composable
fun Ns200FuelClusterCard(
    estimate: FuelGaugeEstimate,
    tankLiters: Double,
    odometerKm: Int,
    onStepBars: (Int) -> Unit,
    onOpenMatchSheet: () -> Unit,
    onMarkFull: () -> Unit,
    onLogRefuel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMotoveynColors.current
    val reducedMotion = rememberReducedMotion()
    var staggerFill by remember { mutableStateOf(true) }

    // Detect jumps upward to full (e.g. Mark full / Refuel auto-sync) to trigger 45ms bottom-up stagger.
    var previousBars by remember { mutableIntStateOf(estimate.bars) }
    LaunchedEffect(estimate.bars, estimate.syncedByRefuel) {
        staggerFill = estimate.bars > previousBars + 1 || (estimate.syncedByRefuel && estimate.isFreshlySynced)
        previousBars = estimate.bars
    }

    val statusKind = when {
        estimate.isReserve -> FuelStatusKind.RESERVE
        estimate.isFreshlySynced -> FuelStatusKind.SYNCED
        else -> FuelStatusKind.ESTIMATED
    }

    val lcdBorder = if (estimate.isReserve) colors.lcdAlertDivider else colors.lcdDivider

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.bento
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!estimate.hasBaseline) {
                // First-run empty state
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NS200 fuel gauge",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkPrimary
                    )
                    StatusPill(
                        text = "NOT SET",
                        container = colors.neutralContainer,
                        content = colors.onNeutralContainer
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.lcdGlass)
                        .border(1.dp, colors.lcdDivider, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Ns200FuelGaugeCanvas(
                            bars = 0,
                            hasBaseline = false,
                            isReserve = false,
                            staggerFill = false,
                            modifier = Modifier
                                .width(92.dp)
                                .height(108.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Set your starting fuel",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.lcdLit
                            )
                            Text(
                                text = "Look at your bike cluster and match the lit bars (0 to 8), or log your first refuel.",
                                fontSize = 12.sp,
                                color = colors.lcdMuted,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val primaryInt = remember { MutableInteractionSource() }
                    val secondaryInt = remember { MutableInteractionSource() }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .pressScale(true, primaryInt)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = primaryInt,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = onOpenMatchSheet
                            ),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.action
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                            Text(
                                text = "Match fuel bars",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onAction,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .pressScale(true, secondaryInt)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = secondaryInt,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = onLogRefuel
                            ),
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, colors.controlStroke)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                            Text(
                                text = "Log first refuel",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                // Active / Synced / Reserve state
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NS200 fuel gauge",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkPrimary
                    )
                    AnimatedContent(
                        targetState = statusKind,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                (fadeIn(tween(150)) + scaleIn(
                                    initialScale = 0.25f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = 420f
                                    )
                                )) togetherWith (fadeOut(tween(120)) + scaleOut(targetScale = 0.85f))
                            }
                        },
                        label = "fuelStatusPill"
                    ) { kind ->
                        when (kind) {
                            FuelStatusKind.RESERVE -> StatusPill(
                                text = "RESERVE",
                                container = colors.errorContainer,
                                content = colors.onErrorContainer
                            )
                            FuelStatusKind.SYNCED -> StatusPill(
                                text = "SYNCED",
                                container = colors.okContainer,
                                content = colors.onOkContainer
                            )
                            FuelStatusKind.ESTIMATED -> StatusPill(
                                text = "ESTIMATED",
                                container = colors.infoContainer,
                                content = colors.onInfoContainer
                            )
                        }
                    }
                }

                // Concentric 12dp LCD well inside 20dp bento card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.lcdGlass)
                        .border(1.dp, lcdBorder, RoundedCornerShape(12.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Match fuel bars",
                            onClick = onOpenMatchSheet
                        )
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Ns200FuelGaugeCanvas(
                            bars = estimate.bars,
                            hasBaseline = true,
                            isReserve = estimate.isReserve,
                            staggerFill = staggerFill,
                            modifier = Modifier
                                .width(92.dp)
                                .height(110.dp)
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AnimatedContent(
                                targetState = estimate.bars,
                                transitionSpec = {
                                    val dir = if (targetState >= initialState) -1 else 1
                                    if (reducedMotion) {
                                        fadeIn(snap()) togetherWith fadeOut(snap())
                                    } else {
                                        (slideInVertically(tween(150, easing = EaseOutSnappy)) { it / 4 * -dir } +
                                            fadeIn(tween(150))) togetherWith
                                            (slideOutVertically(tween(120, easing = EaseOutSnappy)) { it / 4 * dir } +
                                                fadeOut(tween(120)))
                                    }
                                },
                                label = "barsReadout"
                            ) { barVal ->
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "$barVal",
                                        fontSize = 34.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (estimate.isReserve) colors.lcdAlert else colors.lcdLit,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = "/$NS200_FUEL_BAR_COUNT bars",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.lcdMuted,
                                        modifier = Modifier.padding(bottom = 5.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Fuel left",
                                        fontSize = 12.sp,
                                        color = colors.lcdMuted
                                    )
                                    Text(
                                        text = "${"%.1f".format(estimate.remainingLiters)} L",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.lcdLit,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Est. range",
                                        fontSize = 12.sp,
                                        color = colors.lcdMuted
                                    )
                                    Text(
                                        text = "${estimate.dteKm} km",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (estimate.isReserve) colors.lcdAlert else colors.lcdLit,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            val metaLine = when {
                                estimate.isFreshlySynced && estimate.syncedByRefuel ->
                                    "Synced at ${"%,d".format(estimate.anchorOdoKm)} km"
                                estimate.isFreshlySynced ->
                                    "Matched at ${"%,d".format(estimate.anchorOdoKm)} km"
                                else ->
                                    "${"%,d".format(estimate.kmSinceAnchor)} km since ${"%,d".format(estimate.anchorOdoKm)} km"
                            }
                            Text(
                                text = if (!estimate.usesRealMileage) "$metaLine\n42 km/L est." else metaLine,
                                fontSize = 12.sp,
                                color = colors.lcdMuted,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }

                // Low reserve safety alert (<= 1 bar)
                if (estimate.isReserve) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = colors.errorContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = RideIcons.Warning,
                                contentDescription = null,
                                tint = colors.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Below 3 L reserve. Refuel soon to protect the NS200 fuel pump.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onErrorContainer,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }

                // Inline glove-friendly stepper row (48dp targets)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val minusEnabled = estimate.bars > 0
                    val plusEnabled = estimate.bars < NS200_FUEL_BAR_COUNT
                    val minusInt = remember { MutableInteractionSource() }
                    val plusInt = remember { MutableInteractionSource() }
                    val matchInt = remember { MutableInteractionSource() }

                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .pressScale(minusEnabled, minusInt)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                enabled = minusEnabled,
                                interactionSource = minusInt,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = {
                                    staggerFill = false
                                    onStepBars(-1)
                                }
                            )
                            .semantics { contentDescription = "Decrease fuel bars" },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            if (minusEnabled) colors.controlStroke else colors.strokeSubtle
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = RideIcons.Remove,
                                contentDescription = null,
                                tint = if (minusEnabled) colors.inkPrimary else colors.inkMuted.copy(alpha = 0.45f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .pressScale(true, matchInt)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = matchInt,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = onOpenMatchSheet
                            )
                            .semantics {
                                stateDescription = "${estimate.bars} of $NS200_FUEL_BAR_COUNT bars"
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, colors.controlStroke)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text(
                                text = "${estimate.bars} of $NS200_FUEL_BAR_COUNT bars · Match",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .pressScale(plusEnabled, plusInt)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                enabled = plusEnabled,
                                interactionSource = plusInt,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = {
                                    staggerFill = false
                                    onStepBars(1)
                                }
                            )
                            .semantics { contentDescription = "Increase fuel bars" },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            if (plusEnabled) colors.controlStroke else colors.strokeSubtle
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = RideIcons.Add,
                                contentDescription = null,
                                tint = if (plusEnabled) colors.inkPrimary else colors.inkMuted.copy(alpha = 0.45f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Bottom action row: Log refuel (primary) + Mark full (8/8) / Match bars (secondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val logInt = remember { MutableInteractionSource() }
                    val fullInt = remember { MutableInteractionSource() }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .pressScale(true, logInt)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = logInt,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = onLogRefuel
                            ),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.action
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                            Text(
                                text = "Log refuel",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onAction,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    val isFull = estimate.bars >= NS200_FUEL_BAR_COUNT
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .pressScale(true, fullInt)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = fullInt,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = {
                                    if (isFull) {
                                        onOpenMatchSheet()
                                    } else {
                                        staggerFill = true
                                        onMarkFull()
                                    }
                                }
                            ),
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, colors.controlStroke)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                            Text(
                                text = if (isFull) "Match bars" else "Mark full (8/8)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Tank metadata caption
                Text(
                    text = "${"%.0f".format(tankLiters)} L tank · ${"%,d".format(odometerKm)} km odometer",
                    fontSize = 12.sp,
                    color = colors.inkSecondary
                )
            }
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    container: Color,
    content: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = container
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            color = content,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchFuelBarsSheet(
    initialBars: Int,
    tankLiters: Double,
    effectiveMileageKmPerL: Double,
    onSaveBars: (Int) -> Unit,
    onSaveLiters: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMotoveynColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = colors.sheet,
        scrimColor = Color.Black.copy(alpha = 0.54f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.controlStroke.copy(alpha = 0.7f))
            )
        }
    ) {
        MatchFuelBarsSheetContent(
            initialBars = initialBars,
            tankLiters = tankLiters,
            effectiveMileageKmPerL = effectiveMileageKmPerL,
            onSaveBars = {
                onSaveBars(it)
                onDismiss()
            },
            onSaveLiters = {
                onSaveLiters(it)
                onDismiss()
            },
            onDismiss = onDismiss
        )
    }
}

@Composable
fun MatchFuelBarsSheetContent(
    initialBars: Int,
    tankLiters: Double,
    effectiveMileageKmPerL: Double,
    onSaveBars: (Int) -> Unit,
    onSaveLiters: (Double) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMotoveynColors.current
    val safeTank = tankLiters.coerceAtLeast(1.0)
    var selectedBars by rememberSaveable { mutableIntStateOf(initialBars.coerceIn(0, NS200_FUEL_BAR_COUNT)) }
    var useExactLiters by rememberSaveable { mutableStateOf(false) }
    var litersText by rememberSaveable {
        mutableStateOf("%.1f".format(litersForBars(selectedBars, safeTank)))
    }

    val parsedLiters = litersText.toDoubleOrNull()
    val litersValid = parsedLiters != null && parsedLiters.isFinite() && parsedLiters in 0.0..safeTank
    val previewBars = if (useExactLiters && litersValid) {
        barsForLiters(parsedLiters, safeTank)
    } else {
        selectedBars
    }
    val previewLiters = if (useExactLiters && litersValid) {
        parsedLiters
    } else {
        litersForBars(selectedBars, safeTank)
    }
    val previewDte = (previewLiters * effectiveMileageKmPerL).roundToInt().coerceAtLeast(0)
    val previewReserve = previewBars <= 1

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.sheet)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header with 48dp bordered Close button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Match fuel bars",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                Text(
                    text = "Tap the gauge or pick the lit bars on your bike.",
                    fontSize = 12.sp,
                    color = colors.inkSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .border(1.dp, colors.controlStroke, CircleShape)
            ) {
                Icon(
                    imageVector = RideIcons.Close,
                    contentDescription = "Close",
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Interactive LCD preview well
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.lcdGlass)
                .border(
                    1.dp,
                    if (previewReserve) colors.lcdAlertDivider else colors.lcdDivider,
                    RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Ns200FuelGaugeCanvas(
                    bars = previewBars,
                    hasBaseline = true,
                    isReserve = previewReserve,
                    staggerFill = false,
                    onBarSelected = { bar ->
                        selectedBars = bar
                        if (useExactLiters) {
                            litersText = "%.1f".format(litersForBars(bar, safeTank))
                        }
                    },
                    modifier = Modifier
                        .width(96.dp)
                        .height(114.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$previewBars / $NS200_FUEL_BAR_COUNT bars",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (previewReserve) colors.lcdAlert else colors.lcdLit,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "${"%.1f".format(previewLiters)} L estimated",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.lcdLit
                    )
                    Text(
                        text = "$previewDte km range",
                        fontSize = 13.sp,
                        color = colors.lcdMuted
                    )
                    if (previewReserve) {
                        Text(
                            text = "Reserve zone",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.lcdAlert
                        )
                    }
                }
            }
        }

        if (!useExactLiters) {
            // Roomy 2-row 0..8 chip grid (every chip >= 48dp tall)
            val row1 = listOf(0, 1, 2, 3, 4)
            val row2 = listOf(5, 6, 7, 8)
            Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row1.forEach { bar ->
                        FuelBarChip(
                            bar = bar,
                            selected = selectedBars == bar,
                            onClick = { selectedBars = bar },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row2.forEach { bar ->
                        FuelBarChip(
                            bar = bar,
                            selected = selectedBars == bar,
                            onClick = { selectedBars = bar },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = litersText,
                onValueChange = { if (LITRES_INPUT_REGEX.matches(it)) litersText = it },
                label = { Text("Estimated fuel (litres)") },
                supportingText = {
                    Text(
                        text = if (litersText.isNotEmpty() && !litersValid) {
                            "Enter a value from 0 to ${"%.1f".format(safeTank)} L"
                        } else {
                            "Tank capacity is ${"%.1f".format(safeTank)} L"
                        }
                    )
                },
                isError = litersText.isNotEmpty() && !litersValid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.bento,
                    unfocusedContainerColor = colors.bento,
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.controlStroke,
                    errorBorderColor = colors.onErrorContainer,
                    focusedTextColor = colors.inkPrimary,
                    unfocusedTextColor = colors.inkPrimary,
                    focusedLabelColor = colors.accent,
                    unfocusedLabelColor = colors.inkSecondary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Underlined 44dp mode toggle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) {
                    if (!useExactLiters) {
                        litersText = "%.1f".format(litersForBars(selectedBars, safeTank))
                    } else if (litersValid) {
                        selectedBars = barsForLiters(parsedLiters, safeTank)
                    }
                    useExactLiters = !useExactLiters
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (useExactLiters) "Choose bars (0 to 8) instead" else "Enter exact litres instead",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent,
                textDecoration = TextDecoration.Underline
            )
        }

        // Primary Save CTA
        val canSave = !useExactLiters || litersValid
        val saveInt = remember { MutableInteractionSource() }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .pressScale(canSave, saveInt)
                .clip(RoundedCornerShape(14.dp))
                .clickable(
                    enabled = canSave,
                    interactionSource = saveInt,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = {
                        if (useExactLiters && parsedLiters != null) {
                            onSaveLiters(parsedLiters)
                        } else {
                            onSaveBars(selectedBars)
                        }
                    }
                ),
            shape = RoundedCornerShape(14.dp),
            color = if (canSave) colors.action else colors.neutralContainer
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 14.dp)) {
                Text(
                    text = if (useExactLiters && litersValid) {
                        "Save ${"%.1f".format(parsedLiters)} L"
                    } else {
                        "Save $selectedBars ${if (selectedBars == 1) "bar" else "bars"}"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (canSave) colors.onAction else colors.onNeutralContainer
                )
            }
        }
    }
}

@Composable
private fun FuelBarChip(
    bar: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMotoveynColors.current
    val interaction = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .pressScale(true, interaction)
            .clip(RoundedCornerShape(12.dp))
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics {
                contentDescription = "$bar of $NS200_FUEL_BAR_COUNT bars"
            },
        shape = RoundedCornerShape(12.dp),
        color = if (selected) colors.accent else Color.Transparent,
        border = if (selected) null else BorderStroke(1.dp, colors.controlStroke)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = bar.toString(),
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) colors.onAccent else colors.inkPrimary,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
