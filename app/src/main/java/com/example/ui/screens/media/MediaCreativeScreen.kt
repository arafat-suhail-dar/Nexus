package com.example.ui.screens.media

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.domain.ColorAndAsciiUtils
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusStatusBadge
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private enum class MediaTab(val label: String) {
    COLOR("Color & HSL"),
    GRADIENT("Gradient"),
    IMAGE("Image Tools"),
    SCREENSHOTS("Screenshots"),
    DRAW("Drawing Canvas"),
    ASCII("ASCII Art")
}

private data class DrawStroke(
    val points: List<Offset>,
    val color: Color,
    val strokeWidth: Float
)

private data class ScreenshotInfo(
    val uri: Uri,
    val width: Int,
    val height: Int,
    val sizeKb: Long,
    val dateLabel: String,
    val category: String
)

@Composable
fun MediaCreativeScreen(onBack: () -> Unit) {
    var tab by remember { mutableStateOf(MediaTab.COLOR) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NexusSubTopBar(
            title = "Media & Creative",
            subtitle = "Colors, gradients, images, screenshots, canvas & ASCII",
            onBack = onBack
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MediaTab.entries) { t ->
                NexusFilterPill(
                    label = t.label,
                    selected = tab == t,
                    onClick = { tab = t },
                    testTag = "media_tab_${t.name.lowercase()}"
                )
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                when (tab) {
                    MediaTab.COLOR -> ColorPickerCard()
                    MediaTab.GRADIENT -> GradientGeneratorCard()
                    MediaTab.IMAGE -> ImageToolsCard()
                    MediaTab.SCREENSHOTS -> ScreenshotOrganizerCard()
                    MediaTab.DRAW -> DrawingCanvasCard()
                    MediaTab.ASCII -> AsciiGeneratorCard()
                }
            }
            item { Spacer(Modifier.height(36.dp)) }
        }
    }
}

@Composable
private fun ColorPickerCard() {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var r by remember { mutableFloatStateOf(37f) }
    var g by remember { mutableFloatStateOf(87f) }
    var b by remember { mutableFloatStateOf(214f) }
    val ri = r.toInt()
    val gi = g.toInt()
    val bi = b.toInt()
    val color = Color(ri, gi, bi)
    val hex = "#%02X%02X%02X".format(Locale.US, ri, gi, bi)
    val rgbStr = "rgb($ri, $gi, $bi)"
    val (hslH, hslS, hslL) = ColorAndAsciiUtils.rgbToHsl(ri, gi, bi)
    val hslStr = "hsl($hslH, $hslS%, $hslL%)"
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(color.toArgb(), hsv)
    val palette = listOf(
        Color.hsv(hsv[0], hsv[1], hsv[2]),
        Color.hsv((hsv[0] + 180f) % 360f, hsv[1], hsv[2]),
        Color.hsv((hsv[0] + 30f) % 360f, hsv[1], hsv[2]),
        Color.hsv((hsv[0] + 330f) % 360f, hsv[1], hsv[2]),
        Color.hsv((hsv[0] + 120f) % 360f, hsv[1], hsv[2])
    )

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(14.dp)).background(color))
            Text(hex, style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold))
            Text(
                "$rgbStr\n$hslStr\nHSV(${hsv[0].toInt()}°, ${(hsv[1] * 100).toInt()}%, ${(hsv[2] * 100).toInt()}%)",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("HEX", hex))) } }) {
                        Text("Copy HEX")
                    }
                }
                item {
                    OutlinedButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("RGB", rgbStr))) } }) {
                        Text("Copy RGB")
                    }
                }
                item {
                    OutlinedButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("HSL", hslStr))) } }) {
                        Text("Copy HSL")
                    }
                }
            }
            Text("R: $ri"); Slider(r, { r = it }, valueRange = 0f..255f)
            Text("G: $gi"); Slider(g, { g = it }, valueRange = 0f..255f)
            Text("B: $bi"); Slider(b, { b = it }, valueRange = 0f..255f)
            Text("Harmonic Palette (Base · Comp · Analogous · Triad)", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                palette.forEach { swatch ->
                    Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(10.dp)).background(swatch))
                }
            }
        }
    }
}

@Composable
private fun GradientGeneratorCard() {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val presets = listOf(
        "Cobalt Sky" to ("#2557D6" to "#38BDF8"),
        "Emerald Mint" to ("#0F766E" to "#34D399"),
        "Sunset" to ("#DB2777" to "#F59E0B"),
        "Midnight" to ("#0F172A" to "#334155")
    )
    val angles = listOf(0, 45, 90, 135, 180)
    var hex1 by remember { mutableStateOf("#2557D6") }
    var hex2 by remember { mutableStateOf("#38BDF8") }
    var angle by remember { mutableIntStateOf(135) }

    val c1 = Color(ColorAndAsciiUtils.parseHexColor(hex1) ?: 0xFF2557D6.toInt())
    val c2 = Color(ColorAndAsciiUtils.parseHexColor(hex2) ?: 0xFF38BDF8.toInt())
    val rad = Math.toRadians(angle.toDouble())
    val dx = cos(rad).toFloat()
    val dy = sin(rad).toFloat()
    val css = "background: linear-gradient(${angle}deg, ${hex1.uppercase()}, ${hex2.uppercase()});"

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(124.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(c1, c2),
                            start = Offset(if (dx < 0) 600f else 0f, if (dy < 0) 300f else 0f),
                            end = Offset(if (dx < 0) 0f else 600f * dx.coerceAtLeast(0.01f), if (dy < 0) 0f else 300f * dy.coerceAtLeast(0.01f))
                        )
                    )
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(presets) { (name, pair) ->
                    NexusFilterPill(name, hex1.equals(pair.first, true) && hex2.equals(pair.second, true), {
                        hex1 = pair.first; hex2 = pair.second
                    })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(hex1, { hex1 = it.take(7) }, label = { Text("Start HEX") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(hex2, { hex2 = it.take(7) }, label = { Text("End HEX") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Text("Angle", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(angles) { a ->
                    NexusFilterPill("${a}°", angle == a, { angle = a })
                }
            }
            Text(css, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
            OutlinedButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("CSS", css))) } }) {
                Text("Copy CSS")
            }
        }
    }
}

@Composable
private fun ImageToolsCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var metadataText by remember { mutableStateOf("Pick an image using Android's zero-permission Photo Picker to inspect EXIF metadata, calculate size, compress, or convert format.") }
    var quality by remember { mutableFloatStateOf(75f) }
    var targetFormat by remember { mutableStateOf("JPEG") }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            selectedUri = uri
            scope.launch {
                metadataText = withContext(Dispatchers.IO) {
                    runCatching {
                        val sizeBytes = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                        val exif = context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
                        val make = exif?.getAttribute(ExifInterface.TAG_MAKE) ?: "—"
                        val model = exif?.getAttribute(ExifInterface.TAG_MODEL) ?: "—"
                        val date = exif?.getAttribute(ExifInterface.TAG_DATETIME) ?: "—"
                        val uncompressedMb = (opts.outWidth.toLong() * opts.outHeight.toLong() * 4L) / (1024.0 * 1024.0)
                        "Dimensions: ${opts.outWidth} × ${opts.outHeight} px\n" +
                            "Encoded size: ${if (sizeBytes > 0) "${sizeBytes / 1024} KB" else "Unknown"}\n" +
                            "Raw ARGB size: ${"%.2f".format(Locale.US, uncompressedMb)} MB\n" +
                            "Camera: $make $model\nDate: $date"
                    }.getOrElse { "Unable to read image metadata." }
                }
            }
        }
    }

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Image Metadata, Compress & Convert", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Text("Select Photo")
            }
            Text(metadataText, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
            if (selectedUri != null) {
                Text("Quality: ${quality.toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(quality, { quality = it }, valueRange = 20f..100f)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("JPEG", "PNG", "WEBP").forEach { fmt ->
                        NexusFilterPill(fmt, targetFormat == fmt, { targetFormat = fmt })
                    }
                }
                OutlinedButton(onClick = {
                    val uri = selectedUri ?: return@OutlinedButton
                    scope.launch {
                        runCatching {
                            val outFile = withContext(Dispatchers.IO) {
                                val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                                    ?: throw IllegalStateException("Cannot decode bitmap.")
                                val (fmt, ext, mime) = when (targetFormat) {
                                    "PNG" -> Triple(Bitmap.CompressFormat.PNG, "png", "image/png")
                                    "WEBP" -> Triple(
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP,
                                        "webp", "image/webp"
                                    )
                                    else -> Triple(Bitmap.CompressFormat.JPEG, "jpg", "image/jpeg")
                                }
                                val f = File(context.cacheDir, "nexus_converted.$ext")
                                FileOutputStream(f).use { bmp.compress(fmt, quality.toInt(), it) }
                                Triple(f, mime, f.length())
                            }
                            val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile.first)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = outFile.second
                                putExtra(Intent.EXTRA_STREAM, shareUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "Share converted image"))
                        }.onFailure { metadataText += "\nConversion failed: ${it.localizedMessage}" }
                    }
                }) { Text("Compress & Share $targetFormat") }
            }
        }
    }
}

@Composable
private fun ScreenshotOrganizerCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val itemsList = remember { mutableStateListOf<ScreenshotInfo>() }
    var activeFilter by remember { mutableStateOf("All") }
    var status by remember { mutableStateOf("Select screenshots via Android Photo Picker to inspect aspect ratios, sizes & EXIF dates without broad storage permissions.") }

    val multiPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        runCatching {
                            val sizeKb = (context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L) / 1024L
                            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                            val exif = context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
                            val date = exif?.getAttribute(ExifInterface.TAG_DATETIME)?.take(10) ?: "Unknown date"
                            val w = opts.outWidth
                            val h = opts.outHeight
                            val category = when {
                                w <= 0 || h <= 0 -> "Other"
                                h > w * 1.15 -> "Portrait"
                                w > h * 1.15 -> "Landscape"
                                else -> "Square"
                            }
                            ScreenshotInfo(uri, w, h, sizeKb, date, category)
                        }.getOrNull()
                    }
                }
                itemsList.clear()
                itemsList.addAll(loaded)
                status = "Analyzed ${loaded.size} image(s) (${loaded.sumOf { it.sizeKb }} KB total)."
            }
        }
    }

    val categories = listOf("All", "Portrait", "Landscape", "Square")
    val filtered = itemsList.filter { activeFilter == "All" || it.category == activeFilter }

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Screenshot Organizer", style = MaterialTheme.typography.titleMedium)
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = { multiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.testTag("screenshot_pick_button")
            ) {
                Text("Select Screenshots (up to 20)")
            }
            if (itemsList.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { c ->
                        val count = if (c == "All") itemsList.size else itemsList.count { it.category == c }
                        NexusFilterPill("$c ($count)", activeFilter == c, { activeFilter = c })
                    }
                }
                filtered.forEachIndexed { idx, info ->
                    NexusCard(elevation = 0.5.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Shot #${idx + 1}", style = MaterialTheme.typography.titleSmall)
                                    NexusStatusBadge(info.category, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                                }
                                Text(
                                    "${info.width}×${info.height} px · ${info.sizeKb} KB · ${info.dateLabel}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    runCatching {
                                        val shareFile = withContext(Dispatchers.IO) {
                                            val bmp = context.contentResolver.openInputStream(info.uri)?.use { BitmapFactory.decodeStream(it) }
                                                ?: throw IllegalStateException("Decode error")
                                            val out = File(context.cacheDir, "nexus_shot_$idx.jpg")
                                            FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
                                            out
                                        }
                                        val sUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareFile)
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/jpeg"
                                            putExtra(Intent.EXTRA_STREAM, sUri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share compressed screenshot"))
                                    }.onFailure { status = "Share failed: ${it.localizedMessage}" }
                                }
                            }) { Text("Compress & Share") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawingCanvasCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strokes = remember { mutableStateListOf<DrawStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var activeColor by remember { mutableStateOf(Color(0xFF2557D6)) }
    var strokeWidth by remember { mutableFloatStateOf(8f) }
    var canvasSize by remember { mutableStateOf(IntSize(800, 520)) }
    var exportStatus by remember { mutableStateOf<String?>(null) }

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Drawing Canvas", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(Color.Black, Color(0xFF2557D6), Color(0xFF15803D), Color(0xFFBE123C), Color(0xFFD97706)).forEach { c ->
                    val selected = activeColor == c
                    Surface(
                        onClick = { activeColor = c },
                        color = c,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .size(34.dp)
                            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)) else Modifier)
                    ) {}
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }) { Text("Undo") }
                TextButton(onClick = { strokes.clear(); exportStatus = null }) { Text("Clear") }
            }
            Text("Brush size: ${strokeWidth.toInt()} px", style = MaterialTheme.typography.labelSmall)
            Slider(strokeWidth, { strokeWidth = it }, valueRange = 2f..28f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .onSizeChanged { if (it.width > 0 && it.height > 0) canvasSize = it }
                    .pointerInput(activeColor, strokeWidth) {
                        detectDragGestures(
                            onDragStart = { offset -> activePoints = listOf(offset) },
                            onDrag = { change, _ ->
                                change.consume()
                                activePoints = activePoints + change.position
                            },
                            onDragEnd = {
                                if (activePoints.isNotEmpty()) {
                                    strokes.add(DrawStroke(activePoints, activeColor, strokeWidth))
                                }
                                activePoints = emptyList()
                            },
                            onDragCancel = { activePoints = emptyList() }
                        )
                    }
            ) {
                fun drawPoints(pts: List<Offset>, col: Color, width: Float) {
                    if (pts.size < 2) return
                    val path = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 1 until pts.size) {
                            lineTo(pts[i].x, pts[i].y)
                        }
                    }
                    drawPath(path, col, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                strokes.forEach { drawPoints(it.points, it.color, it.strokeWidth) }
                drawPoints(activePoints, activeColor, strokeWidth)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            runCatching {
                                val file = withContext(Dispatchers.IO) {
                                    val w = canvasSize.width.coerceAtLeast(100)
                                    val h = canvasSize.height.coerceAtLeast(100)
                                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                    val c = AndroidCanvas(bmp)
                                    c.drawColor(AndroidColor.WHITE)
                                    strokes.forEach { s ->
                                        if (s.points.size >= 2) {
                                            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                                color = s.color.toArgb()
                                                style = Paint.Style.STROKE
                                                strokeCap = Paint.Cap.ROUND
                                                strokeJoin = Paint.Join.ROUND
                                                strokeWidth = s.strokeWidth
                                            }
                                            val p = AndroidPath().apply {
                                                moveTo(s.points.first().x, s.points.first().y)
                                                for (i in 1 until s.points.size) lineTo(s.points[i].x, s.points[i].y)
                                            }
                                            c.drawPath(p, paint)
                                        }
                                    }
                                    val out = File(context.cacheDir, "nexus_drawing.png")
                                    FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                                    out
                                }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Export & Share Drawing"))
                                exportStatus = "Exported PNG (${file.length() / 1024} KB)."
                            }.onFailure { exportStatus = "Export failed: ${it.localizedMessage}" }
                        }
                    },
                    enabled = strokes.isNotEmpty(),
                    modifier = Modifier.testTag("drawing_export_png")
                ) {
                    Text("Save & Share PNG")
                }
            }
            exportStatus?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AsciiGeneratorCard() {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("NEXUS") }
    var style by remember { mutableStateOf(ColorAndAsciiUtils.ASCII_STYLES.first()) }
    val rendered = remember(input, style) { ColorAndAsciiUtils.renderBlockAscii(input, style) }

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(input, { input = it }, label = { Text("Text (Block font shows up to 8 chars)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ColorAndAsciiUtils.ASCII_STYLES) { s ->
                    NexusFilterPill(s, style == s, { style = s })
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp)
            ) {
                Text(rendered, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
            }
            OutlinedButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("ASCII", rendered))) } }) {
                Text("Copy ASCII Art")
            }
        }
    }
}
