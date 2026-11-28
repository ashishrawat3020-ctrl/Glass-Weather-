package com.example.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.AppDatabase
import com.example.data.DailyForecast
import com.example.data.HourlyForecast
import com.example.data.WeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

class WeatherWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateAppWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH -> {
                val pendingResult = goAsync()
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val appWidgetIds = appWidgetManager.getAppWidgetIds(
                    ComponentName(context, WeatherWidgetProvider::class.java)
                )

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = AppDatabase.getDatabase(context)
                        val repository = WeatherRepository(db.savedCityDao())
                        val cityName = WidgetDataHelper.getSavedCityName(context)

                        if (cityName != null) {
                            val currentCity = db.savedCityDao().getCityByName(cityName)
                            if (currentCity != null) {
                                val weatherData = if (currentCity.latitude != 0.0 || currentCity.longitude != 0.0) {
                                    repository.fetchLiveWeather(currentCity.latitude, currentCity.longitude)
                                } else {
                                    val resolved = repository.searchAndCreateCity(currentCity.name)
                                    if (resolved != null) {
                                        repository.fetchLiveWeather(resolved.latitude, resolved.longitude)
                                    } else null
                                }

                                if (weatherData != null) {
                                    val updatedCity = currentCity.copy(
                                        condition = weatherData.condition,
                                        temperature = weatherData.temperature,
                                        humidity = weatherData.humidity,
                                        windSpeed = weatherData.windSpeed,
                                        highTemp = weatherData.highTemp,
                                        lowTemp = weatherData.lowTemp,
                                        aqi = weatherData.aqi,
                                        pressure = weatherData.pressure,
                                        uvIndex = weatherData.uvIndex,
                                        systemTime = System.currentTimeMillis()
                                    )
                                    db.savedCityDao().insertCity(updatedCity)
                                    WidgetDataHelper.saveSelectedCity(
                                        context = context,
                                        city = updatedCity,
                                        isFahrenheit = WidgetDataHelper.isFahrenheit(context),
                                        hourly = weatherData.hourly,
                                        daily = weatherData.daily
                                    )
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error refreshing from widget", e)
                    } finally {
                        withContext(Dispatchers.Main) {
                            for (id in appWidgetIds) {
                                updateAppWidget(context, appWidgetManager, id)
                            }
                        }
                        pendingResult.finish()
                    }
                }
            }

            ACTION_SET_HOURLY -> {
                WidgetDataHelper.setHourlyForecast(context, true)
                refreshAllWidgetInstances(context)
            }

            ACTION_SET_DAILY -> {
                WidgetDataHelper.setHourlyForecast(context, false)
                refreshAllWidgetInstances(context)
            }

            ACTION_TOGGLE_MODE -> {
                val isHourly = WidgetDataHelper.isHourlyForecast(context)
                WidgetDataHelper.setHourlyForecast(context, !isHourly)
                refreshAllWidgetInstances(context)
            }
        }
    }

    private fun refreshAllWidgetInstances(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val appWidgetIds = appWidgetManager.getAppWidgetIds(
            ComponentName(context, WeatherWidgetProvider::class.java)
        )
        for (id in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, id)
        }
    }

    private data class WidgetState(
        val cityName: String?,
        val condition: String,
        val tempC: Float,
        val highC: Float,
        val lowC: Float,
        val aqi: Int,
        val isFahrenheit: Boolean,
        val isHourly: Boolean,
        val hourly: List<HourlyForecast>,
        val daily: List<DailyForecast>
    )

    companion object {
        private const val TAG = "WeatherWidgetProvider"
        private const val ACTION_REFRESH = "com.example.ui.action.REFRESH"
        private const val ACTION_TOGGLE_MODE = "com.example.ui.action.TOGGLE_MODE"
        private const val ACTION_SET_HOURLY = "com.example.ui.action.SET_HOURLY"
        private const val ACTION_SET_DAILY = "com.example.ui.action.SET_DAILY"

        private const val ACTIVE_TAB_TEXT_COLOR = 0xFFFFFFFF.toInt()
        private const val INACTIVE_TAB_TEXT_COLOR = 0xFFA8A6B2.toInt()

        private val FORECAST_COL_IDS = intArrayOf(
            R.id.widget_forecast_col_0,
            R.id.widget_forecast_col_1,
            R.id.widget_forecast_col_2,
            R.id.widget_forecast_col_3,
            R.id.widget_forecast_col_4,
            R.id.widget_forecast_col_5
        )
        private val FORECAST_DIV_IDS = intArrayOf(
            R.id.widget_forecast_div_0,
            R.id.widget_forecast_div_1,
            R.id.widget_forecast_div_2,
            R.id.widget_forecast_div_3,
            R.id.widget_forecast_div_4
        )
        private val FORECAST_LBL_IDS = intArrayOf(
            R.id.widget_forecast_lbl_0,
            R.id.widget_forecast_lbl_1,
            R.id.widget_forecast_lbl_2,
            R.id.widget_forecast_lbl_3,
            R.id.widget_forecast_lbl_4,
            R.id.widget_forecast_lbl_5
        )
        private val FORECAST_ICON_IDS = intArrayOf(
            R.id.widget_forecast_icon_0,
            R.id.widget_forecast_icon_1,
            R.id.widget_forecast_icon_2,
            R.id.widget_forecast_icon_3,
            R.id.widget_forecast_icon_4,
            R.id.widget_forecast_icon_5
        )
        private val FORECAST_TEMP_IDS = intArrayOf(
            R.id.widget_forecast_temp_0,
            R.id.widget_forecast_temp_1,
            R.id.widget_forecast_temp_2,
            R.id.widget_forecast_temp_3,
            R.id.widget_forecast_temp_4,
            R.id.widget_forecast_temp_5
        )
        private val FORECAST_LOW_IDS = intArrayOf(
            R.id.widget_forecast_low_0,
            R.id.widget_forecast_low_1,
            R.id.widget_forecast_low_2,
            R.id.widget_forecast_low_3,
            R.id.widget_forecast_low_4,
            R.id.widget_forecast_low_5
        )

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val state = loadWidgetState(context)

            if (state.cityName == null) {
                bootstrapDefaultCityAsync(context)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val responsiveMapping = mapOf(
                    // Tiny square/narrow (e.g. 2x1, 2x2)
                    SizeF(110f, 60f) to buildCompactViews(context, state, showSubRow = false),
                    SizeF(110f, 95f) to buildCompactViews(context, state, showSubRow = true),
                    // Wide short horizontal strip (e.g. 4x1, 5x1)
                    SizeF(220f, 60f) to buildWideShortViews(context, state, showHighLow = false),
                    SizeF(220f, 105f) to buildWideShortViews(context, state, showHighLow = true),
                    // Medium cards (e.g. 3x2, 3x3, 4x2)
                    SizeF(200f, 165f) to buildMediumViews(
                        context = context,
                        state = state,
                        columnCount = 4,
                        abbreviateDays = true
                    ),
                    SizeF(270f, 165f) to buildMediumViews(
                        context = context,
                        state = state,
                        columnCount = 6,
                        abbreviateDays = true
                    ),
                    // Full hero layout matching mockup (e.g. 4x3, 5x3, 5x4)
                    SizeF(295f, 225f) to buildFullViews(context, state)
                )
                appWidgetManager.updateAppWidget(appWidgetId, RemoteViews(responsiveMapping))
            } else {
                val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
                val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 295)
                val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 225)

                val views = when {
                    minWidth < 200 && minHeight < 95 -> buildCompactViews(context, state, showSubRow = false)
                    minWidth < 200 -> buildCompactViews(context, state, showSubRow = true)
                    minHeight < 105 -> buildWideShortViews(context, state, showHighLow = false)
                    minHeight < 165 -> buildWideShortViews(context, state, showHighLow = true)
                    minHeight < 225 || minWidth < 295 -> buildMediumViews(
                        context = context,
                        state = state,
                        columnCount = if (minWidth >= 270) 6 else 4,
                        abbreviateDays = true
                    )
                    else -> buildFullViews(context, state)
                }
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun loadWidgetState(context: Context): WidgetState {
            val cityName = WidgetDataHelper.getSavedCityName(context)
            val condition = WidgetDataHelper.getSavedCondition(context)
            val tempC = WidgetDataHelper.getSavedTemp(context)
            val highC = WidgetDataHelper.getSavedHighTemp(context)
            val lowC = WidgetDataHelper.getSavedLowTemp(context)
            val aqi = WidgetDataHelper.getSavedAqi(context)
            val isFahrenheit = WidgetDataHelper.isFahrenheit(context)
            val isHourly = WidgetDataHelper.isHourlyForecast(context)

            val savedHourly = WidgetDataHelper.getSavedHourlyForecast(context)
            val savedDaily = WidgetDataHelper.getSavedDailyForecast(context)

            val hourly = if (savedHourly.size >= 6) {
                savedHourly.take(6)
            } else {
                buildDeterministicHourlyForecast(condition, tempC.roundToInt())
            }

            val daily = if (savedDaily.size >= 6) {
                savedDaily.take(6)
            } else {
                buildDeterministicDailyForecast(
                    condition = condition,
                    baseTemp = tempC.roundToInt(),
                    todayHigh = highC.roundToInt(),
                    todayLow = lowC.roundToInt()
                )
            }

            return WidgetState(
                cityName = cityName,
                condition = condition,
                tempC = tempC,
                highC = highC,
                lowC = lowC,
                aqi = aqi,
                isFahrenheit = isFahrenheit,
                isHourly = isHourly,
                hourly = hourly,
                daily = daily
            )
        }

        private fun bootstrapDefaultCityAsync(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = AppDatabase.getDatabase(context)
                    val repository = WeatherRepository(db.savedCityDao())
                    repository.ensureDefaultCities()
                    val targetCity = db.savedCityDao().getCityByName("San Francisco")
                        ?: db.savedCityDao().getCityByName("Tokyo")
                        ?: db.savedCityDao().getCityByName("London")
                    if (targetCity != null) {
                        WidgetDataHelper.saveSelectedCity(
                            context = context,
                            city = targetCity,
                            isFahrenheit = WidgetDataHelper.isFahrenheit(context)
                        )
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error bootstrapping widget", e)
                }
            }
        }

        private fun buildCompactViews(
            context: Context,
            state: WidgetState,
            showSubRow: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.weather_widget_compact)
            bindCommonHeader(context, views, state, hasHighLow = false)
            views.setViewVisibility(
                R.id.widget_compact_subrow,
                if (showSubRow) View.VISIBLE else View.GONE
            )
            return views
        }

        private fun buildWideShortViews(
            context: Context,
            state: WidgetState,
            showHighLow: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.weather_widget_wide_short)
            bindCommonHeader(context, views, state, hasHighLow = true)
            views.setViewVisibility(
                R.id.widget_high_low,
                if (showHighLow) View.VISIBLE else View.GONE
            )
            return views
        }

        private fun buildMediumViews(
            context: Context,
            state: WidgetState,
            columnCount: Int,
            abbreviateDays: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.weather_widget_medium)
            bindCommonHeader(context, views, state, hasHighLow = true)
            bindModeTabs(context, views, state.isHourly)
            bindForecastColumns(
                views = views,
                state = state,
                columnCount = columnCount,
                abbreviateDays = abbreviateDays
            )
            return views
        }

        private fun buildFullViews(
            context: Context,
            state: WidgetState
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.weather_widget_layout)
            bindCommonHeader(context, views, state, hasHighLow = true)
            bindModeTabs(context, views, state.isHourly)
            bindForecastColumns(
                views = views,
                state = state,
                columnCount = 6,
                abbreviateDays = false
            )
            return views
        }

        private fun bindCommonHeader(
            context: Context,
            views: RemoteViews,
            state: WidgetState,
            hasHighLow: Boolean
        ) {
            val openAppIntent = Intent(context, MainActivity::class.java)
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_container, openAppPendingIntent)

            val refreshIntent = Intent(context, WeatherWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPendingIntent = PendingIntent.getBroadcast(
                context,
                10,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_refresh_button, refreshPendingIntent)

            if (state.cityName == null) {
                views.setTextViewText(R.id.widget_city_name, context.getString(R.string.widget_tap_to_update))
                views.setTextViewText(R.id.widget_temperature, "--°")
                views.setTextViewText(R.id.widget_condition, context.getString(R.string.widget_loading))
                views.setTextViewText(R.id.widget_aqi_value, "AQI --")
                if (hasHighLow) {
                    views.setTextViewText(R.id.widget_high_low, "H: --°  L: --°")
                }
                return
            }

            views.setTextViewText(R.id.widget_city_name, state.cityName)
            views.setTextViewText(
                R.id.widget_temperature,
                formatTempWithUnit(state.tempC, state.isFahrenheit)
            )
            views.setTextViewText(R.id.widget_condition, state.condition)
            views.setImageViewResource(R.id.widget_weather_icon, mapConditionToIcon(state.condition))

            // Color-coded AQI pill badge
            views.setTextViewText(R.id.widget_aqi_value, "AQI ${state.aqi}")
            val (aqiBgRes, aqiTextColor) = resolveAqiStyle(state.aqi)
            views.setInt(R.id.widget_aqi_value, "setBackgroundResource", aqiBgRes)
            views.setTextColor(R.id.widget_aqi_value, aqiTextColor)

            if (hasHighLow) {
                val highText = formatTempShort(state.highC, state.isFahrenheit)
                val lowText = formatTempShort(state.lowC, state.isFahrenheit)
                views.setTextViewText(R.id.widget_high_low, "H: $highText  L: $lowText")
            }
        }

        private fun bindModeTabs(
            context: Context,
            views: RemoteViews,
            isHourly: Boolean
        ) {
            val hourlyIntent = Intent(context, WeatherWidgetProvider::class.java).apply {
                action = ACTION_SET_HOURLY
            }
            val hourlyPendingIntent = PendingIntent.getBroadcast(
                context,
                11,
                hourlyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_tab_hourly, hourlyPendingIntent)

            val dailyIntent = Intent(context, WeatherWidgetProvider::class.java).apply {
                action = ACTION_SET_DAILY
            }
            val dailyPendingIntent = PendingIntent.getBroadcast(
                context,
                12,
                dailyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_tab_daily, dailyPendingIntent)

            views.setInt(
                R.id.widget_tab_hourly,
                "setBackgroundResource",
                if (isHourly) R.drawable.bg_widget_tab_active else R.drawable.bg_widget_tab_inactive
            )
            views.setTextColor(
                R.id.widget_tab_hourly,
                if (isHourly) ACTIVE_TAB_TEXT_COLOR else INACTIVE_TAB_TEXT_COLOR
            )

            views.setInt(
                R.id.widget_tab_daily,
                "setBackgroundResource",
                if (!isHourly) R.drawable.bg_widget_tab_active else R.drawable.bg_widget_tab_inactive
            )
            views.setTextColor(
                R.id.widget_tab_daily,
                if (!isHourly) ACTIVE_TAB_TEXT_COLOR else INACTIVE_TAB_TEXT_COLOR
            )
        }

        private fun bindForecastColumns(
            views: RemoteViews,
            state: WidgetState,
            columnCount: Int,
            abbreviateDays: Boolean
        ) {
            for (i in 0 until 6) {
                val visible = i < columnCount
                views.setViewVisibility(FORECAST_COL_IDS[i], if (visible) View.VISIBLE else View.GONE)
                if (i < FORECAST_DIV_IDS.size) {
                    val divVisible = i < columnCount - 1
                    views.setViewVisibility(
                        FORECAST_DIV_IDS[i],
                        if (divVisible) View.VISIBLE else View.GONE
                    )
                }
                if (!visible) continue

                if (state.isHourly) {
                    val item = state.hourly.getOrNull(i) ?: continue
                    views.setTextViewText(FORECAST_LBL_IDS[i], item.hour)
                    views.setImageViewResource(FORECAST_ICON_IDS[i], mapConditionToIcon(item.condition))
                    views.setTextViewText(
                        FORECAST_TEMP_IDS[i],
                        formatTempShort(item.temp.toFloat(), state.isFahrenheit)
                    )
                    views.setViewVisibility(FORECAST_LOW_IDS[i], View.GONE)
                } else {
                    val item = state.daily.getOrNull(i) ?: continue
                    val dayLabel = formatDayLabel(item.day, i, abbreviateDays)
                    views.setTextViewText(FORECAST_LBL_IDS[i], dayLabel)
                    views.setImageViewResource(FORECAST_ICON_IDS[i], mapConditionToIcon(item.condition))
                    views.setTextViewText(
                        FORECAST_TEMP_IDS[i],
                        formatTempShort(item.high.toFloat(), state.isFahrenheit)
                    )
                    views.setTextViewText(
                        FORECAST_LOW_IDS[i],
                        formatTempShort(item.low.toFloat(), state.isFahrenheit)
                    )
                    views.setViewVisibility(FORECAST_LOW_IDS[i], View.VISIBLE)
                }
            }
        }

        private fun formatDayLabel(rawDay: String, offsetDays: Int, abbreviate: Boolean): String {
            return when (offsetDays) {
                0 -> "Today"
                1 -> if (abbreviate) "Tom." else "Tomorrow"
                else -> {
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offsetDays) }
                    val style = if (abbreviate) Calendar.SHORT else Calendar.LONG
                    cal.getDisplayName(Calendar.DAY_OF_WEEK, style, Locale.getDefault())
                        ?: if (abbreviate) rawDay.take(3) else rawDay
                }
            }
        }

        private fun resolveAqiStyle(aqi: Int): Pair<Int, Int> {
            return when (aqi) {
                in 0..50 -> R.drawable.bg_widget_aqi_good to Color.parseColor("#44D77B")
                in 51..100 -> R.drawable.bg_widget_aqi_moderate to Color.parseColor("#FDE047")
                in 101..150 -> R.drawable.bg_widget_aqi_sensitive to Color.parseColor("#FDBA74")
                in 151..200 -> R.drawable.bg_widget_aqi_unhealthy to Color.parseColor("#FCA5A5")
                else -> R.drawable.bg_widget_aqi_hazardous to Color.parseColor("#D8B4FE")
            }
        }

        private fun mapConditionToIcon(condition: String): Int {
            return when (condition.lowercase(Locale.US)) {
                "sunny", "clear" -> R.drawable.ic_widget_sunny
                "cloudy", "mostly cloudy", "partly cloudy", "overcast" -> R.drawable.ic_widget_cloudy
                "rainy", "rain", "drizzle", "showers" -> R.drawable.ic_widget_rainy
                "stormy", "thunderstorm" -> R.drawable.ic_widget_stormy
                "snowy", "snow" -> R.drawable.ic_widget_snowy
                else -> R.drawable.ic_widget_cloudy
            }
        }

        private fun formatTempWithUnit(tempC: Float, isFahrenheit: Boolean): String {
            return if (isFahrenheit) {
                "${(tempC * 9f / 5f + 32f).roundToInt()}°F"
            } else {
                "${tempC.roundToInt()}°C"
            }
        }

        private fun formatTempShort(tempC: Float, isFahrenheit: Boolean): String {
            return if (isFahrenheit) {
                "${(tempC * 9f / 5f + 32f).roundToInt()}°"
            } else {
                "${tempC.roundToInt()}°"
            }
        }

        private fun buildDeterministicHourlyForecast(
            condition: String,
            baseTemp: Int
        ): List<HourlyForecast> {
            val offsets = intArrayOf(0, 1, 2, 1, -1, -2)
            val sdf = SimpleDateFormat("h a", Locale.getDefault())
            val cal = Calendar.getInstance()
            return List(6) { idx ->
                val label = if (idx == 0) {
                    "Now"
                } else {
                    val slotCal = (cal.clone() as Calendar).apply { add(Calendar.HOUR_OF_DAY, idx * 2) }
                    sdf.format(slotCal.time)
                }
                val slotCondition = if (idx >= 4 && condition.equals("Sunny", ignoreCase = true)) {
                    "Cloudy"
                } else {
                    condition
                }
                HourlyForecast(
                    hour = label,
                    temp = baseTemp + offsets[idx],
                    condition = slotCondition
                )
            }
        }

        private fun buildDeterministicDailyForecast(
            condition: String,
            baseTemp: Int,
            todayHigh: Int,
            todayLow: Int
        ): List<DailyForecast> {
            val highOffsets = intArrayOf(0, 0, 2, 3, 3, -1)
            val lowOffsets = intArrayOf(0, 2, 3, 3, 2, -2)
            val cal = Calendar.getInstance()
            return List(6) { idx ->
                val dayName = when (idx) {
                    0 -> "Today"
                    1 -> "Tomorrow"
                    else -> {
                        val dayCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, idx) }
                        dayCal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.getDefault())
                            ?: "Day ${idx + 1}"
                    }
                }
                val dayCondition = when {
                    idx == 0 -> condition
                    idx == 4 && !condition.equals("Rainy", ignoreCase = true) -> "Rainy"
                    idx % 3 == 0 -> "Cloudy"
                    else -> condition
                }
                val high = if (idx == 0) todayHigh else maxOf(todayHigh + highOffsets[idx], baseTemp)
                val low = if (idx == 0) todayLow else minOf(todayLow + lowOffsets[idx], high - 3)
                DailyForecast(
                    day = dayName,
                    temp = (high + low) / 2,
                    condition = dayCondition,
                    high = high,
                    low = low
                )
            }
        }
    }
}
