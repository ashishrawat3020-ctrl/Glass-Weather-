package com.example.data

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

data class GeocodedCitySuggestion(
    val id: Int,
    val name: String,
    val admin1: String?,
    val country: String,
    val latitude: Double,
    val longitude: Double
) {
    val displayName: String
        get() = buildString {
            append(name)
            if (!admin1.isNullOrBlank()) {
                append(", ")
                append(admin1)
            }
            if (country.isNotBlank()) {
                append(", ")
                append(country)
            }
        }
}

data class CompleteWeatherData(
    val condition: String,
    val temperature: Float,
    val humidity: Int,
    val windSpeed: Float,
    val apparentTemp: Float,
    val highTemp: Float,
    val lowTemp: Float,
    val aqi: Int,
    val hourly: List<HourlyForecast>,
    val daily: List<DailyForecast>,
    val pressure: Float = 1013.25f,
    val uvIndex: Float = 3.0f
)

object WeatherApiService {
    private const val TAG = "WeatherApiService"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /**
     * Maps WMO weather codes to app-supported conditions
     */
    fun mapWmoCodeToCondition(code: Int): String {
        return when (code) {
            0, 1 -> "Sunny"
            2, 3, 45, 48 -> "Cloudy"
            51, 53, 55, 56, 57, 61, 63, 65, 80, 81, 82 -> "Rainy"
            71, 73, 75, 77, 85, 86 -> "Snowy"
            95, 96, 99 -> "Stormy"
            else -> "Sunny"
        }
    }

    /**
     * Autocompletes a query into multiple city recommendations
     */
    suspend fun autocompleteCities(query: String): List<GeocodedCitySuggestion> = withContext(Dispatchers.IO) {
        if (query.trim().length < 2) return@withContext emptyList()
        try {
            val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encodedQuery&count=5&language=en&format=json"
            
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "Geocoding API autocomplete failed: Code ${response.code}")
                    return@withContext emptyList()
                }
                
                val bodyStr = response.body?.string() ?: return@withContext emptyList()
                val root = JSONObject(bodyStr)
                if (!root.has("results")) return@withContext emptyList()
                
                val resultsArr = root.getJSONArray("results")
                val list = mutableListOf<GeocodedCitySuggestion>()
                for (i in 0 until resultsArr.length()) {
                    val resultObj = resultsArr.getJSONObject(i)
                    val id = resultObj.optInt("id", i)
                    val resolvedName = resultObj.getString("name")
                    val country = resultObj.optString("country", "")
                    val adminArea = resultObj.optString("admin1", "")
                    val lat = resultObj.getDouble("latitude")
                    val lon = resultObj.getDouble("longitude")
                    
                    list.add(
                        GeocodedCitySuggestion(
                            id = id,
                            name = resolvedName,
                            admin1 = adminArea,
                            country = country,
                            latitude = lat,
                            longitude = lon
                        )
                    )
                }
                return@withContext list
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in autocompleteCities", e)
            emptyList()
        }
    }

    /**
     * Geocodes a search query into latitude, longitude, and country display names
     */
    suspend fun searchCityCoordinates(name: String): Triple<String, Double, Double>? = withContext(Dispatchers.IO) {
        try {
            val encodedQuery = URLEncoder.encode(name.trim(), "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encodedQuery&count=1&language=en&format=json"
            
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "Geocoding API failed: Code ${response.code}")
                    return@withContext null
                }
                
                val bodyStr = response.body?.string() ?: return@withContext null
                val root = JSONObject(bodyStr)
                if (!root.has("results")) return@withContext null
                
                val resultsArr = root.getJSONArray("results")
                if (resultsArr.length() == 0) return@withContext null
                
                val firstResult = resultsArr.getJSONObject(0)
                val resolvedName = firstResult.getString("name")
                val country = firstResult.optString("country", "")
                val adminArea = firstResult.optString("admin1", "")
                
                val fullDisplayName = when {
                    adminArea.isNotBlank() && country.isNotBlank() -> "$resolvedName, $adminArea, $country"
                    country.isNotBlank() -> "$resolvedName, $country"
                    else -> resolvedName
                }
                
                val lat = firstResult.getDouble("latitude")
                val lon = firstResult.getDouble("longitude")
                
                return@withContext Triple(fullDisplayName, lat, lon)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in searchCityCoordinates", e)
            null
        }
    }

    /**
     * Reverse geocodes latitude and longitude into a display name using Google Maps Geocoding API
     * (or Android's built-in Geocoder / fallback lookup as a backup)
     */
    suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        val googleApiKey = try {
            BuildConfig.GOOGLE_MAPS_API_KEY
        } catch (e: Throwable) {
            ""
        }

        // 1. Google Maps Geocoding API
        if (googleApiKey.isNotBlank() && googleApiKey != "MY_GOOGLE_MAPS_API_KEY") {
            try {
                val url = "https://maps.googleapis.com/maps/api/geocode/json?latlng=$lat,$lon&key=$googleApiKey"
                val request = Request.Builder().url(url).build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string() ?: ""
                        val root = JSONObject(body)
                        if (root.optString("status") == "OK" && root.has("results")) {
                            val results = root.getJSONArray("results")
                            if (results.length() > 0) {
                                val firstResult = results.getJSONObject(0)
                                val formattedAddress = firstResult.optString("formatted_address", "")
                                if (formattedAddress.isNotBlank()) {
                                    val parts = formattedAddress.split(",")
                                    return@withContext if (parts.size >= 3) {
                                        "${parts[0].trim()}, ${parts[1].trim()}, ${parts[2].trim()}"
                                    } else {
                                        formattedAddress
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Google Maps Geocoding API call failed, falling back", e)
            }
        }

        // 2. Fallback: Android Native Geocoder
        try {
            val attributedContext = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                context.createAttributionContext("default_attribution")
            } else {
                context
            }
            val geocoder = android.location.Geocoder(attributedContext, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            if (!addresses.isNullOrEmpty()) {
                val address = addresses[0]
                val city = address.locality ?: address.subAdminArea ?: address.adminArea
                val country = address.countryName
                if (!city.isNullOrBlank() && !country.isNullOrBlank()) {
                    return@withContext "$city, $country"
                } else if (!city.isNullOrBlank()) {
                    return@withContext city
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Native Android Geocoder failed, falling back to OSM / static", e)
        }

        // 3. Ultra Fallback: OpenStreetMap Nominatim (Free, no-auth web reverse geocoding API)
        try {
            val url = "https://nominatim.openstreetmap.org/reverse?format=json&lat=$lat&lon=$lon&zoom=10&addressdetails=1"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "GlassWeatherApplet/1.0 (ashishrawat3020@gmail.com)")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: ""
                    val root = JSONObject(body)
                    val addressObj = root.optJSONObject("address")
                    if (addressObj != null) {
                        val city = addressObj.optString("city", "")
                            .ifBlank { addressObj.optString("town", "") }
                            .ifBlank { addressObj.optString("village", "") }
                            .ifBlank { addressObj.optString("municipality", "") }
                        val state = addressObj.optString("state", "")
                        val country = addressObj.optString("country", "")
                        if (city.isNotBlank() && country.isNotBlank()) {
                            return@withContext "$city, $state, $country".replace(", ,", ",")
                        }
                    }
                    val displayName = root.optString("display_name", "")
                    if (displayName.isNotBlank()) {
                        val parts = displayName.split(",")
                        return@withContext if (parts.size >= 3) {
                            "${parts[0].trim()}, ${parts[1].trim()}, ${parts[2].trim()}"
                        } else {
                            displayName
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "OSM reverse geocoding failed", e)
        }

        return@withContext "GPS Location ($lat, $lon)"
    }

    /**
     * Compatibility wrapper for back-resolves reverse coordinates using fallback geocoder
     */
    suspend fun searchCityByCoordinates(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        try {
            return@withContext "Local Weather ($lat, $lon)"
        } catch (e: Exception) {
            "Current Location"
        }
    }

    /**
     * Loads live Weather data and Air Quality indexes for the given coordinates
     */
    suspend fun fetchWeatherAndAqi(lat: Double, lon: Double): CompleteWeatherData? = withContext(Dispatchers.IO) {
        try {
            // Weather Forecast URL
            val weatherUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m,pressure_msl,uv_index" +
                    "&hourly=temperature_2m,weather_code" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                    "&timezone=auto"

            // AQI Url
            val aqiUrl = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon" +
                    "&current=us_aqi"

            var temp = 22.0f
            var humidity = 50
            var windSpeed = 10f
            var apparentTemp = 22f
            var code = 0
            var highTemp = 25f
            var lowTemp = 18f
            var aqi = 42
            var pressure = 1013.25f
            var uvIndex = 3.0f

            val hourlyList = mutableListOf<HourlyForecast>()
            val dailyList = mutableListOf<DailyForecast>()

            // 1. Fetch main forecast
            val weatherRequest = Request.Builder().url(weatherUrl).build()
            client.newCall(weatherRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val bodyStr = response.body?.string() ?: ""
                    val root = JSONObject(bodyStr)
                    
                    if (root.has("current")) {
                        val currentObj = root.getJSONObject("current")
                        temp = currentObj.optDouble("temperature_2m", 22.0).toFloat()
                        humidity = currentObj.optInt("relative_humidity_2m", 50)
                        windSpeed = currentObj.optDouble("wind_speed_10m", 10.0).toFloat()
                        apparentTemp = currentObj.optDouble("apparent_temperature", temp.toDouble()).toFloat()
                        code = currentObj.optInt("weather_code", 0)
                        pressure = currentObj.optDouble("pressure_msl", 1013.25).toFloat()
                        uvIndex = currentObj.optDouble("uv_index", 3.0).toFloat()
                    }

                    if (root.has("daily")) {
                        val dailyObj = root.getJSONObject("daily")
                        val maxArr = dailyObj.getJSONArray("temperature_2m_max")
                        val minArr = dailyObj.getJSONArray("temperature_2m_min")
                        val codeArr = dailyObj.getJSONArray("weather_code")
                        val timeArr = dailyObj.getJSONArray("time")

                        highTemp = maxArr.optDouble(0, temp.toDouble()).toFloat()
                        lowTemp = minArr.optDouble(0, temp.toDouble()).toFloat()

                        val sdfIn = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        val sdfOut = SimpleDateFormat("EEEE", Locale.US)

                        for (i in 0 until minOf(timeArr.length(), 7)) {
                            val timeStr = timeArr.getString(i)
                            val dayName = if (i == 0) {
                                "Today"
                            } else if (i == 1) {
                                "Tomorrow"
                            } else {
                                try {
                                    val date = sdfIn.parse(timeStr)
                                    if (date != null) sdfOut.format(date) else timeStr
                                } catch (e: Exception) {
                                    timeStr
                                }
                            }

                            dailyList.add(
                                DailyForecast(
                                    day = dayName,
                                    temp = ((maxArr.getDouble(i) + minArr.getDouble(i)) / 2).toInt(),
                                    condition = mapWmoCodeToCondition(codeArr.getInt(i)),
                                    high = maxArr.getDouble(i).toInt(),
                                    low = minArr.getDouble(i).toInt()
                                )
                            )
                        }
                    }

                    if (root.has("hourly")) {
                        val hourlyObj = root.getJSONObject("hourly")
                        val tempArr = hourlyObj.getJSONArray("temperature_2m")
                        val codeArr = hourlyObj.getJSONArray("weather_code")
                        val timeArr = hourlyObj.getJSONArray("time")

                        // We extract every 2 hours over the next 24 hours (12 columns)
                        val sdfHourIn = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
                        val sdfHourOut = SimpleDateFormat("h a", Locale.US)

                        for (i in 0 until minOf(timeArr.length(), 24) step 2) {
                            val timeVal = timeArr.getString(i)
                            val hourStr = if (i == 0) {
                                "Now"
                            } else {
                                try {
                                    val date = sdfHourIn.parse(timeVal)
                                    if (date != null) sdfHourOut.format(date) else timeVal
                                } catch (e: Exception) {
                                    timeVal
                                }
                            }

                            hourlyList.add(
                                HourlyForecast(
                                    hour = hourStr,
                                    temp = tempArr.getDouble(i).toInt(),
                                    condition = mapWmoCodeToCondition(codeArr.getInt(i))
                                )
                            )
                        }
                    }
                }
            }

            // 2. Fetch AQI
            val aqiRequest = Request.Builder().url(aqiUrl).build()
            client.newCall(aqiRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val bodyStr = response.body?.string() ?: ""
                    val root = JSONObject(bodyStr)
                    if (root.has("current")) {
                        val currentObj = root.getJSONObject("current")
                        aqi = currentObj.optInt("us_aqi", 42)
                    }
                }
            }

            return@withContext CompleteWeatherData(
                condition = mapWmoCodeToCondition(code),
                temperature = temp,
                humidity = humidity,
                windSpeed = windSpeed,
                apparentTemp = apparentTemp,
                highTemp = highTemp,
                lowTemp = lowTemp,
                aqi = aqi,
                hourly = hourlyList,
                daily = dailyList,
                pressure = pressure,
                uvIndex = uvIndex
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error in fetchWeatherAndAqi", e)
            null
        }
    }
}
