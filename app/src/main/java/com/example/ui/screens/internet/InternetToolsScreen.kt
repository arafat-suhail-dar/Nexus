package com.example.ui.screens.internet

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.domain.QrAndDevUtils
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit

private enum class InternetTab(val label: String) {
    NETWORK("Speed & Net"),
    DNS_IP("DNS & IP"),
    QR_GEN("QR Studio"),
    QR_SCAN("QR Scan"),
    ENCODE("URL & Base64"),
    JSON("JSON Tool"),
    PASSWORD("Password"),
    TEXT_DEV("UUID/RNG/Case"),
    MARKDOWN("Markdown")
}

private val httpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
}

@Composable
fun InternetToolsScreen(onBack: () -> Unit) {
    var tab by remember { mutableStateOf(InternetTab.NETWORK) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NexusSubTopBar(
            title = "Internet & Dev Tools",
            subtitle = "Network tests, DNS, QR, JSON, Base64 & more",
            onBack = onBack
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(InternetTab.entries) { t ->
                NexusFilterPill(t.label, tab == t, { tab = t })
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                when (tab) {
                    InternetTab.NETWORK -> NetworkSpeedPingCard()
                    InternetTab.DNS_IP -> DnsAndIpCard()
                    InternetTab.QR_GEN -> QrGeneratorCard()
                    InternetTab.QR_SCAN -> QrScannerCard()
                    InternetTab.ENCODE -> EncodeDecodeCard()
                    InternetTab.JSON -> JsonFormatterCard()
                    InternetTab.PASSWORD -> PasswordToolCard()
                    InternetTab.TEXT_DEV -> UuidRngCaseCard()
                    InternetTab.MARKDOWN -> MarkdownPreviewCard()
                }
            }
            item { Spacer(Modifier.height(36.dp)) }
        }
    }
}

@Composable
private fun NetworkSpeedPingCard() {
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf("https://www.google.com") }
    var pingResult by remember { mutableStateOf("Tap Ping to measure real HTTPS latency.") }
    var speedResult by remember { mutableStateOf("Downloads 2 MB from Cloudflare speed endpoint.") }
    var testing by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Ping / Latency Checker", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(host, { host = it }, label = { Text("Host or URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        scope.launch {
                            testing = true
                            val url = if (host.startsWith("http")) host.trim() else "https://${host.trim()}"
                            pingResult = withContext(Dispatchers.IO) {
                                runCatching {
                                    val t0 = System.nanoTime()
                                    httpClient.newCall(Request.Builder().url(url).head().build()).execute().use { resp ->
                                        val ms = (System.nanoTime() - t0) / 1_000_000.0
                                        "HTTP ${resp.code} · ${"%.1f".format(ms)} ms round-trip"
                                    }
                                }.getOrElse { "Failed: ${it.localizedMessage ?: "Unreachable"}" }
                            }
                            testing = false
                        }
                    },
                    enabled = !testing && host.isNotBlank()
                ) { Text("Run Ping Test") }
                Text(pingResult, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
            }
        }
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Download Speed Test", style = MaterialTheme.typography.titleMedium)
                if (testing) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                Button(
                    onClick = {
                        scope.launch {
                            testing = true
                            speedResult = "Measuring..."
                            speedResult = withContext(Dispatchers.IO) {
                                runCatching {
                                    val req = Request.Builder().url("https://speed.cloudflare.com/__down?bytes=2000000").build()
                                    val t0 = System.nanoTime()
                                    httpClient.newCall(req).execute().use { resp ->
                                        if (!resp.isSuccessful) return@runCatching "HTTP ${resp.code} error"
                                        val body = resp.body?.bytes() ?: return@runCatching "Empty response"
                                        val sec = ((System.nanoTime() - t0) / 1_000_000_000.0).coerceAtLeast(0.01)
                                        val mbps = (body.size * 8.0) / sec / 1_000_000.0
                                        "${"%.2f".format(mbps)} Mbps (${body.size / 1024} KB in ${"%.2f".format(sec)}s)"
                                    }
                                }.getOrElse { "Failed: ${it.localizedMessage ?: "No connection"}" }
                            }
                            testing = false
                        }
                    },
                    enabled = !testing
                ) { Text("Test Download Speed") }
                Text(speedResult, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
            }
        }
    }
}

@Composable
private fun DnsAndIpCard() {
    val scope = rememberCoroutineScope()
    var domain by remember { mutableStateOf("example.com") }
    var dnsOutput by remember { mutableStateOf("") }
    var ipOutput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("IP Address Information", style = MaterialTheme.typography.titleMedium)
                Button(onClick = {
                    scope.launch {
                        busy = true
                        ipOutput = withContext(Dispatchers.IO) {
                            val locals = runCatching {
                                NetworkInterface.getNetworkInterfaces().toList()
                                    .flatMap { it.inetAddresses.toList() }
                                    .filter { !it.isLoopbackAddress }
                                    .mapNotNull { it.hostAddress }
                            }.getOrDefault(emptyList())
                            val pub = runCatching {
                                httpClient.newCall(Request.Builder().url("https://api.ipify.org?format=json").build())
                                    .execute().use { r ->
                                        JSONObject(r.body?.string().orEmpty()).optString("ip", "Unavailable")
                                    }
                            }.getOrElse { "Offline / unavailable" }
                            "Public IP: $pub\nLocal IPs:\n${locals.joinToString("\n").ifBlank { "None" }}"
                        }
                        busy = false
                    }
                }, enabled = !busy) { Text("Fetch IP Info") }
                if (ipOutput.isNotBlank()) {
                    Text(ipOutput, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
                }
            }
        }
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("DNS & Domain Lookup", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(domain, { domain = it }, label = { Text("Domain (e.g. example.com)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(onClick = {
                    scope.launch {
                        busy = true
                        val host = domain.trim().removePrefix("https://").removePrefix("http://").substringBefore("/")
                        dnsOutput = withContext(Dispatchers.IO) {
                            runCatching {
                                val addrs = InetAddress.getAllByName(host)
                                val lines = addrs.map { "${it.hostAddress} (${if (it.address.size == 4) "IPv4" else "IPv6"})" }
                                val headerInfo = runCatching {
                                    httpClient.newCall(Request.Builder().url("https://$host").head().build()).execute().use { r ->
                                        val server = r.header("Server") ?: "Hidden"
                                        val ct = r.header("Content-Type") ?: "—"
                                        "HTTP ${r.code} · Server: $server\nContent-Type: $ct"
                                    }
                                }.getOrElse { "HTTPS probe unavailable" }
                                "Records for $host:\n${lines.joinToString("\n")}\n\n$headerInfo"
                            }.getOrElse { "DNS error: ${it.localizedMessage ?: "Lookup failed"}" }
                        }
                        busy = false
                    }
                }, enabled = !busy && domain.isNotBlank()) { Text("Lookup Domain") }
                if (dnsOutput.isNotBlank()) {
                    Text(dnsOutput, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
                }
            }
        }
    }
}

@Composable
private fun QrGeneratorCard() {
    val context = LocalContext.current
    var template by remember { mutableStateOf("URL") }
    var text by remember { mutableStateOf("https://nexus.app") }
    val fgOptions = listOf(
        "Black" to AndroidColor.BLACK,
        "Cobalt" to AndroidColor.parseColor("#2557D6"),
        "Emerald" to AndroidColor.parseColor("#15803D"),
        "Crimson" to AndroidColor.parseColor("#BE123C")
    )
    val bgOptions = listOf(
        "White" to AndroidColor.WHITE,
        "Ice" to AndroidColor.parseColor("#EFF6FF"),
        "Mint" to AndroidColor.parseColor("#ECFDF5"),
        "Sand" to AndroidColor.parseColor("#FEF3C7")
    )
    val sizes = listOf(256, 512, 1024)
    var fgColor by remember { mutableIntStateOf(AndroidColor.BLACK) }
    var bgColor by remember { mutableIntStateOf(AndroidColor.WHITE) }
    var marginModules by remember { mutableFloatStateOf(2f) }
    var outputSize by remember { mutableIntStateOf(512) }

    val bitmap = remember(text, fgColor, bgColor, marginModules.toInt(), outputSize) {
        QrAndDevUtils.generateQrBitmap(text, outputSize, fgColor, bgColor, marginModules.toInt())
    }

    NexusCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                val templates = listOf(
                    "URL" to "https://nexus.app",
                    "Wi-Fi" to "WIFI:T:WPA;S:MyNetwork;P:password123;;",
                    "Email" to "mailto:hello@example.com?subject=Hi",
                    "vCard" to "BEGIN:VCARD\nVERSION:3.0\nFN:Alex Rivera\nTEL:+15550100\nEND:VCARD"
                )
                items(templates) { (label, sample) ->
                    NexusFilterPill(label, template == label, {
                        template = label
                        text = sample
                    })
                }
            }
            OutlinedTextField(text, { text = it }, label = { Text("QR payload ($template)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Text("Foreground Color", style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.Start))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                items(fgOptions) { (label, color) ->
                    NexusFilterPill(label, fgColor == color, { fgColor = color })
                }
            }
            Text("Background Color", style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.Start))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                items(bgOptions) { (label, color) ->
                    NexusFilterPill(label, bgColor == color, { bgColor = color })
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Quiet-zone padding: ${marginModules.toInt()}", style = MaterialTheme.typography.labelMedium)
            }
            Slider(marginModules, { marginModules = it }, valueRange = 0f..6f, steps = 5)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                sizes.forEach { s ->
                    NexusFilterPill("${s}px", outputSize == s, { outputSize = s })
                }
            }
            if (bitmap != null) {
                Image(bitmap = bitmap.asImageBitmap(), contentDescription = "Generated QR Code", modifier = Modifier.size(220.dp))
                Button(onClick = {
                    runCatching {
                        val file = File(context.cacheDir, "nexus_qr_${outputSize}.png")
                        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(share, "Share QR Code"))
                    }
                }) { Text("Share ${outputSize}px QR PNG") }
            }
        }
    }
}

@Composable
private fun QrScannerCard() {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var decoded by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("Pick an image or take a photo containing a QR code.") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val bmp = BitmapFactory.decodeStream(stream)
                            if (bmp != null) QrAndDevUtils.decodeQrBitmap(bmp) else null
                        }
                    }.getOrNull()
                }
                if (res != null) { decoded = res; status = "QR Code decoded successfully!" }
                else { decoded = null; status = "No readable QR code found in that image." }
            }
        }
    }

    val camPreview = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) {
            val res = QrAndDevUtils.decodeQrBitmap(bmp)
            if (res != null) { decoded = res; status = "QR Code decoded from photo!" }
            else { decoded = null; status = "No QR code detected. Try getting closer with good light." }
        }
    }

    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) camPreview.launch(null)
        else status = "Camera permission denied. You can still scan from gallery."
    }

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("QR Code Scanner", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { camPerm.launch(Manifest.permission.CAMERA) }, modifier = Modifier.weight(1f)) {
                    Text("Scan Camera")
                }
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f)
                ) { Text("Pick Image") }
            }
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            decoded?.let { value ->
                NexusCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), elevation = 0.dp) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("QR", value))) }
                            }) { Text("Copy") }
                            if (value.startsWith("http://") || value.startsWith("https://")) {
                                TextButton(onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(value))) }
                                }) { Text("Open URL") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EncodeDecodeCard() {
    var input by remember { mutableStateOf("Hello NEXUS!") }
    var output by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(input, { input = it }, label = { Text("Input text") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Button(onClick = { error = null; output = runCatching { URLEncoder.encode(input, "UTF-8") }.getOrElse { error = it.message; "" } }) { Text("URL Enc") } }
                item { OutlinedButton(onClick = { error = null; output = runCatching { URLDecoder.decode(input, "UTF-8") }.getOrElse { error = it.message; "" } }) { Text("URL Dec") } }
                item { Button(onClick = { error = null; output = Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP) }) { Text("B64 Enc") } }
                item { OutlinedButton(onClick = { error = null; output = runCatching { String(Base64.decode(input.trim(), Base64.DEFAULT), Charsets.UTF_8) }.getOrElse { error = "Invalid Base64"; "" } }) { Text("B64 Dec") } }
            }
            if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (output.isNotBlank()) OutlinedTextField(output, {}, readOnly = true, label = { Text("Output") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun JsonFormatterCard() {
    var raw by remember { mutableStateOf("{\"app\":\"NEXUS\",\"version\":2}") }
    var formatted by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(raw, { raw = it }, label = { Text("JSON input") }, minLines = 4, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    runCatching {
                        val trimmed = raw.trim()
                        if (trimmed.startsWith("[")) JSONArray(trimmed).toString(2) else JSONObject(trimmed).toString(2)
                    }.onSuccess { formatted = it; status = "Valid JSON" }
                        .onFailure { status = "Invalid JSON: ${it.localizedMessage}" }
                }) { Text("Format & Validate") }
                OutlinedButton(onClick = {
                    runCatching {
                        val trimmed = raw.trim()
                        if (trimmed.startsWith("[")) JSONArray(trimmed).toString() else JSONObject(trimmed).toString()
                    }.onSuccess { formatted = it; status = "Minified" }
                        .onFailure { status = "Invalid JSON: ${it.localizedMessage}" }
                }) { Text("Minify") }
            }
            if (status.isNotBlank()) Text(status, color = if (status.startsWith("Invalid")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            if (formatted.isNotBlank()) OutlinedTextField(formatted, {}, readOnly = true, label = { Text("Result") }, minLines = 4, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PasswordToolCard() {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var length by remember { mutableFloatStateOf(16f) }
    var upper by remember { mutableStateOf(true) }
    var digits by remember { mutableStateOf(true) }
    var symbols by remember { mutableStateOf(true) }
    var password by remember { mutableStateOf(QrAndDevUtils.generatePassword(16, true, true, true, true)) }
    val strength = QrAndDevUtils.evaluatePasswordStrength(password)

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(password, { password = it }, label = { Text("Password (check strength or generate)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            LinearProgressIndicator(progress = { strength.score / 4f }, modifier = Modifier.fillMaxWidth().height(8.dp))
            Text("${strength.label} · ~${strength.entropyBits} bits entropy", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
            Text("Length: ${length.toInt()}", style = MaterialTheme.typography.labelMedium)
            Slider(length, { length = it }, valueRange = 6f..64f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Uppercase"); Switch(upper, { upper = it })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Digits"); Switch(digits, { digits = it })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Symbols"); Switch(symbols, { symbols = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { password = QrAndDevUtils.generatePassword(length.toInt(), upper, true, digits, symbols) }, modifier = Modifier.weight(1f)) {
                    Text("Generate")
                }
                OutlinedButton(onClick = {
                    scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Password", password))) }
                }) { Text("Copy") }
            }
        }
    }
}

@Composable
private fun UuidRngCaseCard() {
    var uuid by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var minS by remember { mutableStateOf("1") }
    var maxS by remember { mutableStateOf("100") }
    var rngResult by remember { mutableStateOf("—") }
    var text by remember { mutableStateOf("hello nexus utility suite") }
    val rng = remember { SecureRandom() }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("UUID v4 Generator", style = MaterialTheme.typography.titleMedium)
                Text(uuid, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
                Button(onClick = { uuid = UUID.randomUUID().toString() }) { Text("New UUID") }
            }
        }
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Random Number Generator", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(minS, { minS = it.filter { c -> c.isDigit() || c == '-' } }, label = { Text("Min") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(maxS, { maxS = it.filter { c -> c.isDigit() || c == '-' } }, label = { Text("Max") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = {
                        val a = minS.toIntOrNull() ?: 1
                        val b = maxS.toIntOrNull() ?: 100
                        val lo = minOf(a, b); val hi = maxOf(a, b)
                        rngResult = (lo + rng.nextInt((hi - lo).coerceAtLeast(0) + 1)).toString()
                    }) { Text("Roll") }
                    Text(rngResult, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMono))
                }
            }
        }
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Text Case Converter", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(text, { text = it }, label = { Text("Input") }, modifier = Modifier.fillMaxWidth())
                Text("UPPER: ${text.uppercase()}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
                Text("lower: ${text.lowercase()}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
                Text("Title: ${QrAndDevUtils.toTitleCase(text)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
                Text("camelCase: ${QrAndDevUtils.toCamelCase(text)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
                Text("snake_case: ${QrAndDevUtils.toSnakeCase(text)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
                Text("kebab-case: ${QrAndDevUtils.toKebabCase(text)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
            }
        }
    }
}

@Composable
private fun MarkdownPreviewCard() {
    var md by remember { mutableStateOf("# NEXUS Notes\n- Offline ready\n- [x] Scientific calculator\n- [ ] Review flashcards\n> **Fast** & clean with `inline code`\n```kotlin\nval nexus = \"ready\"\n```") }
    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(md, { md = it }, label = { Text("Markdown source") }, minLines = 5, modifier = Modifier.fillMaxWidth())
            Text("Preview", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            com.example.ui.components.MarkdownPreview(markdown = md)
        }
    }
}
