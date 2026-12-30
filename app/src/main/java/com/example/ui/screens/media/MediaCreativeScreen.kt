package com.example.ui.screens.media

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.media.ExifInterface
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

private enum class MediaTab(val label: String) {
    COLOR("Color & Palette"),
    GRADIENT("Gradient"),
    IMAGE("Image Tools"),
    DRAW("Drawing Canvas"),
    ASCII("ASCII Art")
}

private data class StrokeSegment(val path: Path, val color: Color, val strokeWidth: Float)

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
            subtitle = "Colors, gradients, image compression, EXIF & canvas",
            onBack = onBack
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MediaTab.entries) { t ->
                NexusFilterPill(t.label, tab == t, { tab = t })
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
    val color = Color(r.toInt(), g.toInt(), b.toInt())
    val hex = "#%02X%02X%02X".format(Locale.US, r.toInt(), g.toInt(), b.toInt())
    val hsl = FloatArray(3)
    AndroidColor.colorToHSV(color.toArgb(), hsl)
    val palette = listOf(
        Color.hsv(hsl[0], hsl[1], hsl[2]),
        Color.hsv((hsl[0] + 180f) % 360f, hsl[1], hsl[2]),
        Color.hsv((hsl[0] + 30f) % 360f, hsl[1], hsl[2]),
        Color.hsv((hsl[0] + 330f) % 360f, hsl[1], hsl[2]),
        Color.hsv((hsl[0] + 120f) % 360f, hsl[1], hsl[2])
    )

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(14.dp)).background(color))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(hex, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono))
                TextButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("HEX", hex))) } }) {
                    Text("Copy HEX")
                }
            }
            Text("RGB(${r.toInt()}, ${g.toInt()}, ${b.toInt()}) · HSV(${hsl[0].toInt()}°, ${(hsl[1] * 100).toInt()}%, ${(hsl[2] * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
            Text("R: ${r.toInt()}"); Slider(r, { r = it }, valueRange = 0f..255f)
            Text("G: ${g.toInt()}"); Slider(g, { g = it }, valueRange = 0f..255f)
            Text("B: ${b.toInt()}"); Slider(b, { b = it }, valueRange = 0f..255f)
            Text("Harmonic Palette", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                palette.forEach { swatch ->
                    Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(10.dp)).background(swatch))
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
        "Cobalt Sky" to (Color(0xFF2557D6) to Color(0xFF38BDF8)),
        "Emerald Mint" to (Color(0xFF0F766E) to Color(0xFF34D399)),
        "Sunset" to (Color(0xFFDB2777) to Color(0xFFF59E0B)),
        "Midnight" to (Color(0xFF0F172A) to Color(0xFF334155))
    )
    var selected by remember { mutableStateOf(presets.first()) }
    val c1Hex = "#%06X".format(0xFFFFFF and selected.second.first.toArgb())
    val c2Hex = "#%06X".format(0xFFFFFF and selected.second.second.toArgb())
    val css = "background: linear-gradient(135deg, $c1Hex, $c2Hex);"

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(selected.second.first, selected.second.second)))
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(presets) { p ->
                    NexusFilterPill(p.first, selected.first == p.first, { selected = p })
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
    var selectedUri by remember { mutableStateOf<android.net.Uri?>(null) }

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
private fun DrawingCanvasCard() {
    val strokes = remember { mutableStateListOf<StrokeSegment>() }
    var activeColor by remember { mutableStateOf(Color(0xFF2557D6)) }
    var strokeWidth by remember { mutableFloatStateOf(8f) }
    var currentPath by remember { mutableStateOf<Path?>(null) }
    var lastPos by remember { mutableStateOf(Offset.Zero) }

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Drawing Canvas", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Color.Black, Color(0xFF2557D6), Color(0xFF15803D), Color(0xFFBE123C), Color(0xFFD97706)).forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(c)
                    ) {
                        androidx.compose.material3.Surface(
                            onClick = { activeColor = c },
                            color = c,
                            modifier = Modifier.fillMaxSize()
                        ) {}
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }) { Text("Undo") }
                TextButton(onClick = { strokes.clear() }) { Text("Clear") }
            }
            Slider(strokeWidth, { strokeWidth = it }, valueRange = 2f..24f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .pointerInput(activeColor, strokeWidth) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val p = Path().apply { moveTo(offset.x, offset.y) }
                                currentPath = p
                                lastPos = offset
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                currentPath?.let { p ->
                                    p.quadraticTo(lastPos.x, lastPos.y, (lastPos.x + change.position.x) / 2f, (lastPos.y + change.position.y) / 2f)
                                    lastPos = change.position
                                    currentPath = Path().apply { addPath(p) }
                                }
                            },
                            onDragEnd = {
                                currentPath?.let { strokes.add(StrokeSegment(it, activeColor, strokeWidth)) }
                                currentPath = null
                            }
                        )
                    }
            ) {
                strokes.forEach { s ->
                    drawPath(s.path, s.color, style = Stroke(s.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                currentPath?.let { p ->
                    drawPath(p, activeColor, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

@Composable
private fun AsciiGeneratorCard() {
    var input by remember { mutableStateOf("NEXUS") }
    val border = remember(input) {
        val t = input.trim().ifBlank { "NEXUS" }.take(28)
        val line = "═".repeat(t.length + 2)
        "╔$line╗\n║ ${t.uppercase()} ║\n╚$line╝"
    }
    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(input, { input = it }, label = { Text("Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text(border, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono))
        }
    }
}
