package com.example.data

import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlin.random.Random

data class HourlyForecast(
    val hour: String,
    val temp: Int,
    val condition: String
)

data class DailyForecast(
    val day: String,
    val temp: Int,
    val condition: String,
    val high: Int,
    val low: Int
)

class WeatherRepository(private val savedCityDao: SavedCityDao) {

    val savedCities: Flow<List<SavedCity>> = savedCityDao.getAllCities()

    suspend fun insertCity(city: SavedCity) {
        savedCityDao.insertCity(city)
    }

    suspend fun insertCity(
        name: String,
        condition: String,
        temp: Float,
        humidity: Int,
        wind: Float,
        high: Float,
        low: Float,
        lat: Double = 0.0,
        lon: Double = 0.0,
        aqi: Int = 42,
        pressure: Float = 1013.25f,
        uvIndex: Float = 3.0f
    ) {
        val existing = savedCityDao.getCityByName(name)
        val city = SavedCity(
            id = existing?.id ?: 0,
            name = name,
            condition = condition,
            temperature = temp,
            humidity = humidity,
            windSpeed = wind,
            highTemp = high,
            lowTemp = low,
            latitude = lat,
            longitude = lon,
            aqi = aqi,
            pressure = pressure,
            uvIndex = uvIndex,
            systemTime = System.currentTimeMillis()
        )
        savedCityDao.insertCity(city)
    }

    suspend fun deleteCityById(id: Int) {
        savedCityDao.deleteCityById(id)
    }

    suspend fun deleteCityByName(name: String) {
        savedCityDao.deleteCityByName(name)
    }

    suspend fun ensureDefaultCities() {
        val currentList = savedCityDao.getAllCities().first()
        if (currentList.isEmpty()) {
            val defaults = listOf(
                SavedCity(
                    name = "San Francisco",
                    condition = "Sunny",
                    temperature = 21.5f,
                    humidity = 62,
                    windSpeed = 12.5f,
                    highTemp = 24f,
                    lowTemp = 13f,
                    latitude = 37.7749,
                    longitude = -122.4194,
                    aqi = 38,
                    pressure = 1014.5f,
                    uvIndex = 6.2f
                ),
                SavedCity(
                    name = "Tokyo",
                    condition = "Cloudy",
                    temperature = 18.0f,
                    humidity = 75,
                    windSpeed = 8.0f,
                    highTemp = 21f,
                    lowTemp = 14f,
                    latitude = 35.6762,
                    longitude = 139.6503,
                    aqi = 28,
                    pressure = 1018.0f,
                    uvIndex = 2.1f
                ),
                SavedCity(
                    name = "London",
                    condition = "Rainy",
                    temperature = 11.5f,
                    humidity = 88,
                    windSpeed = 15.2f,
                    highTemp = 14f,
                    lowTemp = 9f,
                    latitude = 51.5074,
                    longitude = -0.1278,
                    aqi = 32,
                    pressure = 1009.2f,
                    uvIndex = 1.0f
                ),
                SavedCity(
                    name = "Miami",
                    condition = "Stormy",
                    temperature = 28.5f,
                    humidity = 82,
                    windSpeed = 22.0f,
                    highTemp = 31f,
                    lowTemp = 25f,
                    latitude = 25.7617,
                    longitude = -80.1918,
                    aqi = 45,
                    pressure = 1012.0f,
                    uvIndex = 5.5f
                ),
                SavedCity(
                    name = "Reykjavik",
                    condition = "Snowy",
                    temperature = -1.2f,
                    humidity = 95,
                    windSpeed = 18.0f,
                    highTemp = 2f,
                    lowTemp = -5f,
                    latitude = 64.1466,
                    longitude = -21.9426,
                    aqi = 12,
                    pressure = 1002.5f,
                    uvIndex = 0.5f
                )
            )
            for (city in defaults) {
                savedCityDao.insertCity(city)
            }
        }
    }

    /**
     * Attempts to refresh the selected city weather from the live API
     */
    suspend fun fetchLiveWeather(lat: Double, lon: Double): CompleteWeatherData? {
        return WeatherApiService.fetchWeatherAndAqi(lat, lon)
    }

    /**
     * Resolves a query using geocoding, and outputs a complete Live SavedCity
     */
    suspend fun searchAndCreateCity(query: String): SavedCity? {
        val geo = WeatherApiService.searchCityCoordinates(query) ?: return null
        val (formattedName, lat, lon) = geo
        
        val weather = WeatherApiService.fetchWeatherAndAqi(lat, lon) ?: return null
        
        return SavedCity(
            name = formattedName,
            condition = weather.condition,
            temperature = weather.temperature,
            humidity = weather.humidity,
            windSpeed = weather.windSpeed,
            highTemp = weather.highTemp,
            lowTemp = weather.lowTemp,
            latitude = lat,
            longitude = lon,
            aqi = weather.aqi,
            pressure = weather.pressure,
            uvIndex = weather.uvIndex
        )
    }

    /**
     * Generates a realistic hourly weather forecast for a given condition & temperature
     */
    fun generateHourlyForecast(condition: String, baseTemp: Int): List<HourlyForecast> {
        val hours = listOf("Now", "2 PM", "4 PM", "6 PM", "8 PM", "10 PM", "Midnight", "2 AM", "4 AM", "6 AM", "8 AM", "10 AM")
        return hours.mapIndexed { index, hour ->
            val tempOffset = when (index) {
                in 1..3 -> 2  // Afternoon warmer
                in 4..7 -> -3 // Evening cooling down
                else -> -5    // Late night/morning cold
            }
            val randomOffset = Random.nextInt(-1, 2)
            val hourlyCondition = if (index > 4 && condition == "Sunny") "Cloudy" else condition
            HourlyForecast(
                hour = hour,
                temp = baseTemp + tempOffset + randomOffset,
                condition = hourlyCondition
            )
        }
    }

    /**
     * Generates a realistic 5-day weather forecast
     */
    fun generateDailyForecast(condition: String, baseTemp: Int): List<DailyForecast> {
        val days = listOf("Today", "Tomorrow", "Saturday", "Sunday", "Monday", "Tuesday", "Wednesday")
        return days.mapIndexed { index, day ->
            val tempOffset = Random.nextInt(-3, 4)
            val dayTemp = baseTemp + tempOffset
            val dailyCondition = when {
                index == 0 -> condition
                index % 3 == 0 -> "Cloudy"
                index % 4 == 0 -> "Rainy"
                else -> condition
            }
            DailyForecast(
                day = day,
                temp = dayTemp,
                condition = dailyCondition,
                high = dayTemp + Random.nextInt(2, 5),
                low = dayTemp - Random.nextInt(3, 6)
            )
        }
    }

    /**
     * Creates weather info for a newly searched city (fallback)
     */
    fun createRandomCityWeather(name: String): SavedCity {
        val conditions = listOf("Sunny", "Cloudy", "Rainy", "Stormy", "Snowy")
        val randCondition = conditions.random()
        val temp = when (randCondition) {
            "Sunny" -> Random.nextDouble(20.0, 32.0)
            "Cloudy" -> Random.nextDouble(12.0, 22.0)
            "Rainy" -> Random.nextDouble(8.0, 18.0)
            "Stormy" -> Random.nextDouble(15.0, 27.0)
            else -> Random.nextDouble(-8.0, 3.0) // Snowy
        }.toFloat()

        return SavedCity(
            name = name,
            condition = randCondition,
            temperature = Math.round(temp * 10) / 10f,
            humidity = Random.nextInt(40, 99),
            windSpeed = (Random.nextDouble(2.0, 25.0) * 10).toInt() / 10f,
            highTemp = (temp + Random.nextDouble(1.0, 4.0)).toFloat(),
            lowTemp = (temp - Random.nextDouble(2.0, 6.0)).toFloat(),
            latitude = 0.0,
            longitude = 0.0,
            aqi = Random.nextInt(15, 120),
            pressure = Random.nextInt(990, 1025).toFloat(),
            uvIndex = if (randCondition == "Sunny") Random.nextInt(5, 11).toFloat() else Random.nextInt(0, 4).toFloat(),
            systemTime = System.currentTimeMillis()
        )
    }
}
