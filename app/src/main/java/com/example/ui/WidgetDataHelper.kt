package com.example.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.DailyForecast
import com.example.data.HourlyForecast
import com.example.data.SavedCity
import org.json.JSONArray
import org.json.JSONObject

object WidgetDataHelper {
    private const val PREFS_NAME = "weather_widget_prefs"
    private const val KEY_CITY_NAME = "city_name"
    private const val KEY_CONDITION = "condition"
    private const val KEY_TEMP = "temp"
    private const val KEY_HIGH_TEMP = "high_temp"
    private const val KEY_LOW_TEMP = "low_temp"
    private const val KEY_HUMIDITY = "humidity"
    private const val KEY_IS_FAHRENHEIT = "is_fahrenheit"
    private const val KEY_AQI = "aqi"
    private const val KEY_IS_HOURLY = "is_hourly"
    private const val KEY_HOURLY_JSON = "hourly_forecast_json"
    private const val KEY_DAILY_JSON = "daily_forecast_json"

    fun saveSelectedCity(
        context: Context,
        city: SavedCity,
        isFahrenheit: Boolean,
        hourly: List<HourlyForecast>? = null,
        daily: List<DailyForecast>? = null
    ) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val previousCity = prefs.getString(KEY_CITY_NAME, null)
            val editor = prefs.edit()
                .putString(KEY_CITY_NAME, city.name)
                .putString(KEY_CONDITION, city.condition)
                .putFloat(KEY_TEMP, city.temperature)
                .putFloat(KEY_HIGH_TEMP, city.highTemp)
                .putFloat(KEY_LOW_TEMP, city.lowTemp)
                .putInt(KEY_HUMIDITY, city.humidity)
                .putBoolean(KEY_IS_FAHRENHEIT, isFahrenheit)
                .putInt(KEY_AQI, city.aqi)

            if (hourly != null && hourly.isNotEmpty()) {
                editor.putString(KEY_HOURLY_JSON, serializeHourly(hourly))
            } else if (previousCity != city.name) {
                editor.remove(KEY_HOURLY_JSON)
            }

            if (daily != null && daily.isNotEmpty()) {
                editor.putString(KEY_DAILY_JSON, serializeDaily(daily))
            } else if (previousCity != city.name) {
                editor.remove(KEY_DAILY_JSON)
            }

            editor.apply()

            // Trigger automatic widget updates across the system
            updateAllWidgets(context)
        } catch (e: Exception) {
            Log.e("WidgetDataHelper", "Error saving city to preferences", e)
        }
    }

    fun getSavedCityName(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_CITY_NAME, null)
    }

    fun getSavedCondition(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_CONDITION, "Sunny") ?: "Sunny"
    }

    fun getSavedTemp(context: Context): Float {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getFloat(KEY_TEMP, 20.0f)
    }

    fun getSavedHighTemp(context: Context): Float {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getFloat(KEY_HIGH_TEMP, 25.0f)
    }

    fun getSavedLowTemp(context: Context): Float {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getFloat(KEY_LOW_TEMP, 15.0f)
    }

    fun getSavedHumidity(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_HUMIDITY, 50)
    }

    fun isFahrenheit(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_IS_FAHRENHEIT, false)
    }

    fun getSavedAqi(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_AQI, 42)
    }

    fun isHourlyForecast(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_IS_HOURLY, false)
    }

    fun setHourlyForecast(context: Context, isHourly: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_IS_HOURLY, isHourly).apply()
    }

    fun getSavedHourlyForecast(context: Context): List<HourlyForecast> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_HOURLY_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        HourlyForecast(
                            hour = obj.optString("hour", ""),
                            temp = obj.optInt("temp", 20),
                            condition = obj.optString("condition", "Cloudy")
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("WidgetDataHelper", "Error parsing saved hourly forecast", e)
            emptyList()
        }
    }

    fun getSavedDailyForecast(context: Context): List<DailyForecast> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_DAILY_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        DailyForecast(
                            day = obj.optString("day", ""),
                            temp = obj.optInt("temp", 20),
                            condition = obj.optString("condition", "Cloudy"),
                            high = obj.optInt("high", 24),
                            low = obj.optInt("low", 14)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("WidgetDataHelper", "Error parsing saved daily forecast", e)
            emptyList()
        }
    }

    private fun serializeHourly(list: List<HourlyForecast>): String {
        val arr = JSONArray()
        list.take(8).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("hour", item.hour)
                    put("temp", item.temp)
                    put("condition", item.condition)
                }
            )
        }
        return arr.toString()
    }

    private fun serializeDaily(list: List<DailyForecast>): String {
        val arr = JSONArray()
        list.take(7).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("day", item.day)
                    put("temp", item.temp)
                    put("condition", item.condition)
                    put("high", item.high)
                    put("low", item.low)
                }
            )
        }
        return arr.toString()
    }

    fun updateAllWidgets(context: Context) {
        try {
            val intent = Intent(context, WeatherWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            }
            val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(
                ComponentName(context, WeatherWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                context.sendBroadcast(intent)
            }
        } catch (e: Exception) {
            Log.e("WidgetDataHelper", "Error broadcasting widget updates", e)
        }
    }
}
