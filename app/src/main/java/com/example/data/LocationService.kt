package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

class LocationService(private val context: Context) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationServicesEnabled(): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(): Result<UserLocation> {
        if (!hasLocationPermission()) {
            return Result.failure(SecurityException("Location permission not granted."))
        }
        if (!isLocationServicesEnabled()) {
            return Result.failure(IllegalStateException("Device location services are turned off."))
        }

        val freshLocation: Location? = runCatching {
            suspendCancellableCoroutine { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { loc -> cont.resume(loc) }
                    .addOnFailureListener { cont.resume(null) }
            }
        }.getOrNull()

        val resolved = freshLocation ?: runCatching {
            suspendCancellableCoroutine<Location?> { cont ->
                fusedClient.lastLocation
                    .addOnSuccessListener { loc -> cont.resume(loc) }
                    .addOnFailureListener { cont.resume(null) }
            }
        }.getOrNull()

        if (resolved == null) {
            return Result.failure(
                IllegalStateException("Unable to detect your GPS location. Move outdoors or retry.")
            )
        }

        val geo = reverseGeocode(resolved.latitude, resolved.longitude)
        return Result.success(
            UserLocation(
                latitude = resolved.latitude,
                longitude = resolved.longitude,
                locality = geo.first,
                city = geo.second,
                fullAddress = geo.third
            )
        )
    }

    private suspend fun reverseGeocode(lat: Double, lon: Double): Triple<String, String, String> =
        withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) {
                    return@withContext Triple(
                        "Current Area",
                        "India",
                        String.format(Locale.US, "%.4f, %.4f", lat, lon)
                    )
                }
                val geocoder = Geocoder(context, Locale("en", "IN"))
                val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lon, 1) { list ->
                            cont.resume(list.firstOrNull())
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                }

                if (address == null) {
                    Triple(
                        "Current Area",
                        "India",
                        String.format(Locale.US, "%.4f, %.4f", lat, lon)
                    )
                } else {
                    val locality = address.subLocality
                        ?: address.featureName
                        ?: address.locality
                        ?: "Current Area"
                    val city = address.locality
                        ?: address.subAdminArea
                        ?: address.adminArea
                        ?: "India"
                    val full = address.getAddressLine(0)
                        ?: listOfNotNull(address.subLocality, address.locality, address.adminArea)
                            .joinToString(", ")
                    Triple(locality, city, full.ifBlank { "$locality, $city" })
                }
            } catch (_: Exception) {
                Triple(
                    "Current Area",
                    "India",
                    String.format(Locale.US, "%.4f, %.4f", lat, lon)
                )
            }
        }
}
