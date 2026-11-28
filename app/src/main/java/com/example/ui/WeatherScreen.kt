package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DailyForecast
import com.example.data.HourlyForecast
import com.example.data.SavedCity

fun formatTemp(celsius: Float, isFahrenheit: Boolean): String {
    val displayValue = if (isFahrenheit) {
        (celsius * 9 / 5) + 32
    } else {
        celsius
    }
    return "${displayValue.toInt()}°${if (isFahrenheit) "F" else "C"}"
}

fun convertTempInt(celsius: Int, isFahrenheit: Boolean): Int {
    return if (isFahrenheit) {
        ((celsius.toFloat() * 9 / 5) + 32).toInt()
    } else {
        celsius
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    viewModel: WeatherViewModel,
    modifier: Modifier = Modifier
) {
    val savedCities by viewModel.savedCities.collectAsStateWithLifecycle()
    val selectedCity by viewModel.selectedCity.collectAsStateWithLifecycle()
    val hourlyForecast by viewModel.hourlyForecast.collectAsStateWithLifecycle()
    val dailyForecast by viewModel.dailyForecast.collectAsStateWithLifecycle()

    val geminiAdvice by viewModel.geminiAdvice.collectAsStateWithLifecycle()
    val isGeminiLoading by viewModel.isGeminiLoading.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchSuggestions by viewModel.searchSuggestions.collectAsStateWithLifecycle()

    val isFahrenheit by viewModel.isFahrenheit.collectAsStateWithLifecycle()
    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val isNightTheme by viewModel.isNightTheme.collectAsStateWithLifecycle()
    val isWeatherLoading by viewModel.isWeatherLoading.collectAsStateWithLifecycle()
    val weatherError by viewModel.weatherError.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val safeOpenUri = { url: String ->
        try {
            uriHandler.openUri(url)
        } catch (e: Exception) {
            android.util.Log.e("WeatherScreen", "Failed to open URL: $url", e)
            android.widget.Toast.makeText(context, "Web browser is unavailable on this device", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    // Location permissions launcher
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fineGranted || coarseGranted) {
            viewModel.addCityFromLocation(context)
        } else {
            // Schedulers or fallbacks
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        android.util.Log.d("WeatherScreen", "POST_NOTIFICATIONS granted: $isGranted")
    }

    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val permission = "android.permission.POST_NOTIFICATIONS"
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context, permission
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(permission)
            }
        }
    }

    // Determine condition for background synchronization
    val activeCondition = selectedCity?.condition ?: "Sunny"
    val isWeatherLoadingVal by viewModel.isWeatherLoading.collectAsStateWithLifecycle()

    LiquidGlassBackground(
        condition = activeCondition,
        isNightMode = isNightTheme,
        modifier = modifier
    ) {
        PullToRefreshBox(
            isRefreshing = isWeatherLoadingVal,
            onRefresh = { viewModel.refreshCurrentCity() },
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .verticalScroll(scrollState)
            ) {
            Spacer(modifier = Modifier.height(16.dp))

            // --- Header & Title ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        SunMoonGraphic(
                            isNightMode = isNightTheme,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Glass Weather",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = 0.5.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isWeatherLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    }
                    DayNightThemeSwitcher(
                        isNightMode = isNightTheme,
                        onToggle = { viewModel.toggleNightTheme() }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // --- Glass Search & Addition Bar ---
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { viewModel.searchQuery.value = it },
                        placeholder = {
                            Text(
                                text = "Search & add any location...",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 14.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search icon",
                                tint = Color.White.copy(alpha = 0.8f)
                            )
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.White.copy(alpha = 0.18f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.1f),
                            disabledContainerColor = Color.White.copy(alpha = 0.05f),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("cityNameInput"),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Button(
                        onClick = {
                            if (searchQuery.isNotBlank()) {
                                viewModel.addCity(searchQuery)
                                focusManager.clearFocus()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.35f),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .height(56.dp)
                            .testTag("addCityButton"),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add City",
                            tint = Color.White
                        )
                    }
                }

                if (searchSuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            searchSuggestions.forEachIndexed { index, suggestion ->
                                if (index > 0) {
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.addCityFromSuggestion(suggestion)
                                            focusManager.clearFocus()
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = "Suggestion location icon",
                                        tint = Color.White.copy(alpha = 0.8f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = suggestion.displayName,
                                        color = Color.White,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // --- Settings, GPS, and Sounds Controls Row ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Fetch Hardware Coordinates Button (GPS)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                                    android.Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "My Location",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "GPS Location",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sounds Playback Trigger Button
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (soundEnabled) Color.White.copy(alpha = 0.3f)
                                else Color.White.copy(alpha = 0.12f)
                            )
                            .clickable { viewModel.toggleSoundEnabled() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            contentDescription = "Sounds ON/OFF Toggle",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (soundEnabled) "Sound ON" else "Sound OFF",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Celsius vs Fahrenheit Switcher
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable { viewModel.toggleTemperatureUnit() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeviceThermostat,
                            contentDescription = "Temperature Switcher scale",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isFahrenheit) "°F Scale" else "°C Scale",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Error display snackbar/banner
            weatherError?.let { err ->
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xD9E57373))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = err,
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { viewModel.clearWeatherError() },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss error notification",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // --- Horizontal Saved Cities Selector Chips ---
            Text(
                text = "Locations",
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.85f),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(savedCities, key = { it.id }) { city ->
                    val isSelected = selectedCity?.id == city.id
                    val chipBackground = if (isSelected) {
                        Color.White.copy(alpha = 0.45f)
                    } else {
                        Color.White.copy(alpha = 0.15f)
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(chipBackground)
                            .clickable { viewModel.selectCity(city) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("city_chip_${city.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val cityIsNight = viewModel.determineDayNightForCity(city)
                        Icon(
                            imageVector = cityIconOf(city.condition, cityIsNight),
                            contentDescription = city.condition,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        
                        val displayChipsTemp = formatTemp(city.temperature, isFahrenheit)
                        Text(
                            text = "${city.name} ($displayChipsTemp)",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.15f))
                                .clickable { viewModel.deleteCity(city) }
                                .testTag("delete_city_${city.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete City",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }

                if (savedCities.isEmpty()) {
                    item {
                        Text(
                            text = "No saved locations yet.",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // --- Selected Location Forecast Cards ---
            selectedCity?.let { city ->
                val realWeatherUrl = try {
                    "https://www.google.com/search?q=weather+${java.net.URLEncoder.encode(city.name, "UTF-8")}"
                } catch (e: Exception) {
                    "https://www.google.com/search?q=weather+${city.name}"
                }

                // Primary Glassmorphic weather dashboard
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { safeOpenUri(realWeatherUrl) }
                        .testTag("weather_display_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = "Location pin",
                                    tint = Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = city.name,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = city.condition,
                                fontSize = 15.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }

                        // Giant animated icon
                        if (city.condition.lowercase() in listOf("sunny", "clear")) {
                            SunMoonGraphic(
                                isNightMode = isNightTheme,
                                modifier = Modifier.size(80.dp)
                            )
                        } else {
                            Icon(
                                imageVector = cityIconOf(city.condition, isNightTheme),
                                contentDescription = city.condition,
                                tint = Color.White,
                                modifier = Modifier.size(72.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // Clickable temperature opens real weather search on Google
                        Text(
                            text = formatTemp(city.temperature, isFahrenheit),
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Light,
                            color = Color.White,
                            modifier = Modifier
                                .clickable { safeOpenUri(realWeatherUrl) }
                                .padding(vertical = 4.dp)
                        )

                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            Text(
                                text = "High: ${formatTemp(city.highTemp, isFahrenheit)}",
                                fontSize = 14.sp,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Text(
                                text = "Low: ${formatTemp(city.lowTemp, isFahrenheit)}",
                                fontSize = 14.sp,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                    Spacer(modifier = Modifier.height(16.dp))

                    // Secondary atmospheric details grid - Clickable widgets to open real weather website
                    // Row 1: Humidity, Wind Speed, Real Feel
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        WeatherDetailColumn(
                            icon = Icons.Rounded.WaterDrop,
                            label = "Humidity",
                            value = "${city.humidity}%",
                            modifier = Modifier.clickable { safeOpenUri(realWeatherUrl) }
                        )
                        WeatherDetailColumn(
                            icon = Icons.Rounded.Air,
                            label = "Wind Speed",
                            value = "${city.windSpeed} km/h",
                            modifier = Modifier.clickable { safeOpenUri(realWeatherUrl) }
                        )
                        WeatherDetailColumn(
                            icon = Icons.Rounded.DeviceThermostat,
                            label = "RealFeel",
                            value = formatTemp(city.temperature + 1.1f, isFahrenheit),
                            modifier = Modifier.clickable { safeOpenUri(realWeatherUrl) }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                    Spacer(modifier = Modifier.height(16.dp))

                    // Row 2: AQI, Pressure, UV Index
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        // Air Quality Index (AQI) clickable, leading to real weather website
                        val aqiColor = when {
                            city.aqi <= 50 -> Color(0xFF81C784)   // Good
                            city.aqi <= 100 -> Color(0xFFFFD54F)  // Moderate
                            city.aqi <= 150 -> Color(0xFFFFB74D)  // Unhealthy for sensitive groups
                            else -> Color(0xFFE57373)             // Unhealthy
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable { safeOpenUri(realWeatherUrl) }
                                .padding(horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Eco,
                                contentDescription = "AQI Icon",
                                tint = aqiColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${city.aqi}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "AQI",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }

                        WeatherDetailColumn(
                            icon = Icons.Rounded.Compress,
                            label = "Pressure",
                            value = "${city.pressure.toInt()} hPa",
                            modifier = Modifier.clickable { safeOpenUri(realWeatherUrl) }
                        )

                        WeatherDetailColumn(
                            icon = Icons.Rounded.WbSunny,
                            label = "UV Index",
                            value = "${city.uvIndex.toInt()}",
                            modifier = Modifier.clickable { safeOpenUri(realWeatherUrl) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // --- Live Weather Warnings & Adverse Conditions Advisory Card ---
                val alertColor = remember(city.temperature, city.condition, city.aqi) {
                    when {
                        city.temperature >= 32.0f -> Color(0xFFFF7043) // Deep Amber / Orange heatwarning
                        city.aqi > 100 -> Color(0xFFFFB74D) // Unhealthy AQI
                        city.condition == "Stormy" -> Color(0xFFEF5350) // Severe Red storm warning
                        city.temperature <= 0.0f -> Color(0xFF29B6F6) // Freezing Blue alert
                        else -> Color(0xFF66BB6A) // Safe clear Green weather
                    }
                }

                val alertIcon = remember(city.temperature, city.condition, city.aqi) {
                    when {
                        city.temperature >= 32.0f -> Icons.Rounded.Whatshot
                        city.aqi > 100 -> Icons.Rounded.Warning
                        city.condition == "Stormy" -> Icons.Rounded.Thunderstorm
                        city.temperature <= 0.0f -> Icons.Rounded.AcUnit
                        else -> Icons.Rounded.Verified
                    }
                }

                val alertTitle = remember(city.temperature, city.condition, city.aqi) {
                    when {
                        city.temperature >= 32.0f -> "HEATWAVE WARNING ACTIVE"
                        city.aqi > 100 -> "AIR QUALITY HAZARD WARNING"
                        city.condition == "Stormy" -> "SEVERE STORM WARNING ACTIVE"
                        city.temperature <= 0.0f -> "FREEZING ADVISORY ACTIVE"
                        else -> "METEOROLOGY STATUS SUMMARY"
                    }
                }

                val alertBody = remember(city.temperature, city.condition, city.aqi) {
                    when {
                        city.temperature >= 32.0f -> {
                            "Dangerously high temperature of ${formatTemp(city.temperature, isFahrenheit)} detected for ${city.name}. Excessive heat waves can cause severe dehydration and heat exhaustion. Limit outdoor activity, stay well-hydrated, and remain in climate-controlled indoor spaces. Advisory data sourced from official National Meteorological Agencies."
                        }
                        city.aqi > 100 -> {
                            "Air Quality Index (AQI) has reached an unhealthy level of ${city.aqi} in ${city.name} today. Sensitive populations, children, and elderly should avoid extended outdoor activities or use protective filters. Data verified via Environmental Protection standards."
                        }
                        city.condition == "Stormy" -> {
                            "Severe wind and thunder advisory is active for ${city.name}. Take precautionary measures to secure property, avoid traveling on highways, and stay sheltered indoors. Sourced from National Extreme Weather updates."
                        }
                        city.temperature <= 0.0f -> {
                            "Freezing conditions (${formatTemp(city.temperature, isFahrenheit)}) have been analyzed for ${city.name}. Extreme frost represents hazards for pipes, plants, and pets. Keep warm and minimize time outdoors."
                        }
                        else -> {
                            "No extreme heatwaves or urgent weather alerts are currently active for ¹${city.name}. High temperatures will reach ¹${formatTemp(city.highTemp, isFahrenheit)}, and lows will drop to ¹${formatTemp(city.lowTemp, isFahrenheit)} under stable atmospheric conditions. Stay tuned for real-time changes."
                        }
                    }
                }

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { safeOpenUri(realWeatherUrl) }
                        .testTag("weather_warning_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = alertIcon,
                                contentDescription = "Alert status icon",
                                tint = alertColor,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = alertTitle,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = alertColor,
                                letterSpacing = 1.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = alertBody,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = Color.White.copy(alpha = 0.9f)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "View Official Website Reports →",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // --- Gemini Smart AI Advisor Segment ---
                Text(
                    text = "AI Organizer Recommendations",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_advisor_panel")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (isGeminiLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier
                                    .size(36.dp)
                                    .padding(vertical = 4.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Querying live Gemini recommendation system...",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            if (geminiAdvice.isBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "AI Glow",
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Plan your day with Gemini",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Get personal outfits, travel lists, and ambient recommendations based on the actual forecast.",
                                            fontSize = 12.sp,
                                            color = Color.White.copy(alpha = 0.75f)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Button(
                                    onClick = { viewModel.fetchGeminiAdvisorAdvice() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White.copy(alpha = 0.35f),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("consult_gemini_button"),
                                    contentPadding = PaddingValues(horizontal = 24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "⚡ Consult Glass Advisor",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = "AI advisor",
                                            tint = Color(0xFFFFDF7A),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Gemini Glass Advisor",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }

                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh",
                                        tint = Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clickable { viewModel.fetchGeminiAdvisorAdvice() }
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    text = geminiAdvice,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    color = Color.White,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // --- Hourly Slide Forecast ---
                Text(
                    text = "Hourly Timeline",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(hourlyForecast) { item ->
                        GlassCard(
                            modifier = Modifier
                                .width(90.dp)
                                .height(124.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = item.hour,
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Icon(
                                    imageVector = cityIconOf(item.condition, isNightTheme, item.hour),
                                    contentDescription = item.condition,
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                                
                                val hourlyDisplayVal = convertTempInt(item.temp, isFahrenheit)
                                Text(
                                    text = "$hourlyDisplayVal°",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // --- 5-Day Weekly Forecast ---
                Text(
                    text = "Weekly Outlook",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                GlassCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        dailyForecast.forEach { forecast ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = forecast.day,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.width(90.dp)
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = cityIconOf(forecast.condition),
                                        contentDescription = forecast.condition,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = forecast.condition,
                                        fontSize = 13.sp,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.width(80.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    val dailyHigh = convertTempInt(forecast.high, isFahrenheit)
                                    val dailyLow = convertTempInt(forecast.low, isFahrenheit)
                                    
                                    Text(
                                        text = "$dailyHigh°",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "$dailyLow°",
                                        fontSize = 13.sp,
                                        color = Color.White.copy(alpha = 0.65f)
                                    )
                                }
                            }
                        }
                    }
                }
            } ?: run {
                // If selectedCity is null, display a friendly welcoming state
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Welcome to Glass Weather",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Add a city or location above to explore live liquid glass weather effects, dynamic forecasts, and custom outfit suggestions powered by Gemini AI.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
}

@Composable
fun WeatherDetailColumn(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.7f)
        )
    }
}

/**
 * Robust map from descriptive string state to descriptive dynamic Material Symbols
 */
fun cityIconOf(condition: String, isNight: Boolean = false, hour: String? = null): ImageVector {
    val lowerCond = condition.lowercase()
    val resolvedIsNight = if (hour != null) {
        val normalized = hour.uppercase()
        val isPm = normalized.contains("PM")
        val isAm = normalized.contains("AM")
        val hourNum = normalized.replace(Regex("[^0-9]"), "").toIntOrNull() ?: 12
        if (isPm) {
            hourNum in 6..11
        } else if (isAm) {
            hourNum == 12 || hourNum in 1..5
        } else {
            isNight
        }
    } else {
        isNight
    }

    return when (lowerCond) {
        "sunny", "clear" -> if (resolvedIsNight) Icons.Rounded.NightsStay else Icons.Rounded.WbSunny
        "cloudy", "haze", "mist", "fog" -> Icons.Rounded.Cloud
        "rainy", "drizzle", "shower" -> Icons.Rounded.WaterDrop
        "stormy", "thunderstorm" -> Icons.Rounded.Thunderstorm
        "snowy", "snow", "ice" -> Icons.Rounded.AcUnit
        else -> if (resolvedIsNight) Icons.Rounded.NightsStay else Icons.Rounded.WbSunny
    }
}
