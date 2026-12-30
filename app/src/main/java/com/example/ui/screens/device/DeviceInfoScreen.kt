package com.example.ui.screens.device

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import java.util.Locale

private enum class DeviceTab(val label: String) {
    SPECS("Overview"),
    BATTERY("Battery"),
    SENSORS("Sensors"),
    NETWORK("Network"),
    APPS("Apps & Perms")
}

@Composable
fun DeviceInfoScreen(onBack: () -> Unit) {
    var tab by remember { mutableStateOf(DeviceTab.SPECS) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NexusSubTopBar(
            title = "Device Information",
            subtitle = "Real system telemetry · Android public APIs only",
            onBack = onBack
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(DeviceTab.entries) { t ->
                NexusFilterPill(t.label, tab == t, { tab = t })
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                when (tab) {
                    DeviceTab.SPECS -> SpecsCard()
                    DeviceTab.BATTERY -> BatteryCard()
                    DeviceTab.SENSORS -> SensorDashboard()
                    DeviceTab.NETWORK -> NetworkCard()
                    DeviceTab.APPS -> AppsAndPermissionsCard()
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun SpecsCard() {
    val context = LocalContext.current
    val dm = context.resources.displayMetrics
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = remember {
        ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
    }
    val statFs = remember { runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull() }
    val totalDisk = statFs?.totalBytes ?: 0L
    val freeDisk = statFs?.availableBytes ?: 0L

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Device & Android", style = MaterialTheme.typography.titleMedium)
                InfoRow("Manufacturer", Build.MANUFACTURER.replaceFirstChar { it.uppercase() })
                InfoRow("Model", Build.MODEL)
                InfoRow("Device / Board", "${Build.DEVICE} / ${Build.BOARD}")
                InfoRow("Android Version", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                InfoRow("Security Patch", Build.VERSION.SECURITY_PATCH)
                InfoRow("CPU Cores", "${Runtime.getRuntime().availableProcessors()}")
                InfoRow("Supported ABIs", Build.SUPPORTED_ABIS.joinToString(", ").take(28))
            }
        }
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Memory & Storage", style = MaterialTheme.typography.titleMedium)
                InfoRow("RAM Total", Formatter.formatFileSize(context, memInfo.totalMem))
                InfoRow("RAM Available", Formatter.formatFileSize(context, memInfo.availMem))
                InfoRow("Low Memory State", if (memInfo.lowMemory) "Yes" else "No")
                InfoRow("Internal Total", Formatter.formatFileSize(context, totalDisk))
                InfoRow("Internal Free", Formatter.formatFileSize(context, freeDisk))
            }
        }
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Display", style = MaterialTheme.typography.titleMedium)
                InfoRow("Resolution", "${dm.widthPixels} × ${dm.heightPixels} px")
                InfoRow("Density DPI", "${dm.densityDpi} dpi (${"%.2f".format(Locale.US, dm.density)}×)")
                InfoRow("XDPI / YDPI", "${dm.xdpi.toInt()} / ${dm.ydpi.toInt()}")
            }
        }
    }
}

@Composable
private fun BatteryCard() {
    val context = LocalContext.current
    val batteryIntent = remember {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
    val status = when (batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
        else -> "Unknown"
    }
    val health = when (batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
        BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
        else -> "Not exposed by OEM"
    }
    val tempC = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
    val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
    val tech = batteryIntent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Unknown"

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Battery Status & Health", style = MaterialTheme.typography.titleMedium)
            InfoRow("Charge Level", if (pct >= 0) "$pct%" else "Unavailable")
            InfoRow("Status", status)
            InfoRow("Health", health)
            InfoRow("Temperature", "${"%.1f".format(Locale.US, tempC)} °C")
            InfoRow("Voltage", if (voltageMv > 0) "$voltageMv mV" else "Unavailable")
            InfoRow("Technology", tech)
            Text(
                "Note: Cycle count and wear percentage are only exposed on select Android 14+ OEM devices.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SensorDashboard() {
    val context = LocalContext.current
    val sensorManager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val allSensors = remember { sensorManager.getSensorList(Sensor.TYPE_ALL) }
    var accelValues by remember { mutableStateOf("Waiting for accelerometer...") }
    var lightValue by remember { mutableStateOf("Not available") }

    DisposableEffect(sensorManager) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        accelValues = "X: ${"%.2f".format(event.values[0])}  Y: ${"%.2f".format(event.values[1])}  Z: ${"%.2f".format(event.values[2])} m/s²"
                    }
                    Sensor.TYPE_LIGHT -> {
                        lightValue = "${"%.1f".format(event.values[0])} lux"
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val light = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
        if (accel != null) sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
        if (light != null) sensorManager.registerListener(listener, light, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensorManager.unregisterListener(listener) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Live Sensor Test", style = MaterialTheme.typography.titleMedium)
                InfoRow("Accelerometer", accelValues)
                InfoRow("Ambient Light", lightValue)
            }
        }
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Available Sensors (${allSensors.size})", style = MaterialTheme.typography.titleMedium)
                allSensors.take(40).forEach { s ->
                    Text("• ${s.name} (${s.vendor})", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun NetworkCard() {
    val context = LocalContext.current
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val net = cm?.activeNetwork
    val caps = cm?.getNetworkCapabilities(net)
    val transport = when {
        caps == null -> "Offline"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
        else -> "Other"
    }
    val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    val metered = cm?.isActiveNetworkMetered == true
    val downKbps = caps?.linkDownstreamBandwidthKbps ?: 0
    val upKbps = caps?.linkUpstreamBandwidthKbps ?: 0

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Active Network", style = MaterialTheme.typography.titleMedium)
            InfoRow("Transport", transport)
            InfoRow("Internet Validated", if (validated) "Yes" else "No")
            InfoRow("Metered", if (metered) "Yes" else "No")
            InfoRow("Est. Down / Up", "$downKbps / $upKbps kbps")
        }
    }
}

@Composable
private fun AppsAndPermissionsCard() {
    val context = LocalContext.current
    val pm = context.packageManager
    val launcherApps = remember {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
            .distinctBy { it.second }
            .sortedBy { it.first.lowercase() }
    }
    val ownPermissions = remember {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            }
            info.requestedPermissions?.toList().orEmpty()
        }.getOrDefault(emptyList())
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("NEXUS Requested Permissions (${ownPermissions.size})", style = MaterialTheme.typography.titleMedium)
                ownPermissions.forEach { perm ->
                    Text("• ${perm.substringAfterLast('.')}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
                }
            }
        }
        NexusCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Visible Launcher Apps (${launcherApps.size})", style = MaterialTheme.typography.titleMedium)
                launcherApps.take(50).forEach { (label, pkg) ->
                    Text("• $label ($pkg)", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Uses Play-policy-compliant <queries> launcher visibility — not QUERY_ALL_PACKAGES.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
