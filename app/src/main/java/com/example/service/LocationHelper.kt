package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

object LocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentCoordinates(context: Context): Pair<Double, Double>? {
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)

        // 1. Try fresh high-accuracy fix with timeout
        val freshLocation: Location? = withTimeoutOrNull(8000L) {
            suspendCancellableCoroutine { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }
        }
        if (freshLocation != null) {
            return freshLocation.latitude to freshLocation.longitude
        }

        // 2. Fallback to fused last known location
        val lastLocation: Location? = withTimeoutOrNull(3000L) {
            suspendCancellableCoroutine { cont ->
                fusedClient.lastLocation
                    .addOnSuccessListener { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }
        }
        if (lastLocation != null) {
            return lastLocation.latitude to lastLocation.longitude
        }

        // 3. Final fallback to Android LocationManager (useful on emulators without Play Services)
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            val loc = providers.firstNotNullOfOrNull { provider ->
                try {
                    lm?.getLastKnownLocation(provider)
                } catch (_: SecurityException) {
                    null
                }
            }
            loc?.let { it.latitude to it.longitude }
        } catch (_: Exception) {
            null
        }
    }
}
