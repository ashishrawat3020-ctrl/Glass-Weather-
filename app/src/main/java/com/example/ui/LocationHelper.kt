package com.example.ui

import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.util.Log

object LocationHelper {
    private const val TAG = "LocationHelper"

    fun fetchGeoLocation(
        context: Context,
        onLocationResult: (Double, Double) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val attributedContext = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            context.createAttributionContext("default_attribution")
        } else {
            context
        }
        val locationManager = attributedContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (locationManager == null) {
            onFailure("Location services are unavailable on this device.")
            return
        }

        try {
            val isGpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
            val isNetworkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

            val provider = when {
                isNetworkEnabled -> LocationManager.NETWORK_PROVIDER
                isGpsEnabled -> LocationManager.GPS_PROVIDER
                else -> null
            }

            if (provider == null) {
                onFailure("Device location services are disabled. Please enable GPS.")
                return
            }

            // Query last known coordinates first for immediate feedback
            val lastKnown = locationManager.getLastKnownLocation(provider)
            if (lastKnown != null) {
                onLocationResult(lastKnown.latitude, lastKnown.longitude)
                return
            }

            // Register standard listener for coarse or fine coordinates
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    onLocationResult(location.latitude, location.longitude)
                    locationManager.removeUpdates(this)
                }
                override fun onStatusChanged(p0: String?, p1: Int, p2: Bundle?) {}
                override fun onProviderEnabled(p0: String) {}
                override fun onProviderDisabled(p0: String) {}
            }

            locationManager.requestLocationUpdates(provider, 0L, 0f, listener)
        } catch (e: SecurityException) {
            onFailure("Location permissions denied. Please authorize coarse/fine location access in device settings.")
        } catch (e: Exception) {
            Log.e(TAG, "Error in obtain location details", e)
            onFailure("Unable to parse device localization.")
        }
    }
}
