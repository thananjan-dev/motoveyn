package com.motoveyn.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Motoveyn's 24-unit outline set. Road directions are absolute, even in RTL layouts. */
internal object RideIcons {
    private fun outline(name: String, path: String, mirror: Boolean = false) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror)
            .addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.85f,
                strokeLineJoin = StrokeJoin.Round,
                strokeLineCap = StrokeCap.Round
            ).build()

    val Home = outline("Home", "M3 10 12 2.8 21 10v9.2a1.8 1.8 0 0 1-1.8 1.8H4.8A1.8 1.8 0 0 1 3 19.2Z M9 21v-7h6v7")
    val LocalGasStation = outline("LocalGasStation", "M3 21h13M5 21V5a2 2 0 0 1 2-2h5a2 2 0 0 1 2 2v16M14 12h1.4q1.6 0 1.6 2v2.5a2 2 0 0 0 4 0v-8l-4-4M21 9h-2l-1-3 M8 7h3")
    val Garage = outline("Garage", "m2 8 10-5 10 5v13H2Z M6 21V10h12v11M6 14h12m-12 4h12")
    val Settings = outline("Settings", "M10 2h4l.7 2.6 2.1 1.2 2.6-.7 2 3.5-1.9 1.9v3l1.9 1.9-2 3.5-2.6-.7-2.1 1.2L14 22h-4l-.7-2.6-2.1-1.2-2.6.7-2-3.5 1.9-1.9v-3L2.6 8.6l2-3.5 2.6.7 2.1-1.2Z M8.8 12a3.2 3.2 0 1 0 6.4 0a3.2 3.2 0 1 0 -6.4 0Z")
    val Navigation = outline("Navigation", "M3 10 21 3l-7 18-2.8-8.2Z")
    val Phone = outline("Phone", "m4 3 4-.5 2 5-2.2 2.2q2 4 6.5 6.5l2.2-2.2 5 2-.5 4Q20 23 14 20 4 15 3 6Z")
    val MusicNote = outline("MusicNote", "M9 17V5l12-2v12M9 9l12-2 M3.4 18a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0Z M15.4 16a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0Z")
    val DarkMode = outline("DarkMode", "M20 15A9 9 0 0 1 9 4a9 9 0 1 0 11 11Z")
    val LightMode = outline("LightMode", "M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.4 1.4m11.2 11.2L19 19M5 19l1.4-1.4M17.6 6.4 19 5 M8.0 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0Z")
    val Close = outline("Close", "M6 6l12 12M6 18 18 6")
    val LocationOn = outline("LocationOn", "M12 22Q4 14 4 10a8 8 0 1 1 16 0q0 4-8 12Z M9.0 10a3 3 0 1 0 6 0a3 3 0 1 0 -6 0Z")
    val ArrowBack = outline("ArrowBack", "M20 12H4m7-7-7 7 7 7", mirror = true)
    val ChevronRight = outline("ChevronRight", "m9 5 7 7-7 7", mirror = true)
    val Add = outline("Add", "M12 4v16M4 12h16")
    val Remove = outline("Remove", "M5 12h14")
    val Bluetooth = outline("Bluetooth", "M5 6l13 12-6 4V2l6 4L5 18")
    val Build = outline("Build", "M21 6a6 6 0 0 1-7 8L6 22l-4-4 8-8a6 6 0 0 1 8-7l-4 4 3 3Z")
    val Lock = outline("Lock", "M5 10h14v11H5ZM8 10V7a4 4 0 0 1 8 0v3m-4 5v2")
    val MonitorHeart = outline("MonitorHeart", "M2 12h5l3-8 4 16 3-8h5")
    val Check = outline("Check", "m4 12 5 5L20 6")
    val History = outline("History", "M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0M12 6v6l4 2")
    val Search = outline("Search", "M17.5 10a7.5 7.5 0 1 1-15 0 7.5 7.5 0 0 1 15 0M16 16l5 5")
    val MenuBook = outline("MenuBook", "M12 6Q7 3 2 5v14q5-2 10 1 5-3 10-1V5Q17 3 12 6v14")
    val Work = outline("Work", "M2 7h20v13H2ZM8 7V4h8v3M2 11l10 3 10-3")
    val Edit = outline("Edit", "m3 21 1-5 13-13 4 4L8 20ZM14 6l4 4")
    val Shield = outline("Shield", "M12 2 3 6v5q0 7 9 11 9-4 9-11V6ZM8 12l3 3 5-6")
    val Route = outline("Route", "M7 3 3 21M17 3l4 18M12 4v3m0 4v3m0 4v3")
    val Notifications = outline("Notifications", "M4 17h16l-2-4V9a6 6 0 1 0-12 0v4ZM10 21h4")
    val Warning = outline("Warning", "M10.3 4a2 2 0 0 1 3.4 0l8.1 14a2 2 0 0 1-1.7 3H3.9a2 2 0 0 1-1.7-3ZM12 9v4m0 3.5v.1")
    val Refresh = outline("Refresh", "M20 10a8 8 0 1 0-.6 6M20 4v6h-6")
    val PlayArrow = outline("PlayArrow", "M6 3 21 12 6 21Z")
    val Pause = outline("Pause", "M5 4h4v16H5ZM15 4h4v16h-4Z")
    val SkipNext = outline("SkipNext", "M4 5l11 7-11 7ZM19 5v14")
    val SkipPrevious = outline("SkipPrevious", "M20 5 9 12l11 7ZM5 5v14")
    val OpenInBrowser = outline("OpenInBrowser", "M14 3h7v7M21 3 11 13M10 4H4v16h16v-6")
    val CallEnd = outline("CallEnd", "M2 15q1-7 10-7t10 7l-5 2-2-4a11 11 0 0 0-6 0l-2 4Z")
    val Star = outline("Star", "M12 2l3 6.5 7 1-5 5 1.2 7L12 18l-6.2 3.5 1.2-7-5-5 7-1Z")
    val TurnRight = outline("TurnRight", "M6 21v-9a5 5 0 0 1 5-5h9m-5-5 5 5-5 5")
    val TurnLeft = outline("TurnLeft", "M18 21v-9a5 5 0 0 0-5-5H4m5-5-5 5 5 5")
    val TurnSlightRight = outline("TurnSlightRight", "M6 21v-7l11-11M9 3h8v8")
    val TurnSlightLeft = outline("TurnSlightLeft", "M18 21v-7L7 3M15 3H7v8")
    val TurnSharpRight = outline("TurnSharpRight", "M5 21V4l14 12m-8 0h8V8")
    val TurnSharpLeft = outline("TurnSharpLeft", "M19 21V4L5 16m8 0H5V8")
    val ForkRight = outline("ForkRight", "M12 21v-8L21 4m-7 0h7v7M4 5l2 2m3 3 3 3")
    val ForkLeft = outline("ForkLeft", "M12 21v-8L3 4m7 0H3v7M20 5l-2 2m-3 3-3 3")
    val UTurnLeft = outline("UTurnLeft", "M19 21V9a7 7 0 0 0-14 0v8m-4-4 4 4 4-4")
    val UTurnRight = outline("UTurnRight", "M5 21V9a7 7 0 0 1 14 0v8m-4-4 4 4 4-4")
    val RoundaboutLeft = outline("RoundaboutLeft", "M13 22v-5a6 6 0 1 0-6-6H2m4-4-4 4 4 4")
    val RoundaboutRight = outline("RoundaboutRight", "M11 22v-5a6 6 0 1 1 6-6h5m-4-4 4 4-4 4")
    val Flag = outline("Flag", "M5 22V3q4-2 8 0t7 0v10q-3 2-7 0t-8 0")
    val Straight = outline("Straight", "M12 21V3m-7 7 7-7 7 7")
}
