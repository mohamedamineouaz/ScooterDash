package com.scooterdash

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow

/** Real-time GPS speed using the phone's own GPS chip (no Google Play Services needed). */
class LocationHub(private val ctx: Context) : LocationListener {
    private val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val speedKmh = MutableStateFlow(0f)
    val location = MutableStateFlow<Location?>(null)
    private var running = false

    @SuppressLint("MissingPermission")
    fun start() {
        if (running) return
        try {
            lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { location.value = it }
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500L, 0f, this, Looper.getMainLooper())
            running = true
        } catch (e: SecurityException) {
            running = false
        }
    }

    fun stop() {
        lm.removeUpdates(this)
        running = false
    }

    override fun onLocationChanged(l: Location) {
        location.value = l
        val kmh = if (l.hasSpeed()) l.speed * 3.6f else 0f
        speedKmh.value = if (kmh < 2f) 0f else kmh   // ignore GPS jitter when stopped
    }

    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
}
