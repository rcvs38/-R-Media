package com.rmedia.dashboard.system

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.location.Location
import android.location.LocationManager
import android.util.Log
import com.rmedia.dashboard.RMediaApp
import com.rmedia.dashboard.data.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Araç Bluetooth bağlantısı dinleyici:
 * - Bluetooth cihaz bağlandığında (ACTION_ACL_CONNECTED): eğer ayar açıksa R-Media'yı açar.
 * - Bluetooth cihaz ayrıldığında (ACTION_ACL_DISCONNECTED): son GPS konumunu "Park Konumu" olarak kaydeder.
 *
 * Not: Bu receiver manifest'te statik kayıtlıdır; uygulama kapalıyken de tetiklenir.
 * Uygulama açma işlemi için FLAG_ACTIVITY_NEW_TASK kullanılır.
 */
class BluetoothCarReceiver : BroadcastReceiver() {

    private val TAG = "BluetoothCarReceiver"

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
        val deviceName = device?.name ?: "Bilinmeyen Cihaz"

        when (action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                Log.i(TAG, "Bluetooth bağlandı: $deviceName")
                handleBluetoothConnected(context, deviceName)
            }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                Log.i(TAG, "Bluetooth ayrıldı: $deviceName")
                handleBluetoothDisconnected(context, deviceName)
            }
        }
    }

    /** Bluetooth bağlandığında: autoLaunchOnBluetooth açıksa uygulamayı başlat. */
    private fun handleBluetoothConnected(context: Context, deviceName: String) {
        val prefs = AppPreferences(context)
        if (!prefs.autoLaunchOnBluetooth) return

        // Uygulamayı ana aktivite ile başlat (singleTask launchMode sayesinde varsa getirir)
        val launchIntent = Intent(context, com.rmedia.dashboard.MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("from_bluetooth_auto_launch", true)
            putExtra("bluetooth_device_name", deviceName)
        }
        try {
            context.startActivity(launchIntent)
        } catch (e: Exception) {
            Log.w(TAG, "Uygulama başlatılamadı: ${e.message}")
        }
    }

    /** Bluetooth ayrıldığında: son GPS konumunu park konumu olarak kaydet. */
    private fun handleBluetoothDisconnected(context: Context, deviceName: String) {
        val prefs = AppPreferences(context)
        val scope = CoroutineScope(Dispatchers.IO)

        scope.launch {
            val location = getLastKnownLocation(context)
            location?.let { loc ->
                prefs.parkingLatitude = loc.latitude
                prefs.parkingLongitude = loc.longitude
                prefs.parkingTimestamp = System.currentTimeMillis()
                Log.i(TAG, "Park konumu kaydedildi: ${loc.latitude}, ${loc.longitude}")
            } ?: run {
                Log.w(TAG, "Park konumu alınamadı (konum izni yok veya GPS kapalı)")
            }
        }
    }

    /** Son bilinen konumu alır (GPS veya Network provider). */
    @Suppress("MissingPermission")
    private fun getLastKnownLocation(context: Context): Location? {
        val locationManager = context.getSystemService(LocationManager::class.java) ?: return null
        val hasPermission = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            || androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (!hasPermission) return null

        // Önce GPS provider dene
        var loc = runCatching { locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
        if (loc != null) return loc

        // Sonra Network provider
        loc = runCatching { locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
        if (loc != null) return loc

        // Son çare: Passive provider
        return runCatching { locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER) }.getOrNull()
    }

    companion object {
        /** Bu receiver'ın dinlediği intent action'ları. */
        val ACTIONS = arrayOf(
            BluetoothDevice.ACTION_ACL_CONNECTED,
            BluetoothDevice.ACTION_ACL_DISCONNECTED
        )
    }
}