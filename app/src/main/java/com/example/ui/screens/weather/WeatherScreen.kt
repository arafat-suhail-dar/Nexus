package com.example.ui.screens.weather

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocationHelper
import com.example.core.TimeFormatters
import com.example.data.remote.DailyForecastPoint
import com.example.data.remote.HourlyForecastPoint
import com.example.data.remote.WeatherSnapshot
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusEmptyState
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusSectionHeader
import com.example.ui.components.NexusStatusBadge
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NexusAmber
import com.example.ui.theme.NexusAmberLight
import com.example.ui.theme.NexusCobalt
import com.example.ui.theme.NexusCobaltLight
import com.example.ui.theme.NexusEmerald
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun WeatherScreen(
    viewModel: WeatherViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val searchInput by viewModel.searchInput.collectAsStateWithLifecycle()
    val savedCities by viewModel.savedCities.collectAsStateWithLifecycle()
    val useCelsius by viewModel.useCelsius.collectAsStateWithLifecycle()
    val locationStatus by viewModel.locationStatus.collectAsStateWithLifecycle()
    val history by viewModel.weatherHistory.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var askedLocationOnce by rememberSaveable { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.fetchWeatherForCurrentLocation(context)
        } else {
            viewModel.onLocationPermissionDenied()
        }
    }

    val requestCurrentLocation: () -> Unit = {
        if (LocationHelper.hasLocationPermission(context)) {
            viewModel.fetchWeatherForCurrentLocation(context)
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        if (!askedLocationOnce) {
            askedLocationOnce = true
            if (LocationHelper.hasLocationPermission(context)) {
                viewModel.fetchWeatherForCurrentLocation(context)
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    )
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NexusSubTopBar(
            title = "Weather",
            subtitle = "7-day, hourly, AQI & alerts",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = requestCurrentLocation,
                    modifier = Modifier.testTag("weather_my_location_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Use current location",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(
                    onClick = viewModel::toggleUnit,
                    modifier = Modifier.testTag("weather_unit_toggle")
                ) {
                    Text(if (useCelsius) "°C" else "°F", fontWeight = FontWeight.Bold)
                }
                IconButton(
                    onClick = viewModel::refresh,
                    modifier = Modifier.testTag("weather_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh weather",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Search location input
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchInput,
                        onValueChange = viewModel::updateSearchInput,
                        placeholder = { Text("Search city...", maxLines = 1) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.searchCity() }),
                        modifier = Modifier.weight(1f).testTag("weather_search_input")
                    )
                    Button(
                        onClick = viewModel::searchCity,
                        enabled = searchInput.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(54.dp).testTag("weather_search_button")
                    ) {
                        Text("Go")
                    }
                }
            }

            // Saved cities chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(savedCities, key = { it }) { city ->
                        val activeCityName = (state as? WeatherUiState.Content)?.snapshot?.cityName
                        NexusFilterPill(
                            label = city,
                            selected = activeCityName.equals(city, ignoreCase = true),
                            onClick = { viewModel.selectCity(city) },
                            testTag = "weather_city_${city.lowercase().replace(" ", "_")}"
                        )
                    }
                }
            }

            if (locationStatus != null) {
                item {
                    NexusCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        elevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = locationStatus.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = requestCurrentLocation,
                                modifier = Modifier.testTag("weather_grant_location_button")
                            ) {
                                Text("Enable")
                            }
                        }
                    }
                }
            }

            when (val current = state) {
                is WeatherUiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(strokeWidth = 2.5.dp)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Fetching live conditions...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is WeatherUiState.Error -> {
                    item {
                        NexusCard(elevation = 1.dp) {
                            NexusEmptyState(
                                icon = Icons.Outlined.CloudOff,
                                title = if (current.isOffline) "Offline" else "Couldn't load weather",
                                message = current.message,
                                action = {
                                    Button(
                                        onClick = viewModel::refresh,
                                        modifier = Modifier.testTag("weather_retry_button")
                                    ) {
                                        Text("Retry")
                                    }
                                }
                            )
                        }
                    }
                }

                is WeatherUiState.Content -> {
                    val snap = current.snapshot
                    if (current.notice != null) {
                        item {
                            NexusCard(
                                containerColor = NexusAmberLight,
                                borderColor = NexusAmber.copy(alpha = 0.25f),
                                elevation = 0.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudOff,
                                        contentDescription = null,
                                        tint = NexusAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = current.notice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NexusAmber
                                    )
                                }
                            }
                        }
                    }

                    // Weather alerts banner
                    if (snap.alerts.isNotEmpty()) {
                        items(snap.alerts) { alert ->
                            NexusCard(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.3f),
                                elevation = 0.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = "Weather alert",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${alert.event} (${alert.severity})",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Text(
                                            text = alert.headline,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        WeatherHeroCard(snapshot = snap, useCelsius = useCelsius)
                    }

                    // Primary metrics row
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            WeatherMetricCard(
                                icon = Icons.Outlined.WaterDrop,
                                label = "Humidity",
                                value = "${snap.humidity}%",
                                modifier = Modifier.weight(1f)
                            )
                            WeatherMetricCard(
                                icon = Icons.Outlined.Air,
                                label = "Wind",
                                value = "${snap.windSpeedKmh.roundToInt()} km/h",
                                modifier = Modifier.weight(1f)
                            )
                            WeatherMetricCard(
                                icon = Icons.Outlined.DeviceThermostat,
                                label = "Feels like",
                                value = formatTemp(snap.feelsLikeCelsius, useCelsius),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Environment row: Rain, UV, Precipitation
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            WeatherMetricCard(
                                icon = Icons.Outlined.Umbrella,
                                label = "Rain Chance",
                                value = "${snap.rainChancePct}%",
                                modifier = Modifier.weight(1f)
                            )
                            WeatherMetricCard(
                                icon = Icons.Outlined.WbSunny,
                                label = "UV Index",
                                value = String.format(Locale.US, "%.1f", snap.uvIndex),
                                modifier = Modifier.weight(1f)
                            )
                            WeatherMetricCard(
                                icon = Icons.Outlined.WaterDrop,
                                label = "Precip",
                                value = String.format(Locale.US, "%.1f mm", snap.precipMm),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Air Quality & Sun times card
                    if (snap.aqiEpaIndex != null || snap.sunrise.isNotBlank()) {
                        item {
                            NexusCard(elevation = 1.dp) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Air Quality (US EPA)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val aqiLabel = aqiLabel(snap.aqiEpaIndex)
                                        Text(
                                            text = if (snap.aqiEpaIndex != null) "${snap.aqiEpaIndex} · $aqiLabel" else "Not reported",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if ((snap.aqiEpaIndex ?: 0) <= 2) NexusEmerald else NexusAmber
                                        )
                                        snap.pm25?.let {
                                            Text(
                                                text = "PM2.5: ${String.format(Locale.US, "%.1f", it)} µg/m³",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (snap.sunrise.isNotBlank() || snap.sunset.isNotBlank()) {
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Outlined.WbTwilight,
                                                    contentDescription = null,
                                                    tint = NexusAmber,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "Sun Cycle",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = "↑ ${snap.sunrise.ifBlank { "—" }}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "↓ ${snap.sunset.ifBlank { "—" }}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Hourly forecast
                    if (snap.hourlyForecast.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                NexusSectionHeader(title = "Hourly Forecast (24h)")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(snap.hourlyForecast) { point ->
                                        HourlyCard(point = point, useCelsius = useCelsius)
                                    }
                                }
                            }
                        }
                    }

                    // 7-day forecast
                    if (snap.dailyForecast.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                NexusSectionHeader(title = "${snap.dailyForecast.size}-Day Forecast")
                                NexusCard(elevation = 1.dp) {
                                    Column {
                                        snap.dailyForecast.forEachIndexed { idx, day ->
                                            DailyForecastRow(day = day, useCelsius = useCelsius)
                                            if (idx < snap.dailyForecast.lastIndex) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        NexusCard(elevation = 0.5.dp) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Source: ${snap.sourceLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    NexusStatusBadge(
                                        text = if (snap.isFromCache) "Cached" else "Live",
                                        containerColor = if (snap.isFromCache) NexusAmberLight else NexusCobaltLight,
                                        contentColor = if (snap.isFromCache) NexusAmber else NexusCobalt
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Updated ${TimeFormatters.formatRelativeTime(snap.updatedAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!viewModel.hasCustomKey) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Add WEATHER_API_KEY (WeatherAPI.com) in AI Studio Secrets to enable live updates.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Locally saved weather history
            if (history.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        NexusSectionHeader(title = "Recent Weather History")
                        NexusCard(elevation = 0.5.dp) {
                            Column {
                                history.take(6).forEachIndexed { index, entry ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.cityName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${entry.condition} · ${entry.humidity}% · ${TimeFormatters.formatRelativeTime(entry.recordedAt)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = formatTemp(entry.tempCelsius, useCelsius),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (index < history.take(6).lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun HourlyCard(point: HourlyForecastPoint, useCelsius: Boolean) {
    NexusCard(elevation = 0.5.dp, modifier = Modifier.width(74.dp)) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = point.timeLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = conditionIcon(point.conditionCode),
                contentDescription = point.conditionCode,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = formatTemp(point.tempCelsius, useCelsius),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${point.rainChancePct}%",
                style = MaterialTheme.typography.labelSmall,
                color = NexusCobalt
            )
        }
    }
}

@Composable
private fun DailyForecastRow(day: DailyForecastPoint, useCelsius: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1.2f)) {
            Text(
                text = day.date,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = day.condition,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = conditionIcon(day.conditionCode),
                contentDescription = day.condition,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "${day.rainChancePct}%",
                style = MaterialTheme.typography.labelSmall,
                color = NexusCobalt
            )
        }
        Text(
            text = "${formatTemp(day.minTempCelsius, useCelsius)} / ${formatTemp(day.maxTempCelsius, useCelsius)}",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

@Composable
private fun WeatherHeroCard(snapshot: WeatherSnapshot, useCelsius: Boolean) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_weather_minimal_1798460221007)
    } else null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_hero_card"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_weather_minimal_1798460221007,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .alpha(0.55f)
                    .clip(RoundedCornerShape(24.dp))
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = Color(0xFF111318),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = buildString {
                                append(snapshot.cityName)
                                if (snapshot.country.isNotBlank()) append(", ${snapshot.country}")
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF111318)
                        )
                    }
                    Icon(
                        imageVector = conditionIcon(snapshot.conditionCode),
                        contentDescription = snapshot.condition,
                        tint = NexusCobalt,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(Modifier.height(24.dp))

                Text(
                    text = formatTemp(snapshot.tempCelsius, useCelsius),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFF111318)
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = snapshot.condition,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF2B313C)
                    )
                    Text(
                        text = "H: ${formatTemp(snapshot.tempMaxCelsius, useCelsius)}  L: ${formatTemp(snapshot.tempMinCelsius, useCelsius)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                        color = Color(0xFF3E4554)
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherMetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    NexusCard(elevation = 1.dp, modifier = modifier) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun aqiLabel(epaIndex: Int?): String = when (epaIndex) {
    1 -> "Good"
    2 -> "Moderate"
    3 -> "Sensitive"
    4 -> "Unhealthy"
    5 -> "Very Unhealthy"
    6 -> "Hazardous"
    else -> "Unknown"
}

private fun formatTemp(celsius: Double, useCelsius: Boolean): String {
    val value = if (useCelsius) celsius else celsius * 9.0 / 5.0 + 32.0
    val unit = if (useCelsius) "°C" else "°F"
    return "${value.roundToInt()}$unit"
}

private fun conditionIcon(code: String): ImageVector = when (code) {
    "clear" -> Icons.Rounded.WbSunny
    "cloudy" -> Icons.Rounded.Cloud
    "rain" -> Icons.Rounded.Grain
    "storm" -> Icons.Rounded.Thunderstorm
    "snow" -> Icons.Rounded.AcUnit
    "fog" -> Icons.Rounded.WbCloudy
    else -> Icons.Rounded.WbCloudy
}
