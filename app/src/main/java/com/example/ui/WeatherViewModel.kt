package com.example.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

@OptIn(FlowPreview::class)
class WeatherViewModel(
    application: Application,
    private val repository: WeatherRepository
) : AndroidViewModel(application) {

    // List of reactive saved locations
    val savedCities: StateFlow<List<SavedCity>> = repository.savedCities
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Current city we are visualizing details for
    private val _selectedCity = MutableStateFlow<SavedCity?>(null)
    val selectedCity: StateFlow<SavedCity?> = _selectedCity.asStateFlow()

    // Hourly and 5-Day lists generated on rotation/selection
    private val _hourlyForecast = MutableStateFlow<List<HourlyForecast>>(emptyList())
    val hourlyForecast: StateFlow<List<HourlyForecast>> = _hourlyForecast.asStateFlow()

    private val _dailyForecast = MutableStateFlow<List<DailyForecast>>(emptyList())
    val dailyForecast: StateFlow<List<DailyForecast>> = _dailyForecast.asStateFlow()

    // Gemini API states
    private val _geminiAdvice = MutableStateFlow<String>("")
    val geminiAdvice: StateFlow<String> = _geminiAdvice.asStateFlow()

    private val _isGeminiLoading = MutableStateFlow(false)
    val isGeminiLoading: StateFlow<Boolean> = _isGeminiLoading.asStateFlow()

    // Search query
    val searchQuery = MutableStateFlow("")

    // List of geocoded city suggestions depending on user input
    private val _searchSuggestions = MutableStateFlow<List<GeocodedCitySuggestion>>(emptyList())
    val searchSuggestions: StateFlow<List<GeocodedCitySuggestion>> = _searchSuggestions.asStateFlow()

    // Settings & Live API Status flows
    val isFahrenheit = MutableStateFlow(false)
    val soundEnabled = MutableStateFlow(false)
    val isNightTheme = MutableStateFlow(false)
    val isWeatherLoading = MutableStateFlow(false)
    val weatherError = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            try {
                // Guarantee default locations are loaded
                repository.ensureDefaultCities()

                // Auto-select first city
                savedCities.collectLatest { cities ->
                    if (_selectedCity.value == null && cities.isNotEmpty()) {
                        selectCity(cities[0])
                    } else if (_selectedCity.value != null) {
                        val updated = cities.find { it.name == _selectedCity.value?.name }
                        if (updated != null) {
                            _selectedCity.value = updated
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("WeatherViewModel", "Failed DB or flow initialization during startup", e)
                weatherError.value = "Storage or location initialization error: ${e.localizedMessage}"
            }
        }

        // Debounce search query changes to suggest locations automatically
        viewModelScope.launch {
            searchQuery
                .debounce(300)
                .distinctUntilChanged()
                .collectLatest { query ->
                    if (query.trim().length >= 2) {
                        try {
                            val results = WeatherApiService.autocompleteCities(query)
                            _searchSuggestions.value = results
                        } catch (e: Exception) {
                            Log.e("WeatherViewModel", "Failed during fetching of autocomplete results", e)
                        }
                    } else {
                        _searchSuggestions.value = emptyList()
                    }
                }
        }
    }

    fun determineDayNightForCity(city: SavedCity): Boolean {
        if (city.latitude == 0.0 && city.longitude == 0.0) {
            val localHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            return localHour < 6 || localHour >= 18
        }
        try {
            val utcTime = System.currentTimeMillis()
            val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            calendar.timeInMillis = utcTime
            
            val hourOffset = Math.round(city.longitude / 15.0).toInt()
            calendar.add(Calendar.HOUR_OF_DAY, hourOffset)
            val localHour = calendar.get(Calendar.HOUR_OF_DAY)
            
            return localHour < 6 || localHour >= 18
        } catch (e: Exception) {
            val localHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            return localHour < 6 || localHour >= 18
        }
    }

    fun selectCity(city: SavedCity) {
        _selectedCity.value = city
        // Generate forecasts
        _hourlyForecast.value = repository.generateHourlyForecast(city.condition, city.temperature.toInt())
        _dailyForecast.value = repository.generateDailyForecast(city.condition, city.temperature.toInt())
        _geminiAdvice.value = ""

        // Sense and apply day/night mode automatically
        isNightTheme.value = determineDayNightForCity(city)

        // Sound trigger logic based on active weather type
        triggerSoundPlayback(city.condition)

        // Sync with home screen widgets
        WidgetDataHelper.saveSelectedCity(
            context = getApplication(),
            city = city,
            isFahrenheit = isFahrenheit.value,
            hourly = _hourlyForecast.value,
            daily = _dailyForecast.value
        )
    }

    fun toggleTemperatureUnit() {
        isFahrenheit.value = !isFahrenheit.value
        _selectedCity.value?.let {
            WidgetDataHelper.saveSelectedCity(
                context = getApplication(),
                city = it,
                isFahrenheit = isFahrenheit.value,
                hourly = _hourlyForecast.value,
                daily = _dailyForecast.value
            )
        }
    }

    fun toggleSoundEnabled() {
        soundEnabled.value = !soundEnabled.value
        val current = _selectedCity.value
        if (current != null) {
            triggerSoundPlayback(current.condition)
        }
    }

    fun toggleNightTheme() {
        isNightTheme.value = !isNightTheme.value
    }

    private fun triggerSoundPlayback(condition: String) {
        if (soundEnabled.value) {
            AtmosphericSoundSynthesizer.startSynthesizer(condition)
        } else {
            AtmosphericSoundSynthesizer.stopSynthesizer()
        }
    }

    fun clearWeatherError() {
        weatherError.value = null
    }

    /**
     * Search coordinates and add custom locations
     */
    fun addCity(name: String) {
        if (name.isBlank()) return
        clearWeatherError()
        isWeatherLoading.value = true

        viewModelScope.launch {
            try {
                val formattedQuery = name.trim()
                // Prevent duplicate names
                val existing = savedCities.value.find { it.name.lowercase() == formattedQuery.lowercase() }
                if (existing != null) {
                    selectCity(existing)
                    searchQuery.value = ""
                    isWeatherLoading.value = false
                    return@launch
                }

                // Query live API (Geocoding + Weather + AQI)
                val newLocationCity = repository.searchAndCreateCity(formattedQuery)
                if (newLocationCity != null) {
                    repository.insertCity(newLocationCity)
                    triggerBadWeatherAlertIfNeeded(newLocationCity)
                    
                    // Force focus on this newly loaded live target
                    savedCities.firstOrNull { list ->
                        val found = list.find { it.name.lowercase() == newLocationCity.name.lowercase() }
                        if (found != null) {
                            selectCity(found)
                            true
                        } else false
                    }
                } else {
                    // Fail gracefully and use mock generator with notification fallback
                    val fallbackCity = repository.createRandomCityWeather(formattedQuery)
                    repository.insertCity(fallbackCity)
                    triggerBadWeatherAlertIfNeeded(fallbackCity)
                    weatherError.value = "Unable to find geographic coordinates. Added offline mock-up placeholder."
                    
                    savedCities.firstOrNull { list ->
                        val found = list.find { it.name.lowercase() == fallbackCity.name.lowercase() }
                        if (found != null) {
                            selectCity(found)
                            true
                        } else false
                    }
                }
            } catch (e: Exception) {
                Log.e("WeatherViewModel", "Failed adding queried city", e)
                weatherError.value = "An error occurred fetching location weather information."
            } finally {
                searchQuery.value = ""
                isWeatherLoading.value = false
                _searchSuggestions.value = emptyList()
            }
        }
    }

    /**
     * Obtains user's physical coordinates and applies real weather
     */
    fun addCityFromLocation(context: Context) {
        clearWeatherError()
        isWeatherLoading.value = true

        LocationHelper.fetchGeoLocation(
            context = context,
            onLocationResult = { lat, lon ->
                viewModelScope.launch {
                    try {
                        val weatherData = repository.fetchLiveWeather(lat, lon)
                        if (weatherData != null) {
                            // Fetch real location name in real time
                            val resolvedName = WeatherApiService.reverseGeocode(context, lat, lon)
                            val locationName = if (resolvedName.isNotBlank()) resolvedName else "Current Location"
                            
                            val existing = savedCities.value.find { it.name.lowercase() == locationName.lowercase() }
                            val resolvedCity = SavedCity(
                                id = existing?.id ?: 0,
                                name = locationName,
                                condition = weatherData.condition,
                                temperature = weatherData.temperature,
                                humidity = weatherData.humidity,
                                windSpeed = weatherData.windSpeed,
                                highTemp = weatherData.highTemp,
                                lowTemp = weatherData.lowTemp,
                                latitude = lat,
                                longitude = lon,
                                aqi = weatherData.aqi,
                                pressure = weatherData.pressure,
                                uvIndex = weatherData.uvIndex
                            )
                            repository.insertCity(resolvedCity)
                            triggerBadWeatherAlertIfNeeded(resolvedCity)
                            
                            savedCities.firstOrNull { list ->
                                val found = list.find { it.name == locationName }
                                if (found != null) {
                                    selectCity(found)
                                    if (weatherData.hourly.isNotEmpty()) _hourlyForecast.value = weatherData.hourly
                                    if (weatherData.daily.isNotEmpty()) _dailyForecast.value = weatherData.daily
                                    WidgetDataHelper.saveSelectedCity(
                                        context = getApplication(),
                                        city = found,
                                        isFahrenheit = isFahrenheit.value,
                                        hourly = weatherData.hourly,
                                        daily = weatherData.daily
                                    )
                                    true
                                } else false
                            }
                        } else {
                            weatherError.value = "Network failure. Unable to pull physical weather."
                        }
                    } catch (e: Exception) {
                        Log.e("WeatherViewModel", "GPS insertion failed", e)
                        weatherError.value = "Error parsing hardware coordinates."
                    } finally {
                        isWeatherLoading.value = false
                    }
                }
            },
            onFailure = { error ->
                weatherError.value = error
                isWeatherLoading.value = false
            }
        )
    }

    /**
     * Fully refreshes the currently selected city's weather data
     */
    fun refreshCurrentCity() {
        val current = _selectedCity.value ?: return
        clearWeatherError()
        isWeatherLoading.value = true
        viewModelScope.launch {
            try {
                if (current.latitude != 0.0 || current.longitude != 0.0) {
                    val lat = current.latitude
                    val lon = current.longitude
                    
                    val weatherData = repository.fetchLiveWeather(lat, lon)
                    if (weatherData != null) {
                        val resolvedCity = SavedCity(
                            id = current.id,
                            name = current.name,
                            condition = weatherData.condition,
                            temperature = weatherData.temperature,
                            humidity = weatherData.humidity,
                            windSpeed = weatherData.windSpeed,
                            highTemp = weatherData.highTemp,
                            lowTemp = weatherData.lowTemp,
                            latitude = lat,
                            longitude = lon,
                            aqi = weatherData.aqi,
                            pressure = weatherData.pressure,
                            uvIndex = weatherData.uvIndex
                        )
                        repository.insertCity(resolvedCity)
                        selectCity(resolvedCity)
                        if (weatherData.hourly.isNotEmpty()) _hourlyForecast.value = weatherData.hourly
                        if (weatherData.daily.isNotEmpty()) _dailyForecast.value = weatherData.daily
                        WidgetDataHelper.saveSelectedCity(
                            context = getApplication(),
                            city = resolvedCity,
                            isFahrenheit = isFahrenheit.value,
                            hourly = weatherData.hourly,
                            daily = weatherData.daily
                        )
                        triggerBadWeatherAlertIfNeeded(resolvedCity)
                    } else {
                        val result = repository.searchAndCreateCity(current.name)
                        if (result != null) {
                            val updated = result.copy(id = current.id)
                            repository.insertCity(updated)
                            selectCity(updated)
                            triggerBadWeatherAlertIfNeeded(updated)
                        } else {
                            weatherError.value = "Network failure. Unable to refresh weather."
                        }
                    }
                } else {
                    val result = repository.searchAndCreateCity(current.name)
                    if (result != null) {
                        val updated = result.copy(id = current.id)
                        repository.insertCity(updated)
                        selectCity(updated)
                        triggerBadWeatherAlertIfNeeded(updated)
                    } else {
                        weatherError.value = "Failed to refresh weather for ${current.name}."
                    }
                }
            } catch (e: Exception) {
                Log.e("WeatherViewModel", "Refreshed failed for city ${current.name}", e)
                weatherError.value = "Error refreshing city weather: ${e.localizedMessage}"
            } finally {
                isWeatherLoading.value = false
            }
        }
    }

    fun clearSuggestions() {
        _searchSuggestions.value = emptyList()
    }

    /**
     * Resolves and adds a target city directly from its geocode definition suggestion
     */
    fun addCityFromSuggestion(suggestion: GeocodedCitySuggestion) {
        clearWeatherError()
        isWeatherLoading.value = true
        _searchSuggestions.value = emptyList()
        searchQuery.value = ""

        viewModelScope.launch {
            try {
                val resolvedName = suggestion.displayName
                val existing = savedCities.value.find { it.name.lowercase() == resolvedName.lowercase() }
                if (existing != null) {
                    selectCity(existing)
                    return@launch
                }

                val weatherData = repository.fetchLiveWeather(suggestion.latitude, suggestion.longitude)
                if (weatherData != null) {
                    val resolvedCity = SavedCity(
                        name = resolvedName,
                        condition = weatherData.condition,
                        temperature = weatherData.temperature,
                        humidity = weatherData.humidity,
                        windSpeed = weatherData.windSpeed,
                        highTemp = weatherData.highTemp,
                        lowTemp = weatherData.lowTemp,
                        latitude = suggestion.latitude,
                        longitude = suggestion.longitude,
                        aqi = weatherData.aqi,
                        pressure = weatherData.pressure,
                        uvIndex = weatherData.uvIndex
                    )
                    repository.insertCity(resolvedCity)
                    selectCity(resolvedCity)
                    if (weatherData.hourly.isNotEmpty()) _hourlyForecast.value = weatherData.hourly
                    if (weatherData.daily.isNotEmpty()) _dailyForecast.value = weatherData.daily
                    WidgetDataHelper.saveSelectedCity(
                        context = getApplication(),
                        city = resolvedCity,
                        isFahrenheit = isFahrenheit.value,
                        hourly = weatherData.hourly,
                        daily = weatherData.daily
                    )
                    triggerBadWeatherAlertIfNeeded(resolvedCity)
                } else {
                    // Fallback to offline creation
                    val fallbackCity = repository.createRandomCityWeather(resolvedName).copy(
                        latitude = suggestion.latitude,
                        longitude = suggestion.longitude
                    )
                    repository.insertCity(fallbackCity)
                    selectCity(fallbackCity)
                    triggerBadWeatherAlertIfNeeded(fallbackCity)
                }
            } catch (e: Exception) {
                Log.e("WeatherViewModel", "Failed adding suggestion $suggestion", e)
                weatherError.value = "Failed to resolve suggestion weather details."
            } finally {
                isWeatherLoading.value = false
            }
        }
    }

    private fun triggerBadWeatherAlertIfNeeded(city: SavedCity) {
        val app = getApplication<Application>()
        try {
            NotificationHelper.triggerWeatherAlert(
                context = app,
                locationName = city.name,
                condition = city.condition,
                temp = city.temperature,
                aqi = city.aqi
            )
        } catch (e: Exception) {
            Log.e("WeatherViewModel", "Error running triggerWeatherAlert", e)
        }
    }

    /**
     * Delete locations
     */
    fun deleteCity(city: SavedCity) {
        viewModelScope.launch {
            try {
                repository.deleteCityById(city.id)
                if (_selectedCity.value?.name == city.name) {
                    val updatedList = savedCities.value.filter { it.id != city.id }
                    if (updatedList.isNotEmpty()) {
                        selectCity(updatedList[0])
                    } else {
                        _selectedCity.value = null
                        _hourlyForecast.value = emptyList()
                        _dailyForecast.value = emptyList()
                        AtmosphericSoundSynthesizer.stopSynthesizer()
                    }
                }
            } catch (e: Exception) {
                Log.e("WeatherViewModel", "Failed to delete target city", e)
                weatherError.value = "Storage removal error: ${e.localizedMessage}"
            }
        }
    }

    /**
     * Query Gemini Advisor with live weather traits
     */
    fun fetchGeminiAdvisorAdvice() {
        val current = _selectedCity.value ?: return
        if (_isGeminiLoading.value) return

        viewModelScope.launch {
            _isGeminiLoading.value = true
            val advice = GeminiService.getWeatherAdvice(
                cityName = current.name,
                temp = current.temperature,
                condition = current.condition,
                humidity = current.humidity,
                windSpeed = current.windSpeed
            )
            _geminiAdvice.value = advice
            _isGeminiLoading.value = false
        }
    }

    override fun onCleared() {
        super.onCleared()
        AtmosphericSoundSynthesizer.stopSynthesizer()
    }
}

class WeatherViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WeatherViewModel::class.java)) {
            val db = AppDatabase.getDatabase(application)
            val repository = WeatherRepository(db.savedCityDao())
            return WeatherViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
