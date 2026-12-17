package com.motoveyn.app.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import com.motoveyn.app.ui.components.WarmScreenShell
import com.motoveyn.app.ui.theme.LocalMotoveynColors
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MANUAL = "ns200-71120193.pdf"
private const val SOURCE = "https://cdn.bajajauto.com/-/media/Assets/bajajauto/customer-service/owners-manual/Owners-Manual-Pdf/Pulsar-NS200.pdf"
private const val LCD_REFERENCE = "https://cdn.bajajauto.com/-/media/assets/bajajauto/customer-service/owners-manual/owners-manual-pdf/om-for-website/pulsar_ns200_single-channel_om.pdf#page=12"

private fun renderPage(context: Context, number: Int): Bitmap {
    val file = File(context.cacheDir, MANUAL)
    if (!file.exists()) {
        val temp = File.createTempFile("manual", ".pdf", context.cacheDir)
        try {
            context.assets.open(MANUAL).use { input -> temp.outputStream().use { input.copyTo(it) } }
            check(temp.renameTo(file) || file.exists())
        } finally {
            temp.delete()
        }
    }
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            renderer.openPage(number - 1).use { page ->
                val width = 1800
                return createBitmap(width, width * page.height / page.width).apply {
                    eraseColor(android.graphics.Color.WHITE)
                    page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                }
            }
        }
    }
}

@Composable
fun OwnerManualScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalMotoveynColors.current
    var page by rememberSaveable { mutableIntStateOf(1) }
    var zoom by rememberSaveable { mutableStateOf(false) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    val pan = rememberScrollState()
    fun openSource(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
            .onFailure { Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show() }
    }
    LaunchedEffect(page) {
        bitmap = null
        failed = false
        pan.scrollTo(0)
        bitmap = withContext(Dispatchers.IO) {
            runCatching { renderPage(context, page) }.getOrNull()
        }
        failed = bitmap == null
    }
    WarmScreenShell(
        greetTop = "Owner’s", greetSub = "manual",
        topIcon1 = Icons.AutoMirrored.Rounded.ArrowBack, topIcon1Desc = "Back", onTopIcon1 = onBack,
        topIcon2 = Icons.Rounded.OpenInBrowser, topIcon2Desc = "Open original PDF on Bajaj’s site",
        onTopIcon2 = { openSource(SOURCE) }
    ) {
        Text("NS200 BS6 · Dual-channel ABS", color = colors.inkPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(
            "Bajaj Auto · February 2023 · 71120193\nThis edition predates the Bluetooth display. Your 2,500 km app reminder is a custom interval.",
            color = colors.inkSecondary, fontSize = 12.sp
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            listOf("Cover" to 1, "Specs" to 5, "ABS" to 14, "Service" to 40, "Oil" to 31, "Tyres" to 32).forEach { (label, start) ->
                TextButton(onClick = { page = start }) { Text(label) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (page > 1) page-- }, enabled = page > 1) { Text("Prev") }
            Text("$page / 56", color = colors.inkPrimary)
            TextButton(onClick = { if (page < 56) page++ }, enabled = page < 56) { Text("Next") }
            TextButton(onClick = { zoom = !zoom }) { Text(if (zoom) "Fit" else "Zoom") }
        }
        val image = bitmap
        if (image != null) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val width = maxWidth * if (zoom) 2.5f else 1f
                Row(Modifier.horizontalScroll(pan)) {
                    Image(image.asImageBitmap(), "Manual page $page", Modifier.width(width))
                }
            }
        } else {
            Text(if (failed) "Could not read this page. Open the original PDF above." else "Loading page…", color = colors.inkSecondary)
        }
        Text(
            "For Bluetooth display controls, see pages 12–24 of the 2025 single-channel edition. Its braking instructions do not apply to dual-channel bikes.",
            color = colors.inkSecondary, fontSize = 12.sp
        )
        TextButton(onClick = { openSource(LCD_REFERENCE) }) { Text("2025 LCD reference online") }
    }
}
