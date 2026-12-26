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
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.drawBehind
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
            progress.animateTo(1f, tween(320, easing = EaseOutSnappy))
        }
    }
    LaunchedEffect(animateReveal) {
        if (animateReveal) {
            wordAlpha.animateTo(1f, tween(240, delayMillis = 80, easing = EaseOutSnappy))
        }
    }
    LaunchedEffect(animateReveal) {
        if (animateReveal) {
            wordY.animateTo(0f, tween(240, delayMillis = 80, easing = EaseOutSnappy))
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
 * Fixed toolbar above each scrollable screen.
 */
@Composable
fun WarmScreenShell(
    title: String,
    root: Boolean = false,
    topIcon1: ImageVector? = null,
    topIcon1Desc: String = "",
    onTopIcon1: () -> Unit = {},
    topIcon2: ImageVector? = null,
    topIcon2Desc: String = "",
    onTopIcon2: () -> Unit = {},
    headerStatus: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalMotoveynColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .displayCutoutPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .heightIn(min = 62.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!root && topIcon1 != null) {
                IconButton(onClick = onTopIcon1) { Icon(topIcon1, topIcon1Desc, tint = colors.inkPrimary) }
            }
            Text(title, modifier = Modifier.weight(1f).padding(start = if (root) 7.dp else 0.dp),
                color = colors.inkPrimary, fontSize = if (root) 27.sp else 22.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp)
            headerStatus?.invoke()
            if (root && topIcon1 != null) {
                IconButton(onClick = onTopIcon1) { Icon(topIcon1, topIcon1Desc, tint = colors.inkPrimary) }
            }
            if (topIcon2 != null) {
                IconButton(onClick = onTopIcon2) {
                    Box(Modifier.size(42.dp).background(colors.accentContainer, CircleShape),
                        contentAlignment = Alignment.Center) {
                        Icon(topIcon2, topIcon2Desc, tint = colors.onAccentContainer)
                    }
                }
            }
        }
        val scroll = rememberScrollState()
        val reselect = LocalTabReselection.current
        val initialSelection = remember { reselect }
        LaunchedEffect(reselect) {
            if (root && reselect != initialSelection) scroll.animateScrollTo(0)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(horizontal = 19.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, color = LocalMotoveynColors.current.inkPrimary, fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalMotoveynColors.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = colors.inkSecondary, fontSize = 13.sp)
        Text(value, color = colors.inkPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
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

private fun Modifier.rowDivider(color: Color) = drawBehind {
    drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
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
    Row(Modifier.fillMaxWidth().rowDivider(colors.strokeSubtle).then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
        .heightIn(min = 48.dp).padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (icon != null) Icon(icon, null, tint = colors.inkPrimary, modifier = Modifier.size(22.dp))
        else if (iconText != null) Text(iconText, color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
            if (subtitle.isNotBlank()) Text(subtitle, fontSize = 12.sp, color = colors.inkSecondary)
        }
        if (trailingText != null) Text(trailingText, fontSize = 13.sp, color = colors.accent, fontWeight = FontWeight.Medium)
        else if (trailingIcon != null) Icon(trailingIcon, null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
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
    Box {
        Row(
            modifier = Modifier.fillMaxWidth().rowDivider(colors.strokeSubtle)
                .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
                .heightIn(min = 49.dp).padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                if (subtitle.isNotBlank()) Text(subtitle, fontSize = 12.sp, color = colors.inkSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAction,
                    checkedTrackColor = colors.action,
                    uncheckedThumbColor = colors.inkSecondary,
                    uncheckedTrackColor = colors.strokeSubtle,
                    uncheckedBorderColor = colors.inkMuted
                )
            )
        }
    }
}
