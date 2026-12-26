package com.motoveyn.app.ui.screens

import com.motoveyn.app.ui.components.RideIcons
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import java.io.Closeable
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MANUAL = "ns200-dpmc-2025.pdf"
private const val MANUAL_PAGE_COUNT = 45
private const val SOURCE = "https://www.dpmco.com/public/images/product/user_manual/pulsar-ns200.pdf"

private class ManualPdfHolder(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val lock = Any()
    private val cache = LruCache<Pair<Int, Boolean>, Bitmap>(6)
    private var descriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private var closed = false

    private fun ensureRenderer(): PdfRenderer {
        renderer?.let { return it }
        val file = File(appContext.cacheDir, MANUAL)
        if (!file.exists()) {
            val temp = File.createTempFile("manual", ".pdf", appContext.cacheDir)
            try {
                appContext.assets.open(MANUAL).use { input -> temp.outputStream().use { input.copyTo(it) } }
                check(temp.renameTo(file) || file.exists())
            } finally {
                temp.delete()
            }
        }
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return try {
            val pdf = PdfRenderer(fd)
            descriptor = fd
            renderer = pdf
            pdf
        } catch (t: Throwable) {
            runCatching { fd.close() }
            throw t
        }
    }

    fun getCached(page: Int, zoom: Boolean): Bitmap? = synchronized(lock) {
        cache.get(page to zoom)?.takeUnless { it.isRecycled }
    }

    fun render(pageNumber: Int, zoom: Boolean, viewportWidthPx: Int): Bitmap = synchronized(lock) {
        check(!closed) { "Manual PDF closed" }
        val key = pageNumber to zoom
        cache.get(key)?.takeUnless { it.isRecycled }?.let { return it }
        val pdf = ensureRenderer()
        val width = (viewportWidthPx * if (zoom) 2.5f else 1f).toInt().coerceIn(720, 2048)
        pdf.openPage(pageNumber - 1).use { page ->
            val height = (width.toLong() * page.height / page.width).toInt().coerceAtLeast(1)
            val bitmap = createBitmap(width, height).apply {
                eraseColor(android.graphics.Color.WHITE)
                page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
            cache.put(key, bitmap)
            bitmap
        }
    }

    override fun close() = synchronized(lock) {
        closed = true
        cache.evictAll()
        runCatching { renderer?.close() }
        runCatching { descriptor?.close() }
        renderer = null
        descriptor = null
    }
}

@Composable
fun OwnerManualScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalMotoveynColors.current
    val screenWidthPx = context.resources.displayMetrics.widthPixels
    val holder = remember(context) { ManualPdfHolder(context) }
    DisposableEffect(holder) {
        onDispose { holder.close() }
    }

    var page by rememberSaveable { mutableIntStateOf(1) }
    var zoom by rememberSaveable { mutableStateOf(false) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    val pan = rememberScrollState()
    fun openSource(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
            .onFailure { Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show() }
    }
    LaunchedEffect(page, zoom) {
        val cached = holder.getCached(page, zoom)
        if (cached != null) {
            bitmap = cached
            failed = false
        } else {
            bitmap = null
            failed = false
            bitmap = withContext(Dispatchers.IO) {
                runCatching { holder.render(page, zoom, screenWidthPx) }.getOrNull()
            }
            failed = bitmap == null
        }
        pan.scrollTo(0)
        if (page < MANUAL_PAGE_COUNT && bitmap != null) {
            val nextPage = page + 1
            withContext(Dispatchers.IO) {
                if (holder.getCached(nextPage, zoom) == null) {
                    runCatching { holder.render(nextPage, zoom, screenWidthPx) }
                }
            }
        }
    }
    WarmScreenShell(
        title = "Owner’s manual",
        topIcon1 = RideIcons.ArrowBack, topIcon1Desc = "Back", onTopIcon1 = onBack,
        topIcon2 = RideIcons.OpenInBrowser, topIcon2Desc = "Open original PDF on DPMC’s site",
        onTopIcon2 = { openSource(SOURCE) }
    ) {
        Text("NS200 BS6 · Dual-channel ABS", color = colors.inkPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(
            "DPMC Sri Lanka · May 2025 · Bluetooth LCD\nYour 2,500 km app reminder is a custom interval.",
            color = colors.inkSecondary, fontSize = 12.sp
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            listOf("Cover" to 1, "Specs" to 4, "LCD" to 8, "ABS" to 20, "Service" to 37).forEach { (label, start) ->
                TextButton(onClick = { page = start }) { Text(label) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (page > 1) page-- }, enabled = page > 1) { Text("Prev") }
            Text("$page / $MANUAL_PAGE_COUNT", color = colors.inkPrimary)
            TextButton(onClick = { if (page < MANUAL_PAGE_COUNT) page++ }, enabled = page < MANUAL_PAGE_COUNT) { Text("Next") }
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("Bluetooth" to 10, "Oil" to 29, "Tyres" to 30, "Notes" to 45).forEach { (label, start) ->
                TextButton(onClick = { page = start }) { Text(label) }
            }
        }
    }
}
