package com.motoveyn.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motoveyn.app.ui.theme.LocalMotoveynColors
import kotlinx.coroutines.delay

val EaseOutSnappy = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * Official Motoveyn NS200 Ribbon Vector + Space Grotesk-style Wordmark with animated entrance.
 * Accent lines and "veyn" automatically tint to the phone's Material You dynamic color.
 */
@Composable
fun MotoveynBrandLogo(
    modifier: Modifier = Modifier,
    animateReveal: Boolean = true,
    showWordmark: Boolean = true,
    bikeWidth: Dp = 180.dp
) {
    val colors = LocalMotoveynColors.current
    val progress = remember { Animatable(if (animateReveal) 0f else 1f) }
    val wordAlpha = remember { Animatable(if (animateReveal) 0f else 1f) }
    val wordY = remember { Animatable(if (animateReveal) 10f else 0f) }

    LaunchedEffect(animateReveal) {
        if (animateReveal) {
            progress.animateTo(1f, tween(420, easing = EaseOutSnappy))
            wordAlpha.animateTo(1f, tween(260, easing = EaseOutSnappy))
            wordY.animateTo(0f, tween(260, easing = EaseOutSnappy))
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val bikeHeight = bikeWidth * (130f / 240f)
        Canvas(
            modifier = Modifier
                .width(bikeWidth)
                .height(bikeHeight)
                .graphicsLayer { alpha = progress.value.coerceIn(0.05f, 1f) }
        ) {
            val sx = size.width / 240f
            val sy = size.height / 130f
            val mainStroke = Stroke(width = 3.8f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val accentStroke = Stroke(width = 4.2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)

            // Upswept NS200 split tail -> seat scoop
            drawPath(
                Path().apply {
                    moveTo(26f * sx, 47f * sy)
                    lineTo(56f * sx, 50f * sy)
                    lineTo(68f * sx, 58f * sy)
                    cubicTo(78f * sx, 60f * sy, 88f * sx, 59f * sy, 95f * sx, 54f * sy)
                },
                color = colors.inkPrimary,
                style = mainStroke
            )
            // Tail underpanel
            drawLine(colors.inkPrimary, Offset(30f * sx, 51f * sy), Offset(66f * sx, 67f * sy), 2.8f * sx, StrokeCap.Round)
            // Rear wheel arc
            drawArc(
                color = colors.inkPrimary,
                startAngle = 190f,
                sweepAngle = 155f,
                useCenter = false,
                topLeft = Offset(30f * sx, 74f * sy),
                size = Size(52f * sx, 52f * sy),
                style = mainStroke
            )
            // Muscular tall NS200 tank -> forward 200 shroud
            drawPath(
                Path().apply {
                    moveTo(94f * sx, 53f * sy)
                    cubicTo(98f * sx, 38f * sy, 112f * sx, 35f * sy, 128f * sx, 39f * sy)
                    lineTo(152f * sx, 57f * sy)
                    lineTo(142f * sx, 68f * sy)
                    lineTo(112f * sx, 63f * sy)
                },
                color = colors.inkPrimary,
                style = mainStroke
            )
            // Dynamic Material You Accent: Tank slash + Perimeter frame spar + Raked USD fork
            drawPath(
                Path().apply {
                    moveTo(96f * sx, 52f * sy)
                    lineTo(134f * sx, 52f * sy)
                    lineTo(147f * sx, 61f * sy)
                },
                color = colors.accent,
                style = accentStroke
            )
            drawPath(
                Path().apply {
                    moveTo(138f * sx, 64f * sy)
                    lineTo(96f * sx, 86f * sy)
                    lineTo(62f * sx, 94f * sy)
                },
                color = colors.accent,
                style = Stroke(width = 3.5f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawLine(colors.accent, Offset(145f * sx, 45f * sy), Offset(178f * sx, 98f * sy), 4.2f * sx, StrokeCap.Round)
            // Wolf-eye headlamp mask
            drawPath(
                Path().apply {
                    moveTo(148f * sx, 34f * sy)
                    lineTo(164f * sx, 43f * sy)
                    lineTo(167f * sx, 59f * sy)
                    lineTo(154f * sx, 57f * sy)
                },
                color = colors.inkPrimary,
                style = mainStroke
            )
            // Front fender & front wheel arc
            drawPath(
                Path().apply {
                    moveTo(154f * sx, 76f * sy)
                    cubicTo(166f * sx, 69f * sy, 182f * sx, 69f * sy, 194f * sx, 75f * sy)
                },
                color = colors.inkPrimary,
                style = Stroke(width = 3.2f * sx, cap = StrokeCap.Round)
            )
            drawArc(
                color = colors.inkPrimary,
                startAngle = 190f,
                sweepAngle = 160f,
                useCenter = false,
                topLeft = Offset(152f * sx, 80f * sy),
                size = Size(52f * sx, 52f * sy),
                style = mainStroke
            )
            // Angular belly pan
            drawPath(
                Path().apply {
                    moveTo(100f * sx, 105f * sy)
                    lineTo(128f * sx, 106f * sy)
                    lineTo(138f * sx, 97f * sy)
                },
                color = colors.inkPrimary,
                style = Stroke(width = 3.2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        if (showWordmark) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = colors.inkPrimary)) {
                        append("moto")
                    }
                    withStyle(SpanStyle(fontWeight = FontWeight.Light, color = colors.accent)) {
                        append("veyn")
                    }
                },
                fontSize = 28.sp,
                letterSpacing = (-0.8).sp,
                modifier = Modifier.graphicsLayer {
                    alpha = wordAlpha.value
                    translationY = wordY.value
                }
            )
        }
    }
}

/**
 * Shared Warm Minimalist / OLED Dark OPPO F19 screen shell:
 * Editorial two-line greeting + 2 circular top icon buttons + 28dp rising sheet with 300ms animation.
 */
@Composable
fun WarmScreenShell(
    greetTop: String,
    greetSub: String,
    topIcon1: ImageVector,
    topIcon1Desc: String,
    onTopIcon1: () -> Unit,
    topIcon2: ImageVector,
    topIcon2Desc: String,
    onTopIcon2: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalMotoveynColors.current
    val sheetAnim = remember { Animatable(0f) }
    LaunchedEffect(greetTop, greetSub) {
        sheetAnim.snapTo(0f)
        sheetAnim.animateTo(1f, tween(280, easing = EaseOutSnappy))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
    ) {
        // Editorial Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = greetTop,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary,
                    lineHeight = 29.sp
                )
                Text(
                    text = greetSub,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Normal,
                    color = colors.inkMuted,
                    lineHeight = 27.sp
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(if (colors.isDark) 0.dp else 4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                        .clip(CircleShape)
                        .background(if (colors.isDark) colors.card else Color.White)
                        .border(if (colors.isDark) 1.dp else 0.dp, colors.strokeSubtle, CircleShape)
                        .clickable(onClick = onTopIcon1),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(topIcon1, contentDescription = topIcon1Desc, tint = colors.inkPrimary, modifier = Modifier.size(20.dp))
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (colors.isDark) colors.accent else colors.inkPrimary)
                        .clickable(onClick = onTopIcon2),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        topIcon2,
                        contentDescription = topIcon2Desc,
                        tint = if (colors.isDark) colors.onAccent else colors.onInkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Rising White / OLED Rounded Sheet (28dp top corners)
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = (1f - sheetAnim.value) * 22f
                    alpha = 0.4f + 0.6f * sheetAnim.value
                },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = colors.sheet
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}

@Composable
fun CircularRingGauge(
    progress: Float,
    useAccent: Boolean,
    size: Dp = 40.dp
) {
    val colors = LocalMotoveynColors.current
    val animProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(480, easing = EaseOutSnappy),
        label = "ring"
    )
    val arcColor = if (useAccent) colors.accent else colors.inkPrimary
    val trackColor = colors.ringTrack

    Canvas(modifier = Modifier.size(size)) {
        val strokePx = 5.5.dp.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx)
        )
        drawArc(
            color = arcColor,
            startAngle = -90f,
            sweepAngle = 360f * animProgress,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun BentoMetricTile(
    titleLine1: String,
    titleLine2: String,
    valueText: String,
    subtitle: String,
    ringProgress: Float,
    useAccentRing: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = LocalMotoveynColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(20.dp),
        color = colors.bento
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(titleLine1, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary, lineHeight = 16.sp)
                    Text(titleLine2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary, lineHeight = 16.sp)
                }
                CircularRingGauge(progress = ringProgress, useAccent = useAccentRing, size = 38.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = valueText,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Normal,
                    color = colors.inkPrimary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Text(subtitle, fontSize = 11.sp, color = colors.inkSecondary)
            }
        }
    }
}

@Composable
fun AccentPill(
    text: String,
    pulse: Boolean = false,
    useDark: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = LocalMotoveynColors.current
    val scale = if (pulse) {
        val inf = rememberInfiniteTransition(label = "pillPulse")
        inf.animateFloat(
            initialValue = 1f,
            targetValue = 1.035f,
            animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "scale"
        ).value
    } else 1f

    Surface(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(999.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(999.dp),
        color = colors.accent
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onAccent,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun MinimalListCard(
    icon: ImageVector? = null,
    iconText: String? = null,
    title: String,
    subtitle: String,
    trailingText: String? = null,
    trailingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    val colors = LocalMotoveynColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(18.dp),
        color = colors.card,
        border = BorderStroke(1.dp, colors.strokeSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (icon != null || iconText != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.bento),
                    contentAlignment = Alignment.Center
                ) {
                    if (icon != null) {
                        Icon(icon, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(19.dp))
                    } else if (iconText != null) {
                        Text(iconText, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                Text(subtitle, fontSize = 11.sp, color = colors.inkSecondary)
            }
            if (trailingText != null) {
                Surface(shape = RoundedCornerShape(999.dp), color = colors.bento) {
                    Text(
                        text = trailingText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            } else if (trailingIcon != null) {
                Icon(trailingIcon, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun MotoveynToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalMotoveynColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.card,
        border = BorderStroke(1.dp, colors.strokeSubtle)
    ) {
        Row(
            modifier = Modifier
                .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
                .heightIn(min = 64.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                Text(subtitle, fontSize = 12.sp, color = colors.inkSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accent,
                    uncheckedThumbColor = colors.inkSecondary,
                    uncheckedTrackColor = colors.strokeSubtle,
                    uncheckedBorderColor = colors.inkMuted
                )
            )
        }
    }
}

@Composable
fun MotoveynBottomBar(
    currentRoute: String,
    onSelect: (String) -> Unit
) {
    val colors = LocalMotoveynColors.current
    val items = listOf(
        "home" to "Home",
        "fuel" to "Fuel",
        "garage" to "Garage",
        "settings" to "Settings"
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (colors.isDark) Color.Black else Color.White,
        border = BorderStroke(0.8.dp, colors.strokeSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .selectableGroup()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEach { (route, label) ->
                val active = currentRoute == route
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .selectable(active, role = Role.Tab) { onSelect(route) }
                        .heightIn(min = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .alpha(if (active) 1f else 0f)
                            .clip(CircleShape)
                            .background(colors.accent)
                    )
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) colors.inkPrimary else colors.inkMuted
                    )
                }
            }
        }
    }
}
