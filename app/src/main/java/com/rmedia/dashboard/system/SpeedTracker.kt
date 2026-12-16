package com.rmedia.dashboard.system

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * İsteğe bağlı canlı GPS hız göstergesi (km/h).
 * Yalnızca ayarlarda açıldığında ve konum izni verildiğinde GPS sağlayıcısından hız okur.
 */
class SpeedTracker(context: Context) {

    private val appContext = context.applicationContext
    private val locationManager by lazy { appContext.getSystemService(LocationManager::class.java) }

    private val _speedKmh = MutableStateFlow<Float?>(null)
    val speedKmh: StateFlow<Float?> = _speedKmh.asStateFlow()

    private var listening = false

    private val listener = LocationListener { location -> onLocation(location) }

    @SuppressLint("MissingPermission")
    fun start() {
        if (listening) return
        if (!PermissionUtils.hasLocationPermission(appContext)) return
        val manager = locationManager ?: return
        runCatching {
            if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) return
            manager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                1_000L,
                0f,
                listener,
                Looper.getMainLooper()
            )
            manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { onLocation(it) }
            listening = true
        }
    }

    fun stop() {
        if (!listening) return
        runCatching { locationManager?.removeUpdates(listener) }
        listening = false
        _speedKmh.value = null
    }

    fun refresh(enabled: Boolean) {
        if (enabled) start() else stop()
    }

    private fun onLocation(location: Location) {
        val speed = if (location.hasSpeed()) {
            location.speed
        } else {
            // Bazı cihazlar hız alanını doldurmaz; son iki konum arasından hesaplanır.
            val previous = lastLocation
            lastLocation = location
            if (previous != null) {
                val seconds = (location.time - previous.time) / 1000f
                if (seconds > 0.5f) previous.distanceTo(location) / seconds else 0f
            } else {
                0f
            }
        }
        _speedKmh.value = (speed * 3.6f).coerceIn(0f, 400f)
    }

    private var lastLocation: Location? = null
}
