package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedCityDao {
    @Query("SELECT * FROM saved_cities ORDER BY systemTime DESC")
    fun getAllCities(): Flow<List<SavedCity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCity(city: SavedCity)

    @Query("DELETE FROM saved_cities WHERE id = :id")
    suspend fun deleteCityById(id: Int)

    @Query("DELETE FROM saved_cities WHERE LOWER(name) = LOWER(:name)")
    suspend fun deleteCityByName(name: String)

    @Query("SELECT * FROM saved_cities WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getCityByName(name: String): SavedCity?
}
