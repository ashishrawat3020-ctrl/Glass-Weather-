package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_cities")
data class SavedCity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val condition: String, // "Sunny", "Rainy", "Cloudy", "Stormy", "Snowy"
    val temperature: Float,
    val humidity: Int,
    val windSpeed: Float,
    val highTemp: Float,
    val lowTemp: Float,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val aqi: Int = 42,
    val pressure: Float = 1013.25f,
    val uvIndex: Float = 3.0f,
    val systemTime: Long = System.currentTimeMillis()
)
