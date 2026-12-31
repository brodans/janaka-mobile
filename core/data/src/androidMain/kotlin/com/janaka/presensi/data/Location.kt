package com.janaka.presensi.data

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
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.janaka.presensi.domain.Fix
import com.janaka.presensi.domain.LocationSource
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class LocationSourceImpl(private val context: Context) : LocationSource {
    override fun hasPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    override fun isEnabled() =
        LocationManagerCompat.isLocationEnabled(
            context.getSystemService(LocationManager::class.java)
        )

    @SuppressLint("MissingPermission")
    override fun fixes(): Flow<Fix> = callbackFlow {
        if (!hasPermission()) {
            close()
            return@callbackFlow
        }
        val client = LocationServices.getFusedLocationProviderClient(context)
        val callback =
            object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    result.lastLocation?.let { trySend(it.toFix()) }
                }
            }
        val request =
            LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2_000)
                .setMinUpdateIntervalMillis(1_000)
                .setWaitForAccurateLocation(false)
                .build()
        client.requestLocationUpdates(request, callback, context.mainLooper)
        awaitClose { client.removeLocationUpdates(callback) }
    }

    @Suppress("DEPRECATION")
    private fun Location.toFix() =
        Fix(
            latitude,
            longitude,
            if (hasAccuracy()) accuracy.toDouble() else 9_999.0,
            if (Build.VERSION.SDK_INT >= 31) isMock else isFromMockProvider,
            elapsedRealtimeNanos / 1_000_000,
        )

    /** Kosong bila geocoder tidak tersedia; koordinat tetap tercatat. */
    @Suppress("DEPRECATION")
    override suspend fun address(latitude: Double, longitude: Double): String {
        if (!Geocoder.isPresent()) return ""
        val geocoder = Geocoder(context, Locale.forLanguageTag("id-ID"))
        val found: Address? =
            withTimeoutOrNull(6_000) {
                if (Build.VERSION.SDK_INT >= 33) {
                    suspendCancellableCoroutine { c ->
                        geocoder.getFromLocation(
                            latitude,
                            longitude,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) =
                                    c.resume(addresses.firstOrNull())

                                override fun onError(errorMessage: String?) = c.resume(null)
                            },
                        )
                    }
                } else {
                    withContext(Dispatchers.IO) {
                        runCatching {
                                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                            }
                            .getOrNull()
                    }
                }
            }
        return found?.getAddressLine(0).orEmpty()
    }
}
