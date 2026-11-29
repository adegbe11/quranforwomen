package com.quranforwomen.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import java.util.Locale

actual class DeviceLocation actual constructor(private val context: Context) {
    actual fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Asks every source the phone has at once (network, fused, GPS) and keeps the first answer. */
    @SuppressLint("MissingPermission")
    actual fun request(onResult: (Pair<Double, Double>?) -> Unit) {
        val lm = context.getSystemService(LocationManager::class.java) ?: return onResult(null)
        val providers = buildList {
            add(LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
            // GPS needs precise location, which this app never asks for. Approximate is plenty for prayer times.
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                add(LocationManager.GPS_PROVIDER)
            }
        }.filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

        fun lastKnown(): Location? =
            (providers + LocationManager.PASSIVE_PROVIDER)
                .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.time }

        fun fallback() = onResult(lastKnown()?.let { it.latitude to it.longitude })

        if (providers.isEmpty()) {
            // Location is switched off on the phone; use the last known place if there is one.
            fallback()
            return
        }
        val signals = providers.map { CancellationSignal() }
        var answered = false
        var pending = providers.size
        fun failed() {
            pending--
            if (!answered && pending == 0) fallback()
        }
        providers.forEachIndexed { index, provider ->
            val started = runCatching {
                LocationManagerCompat.getCurrentLocation(lm, provider, signals[index], ContextCompat.getMainExecutor(context)) { location ->
                    pending--
                    if (answered) return@getCurrentLocation
                    if (location != null) {
                        answered = true
                        signals.forEach { runCatching { it.cancel() } }
                        onResult(location.latitude to location.longitude)
                    } else if (pending == 0) {
                        fallback()
                    }
                }
            }.isSuccess
            // A provider that refuses (a permission or a phone quirk) must never crash the app.
            if (!started) failed()
        }
    }

    @Suppress("DEPRECATION")
    actual fun cityName(lat: Double, lon: Double): Pair<String?, String?> = runCatching {
        if (!Geocoder.isPresent()) return null to null
        val mark = Geocoder(context, Locale.getDefault()).getFromLocation(lat, lon, 1)?.firstOrNull()
        val name = listOfNotNull(mark?.locality ?: mark?.subAdminArea, mark?.countryName).joinToString(", ")
        name.ifEmpty { null } to mark?.countryCode
    }.getOrDefault(null to null)

    private var sensorListener: SensorEventListener? = null

    actual val hasCompass: Boolean
        get() = context.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null

    actual fun startHeading(lat: Double?, lon: Double?, onUnreliable: (Boolean) -> Unit, onHeading: (Double) -> Unit) {
        val sm = context.getSystemService(SensorManager::class.java) ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: return
        val declination = lat?.let {
            GeomagneticField(it.toFloat(), (lon ?: 0.0).toFloat(), 0f, System.currentTimeMillis()).declination
        } ?: 0f
        val rotation = FloatArray(9)
        val orientation = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotation, event.values)
                SensorManager.getOrientation(rotation, orientation)
                onHeading((Math.toDegrees(orientation[0].toDouble()) + declination + 360) % 360)
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                onUnreliable(accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW)
            }
        }
        sensorListener = listener
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    actual fun stopHeading() {
        val sm = context.getSystemService(SensorManager::class.java)
        sensorListener?.let { sm?.unregisterListener(it) }
        sensorListener = null
    }
}
