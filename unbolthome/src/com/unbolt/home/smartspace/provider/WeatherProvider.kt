/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.smartspace.provider

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.unbolt.home.smartspace.model.SmartspaceAction
import com.unbolt.home.smartspace.model.SmartspaceScores
import com.unbolt.home.smartspace.model.SmartspaceTarget
import com.unbolt.home.launcher.R
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import org.json.JSONObject

/**
 * Weather for the smartspace line, via Open-Meteo (no API key, no account).
 *
 * Deliberately optional and self-healing: it is off by default, asks for
 * coarse location only when the user turns it on, and any failure (no
 * permission, no fix, no network, bad response) simply produces no target —
 * the smartspace keeps working exactly as before.
 */
class WeatherProvider(context: Context) : SmartspaceDataSource(
    context,
    R.string.smartspace_weather,
    { smartspaceWeather },
) {
    override val internalTargets: Flow<List<SmartspaceTarget>> = flow {
        while (true) {
            emit(listOfNotNull(fetchTarget()))
            delay(REFRESH_MS)
        }
    }.catch { emit(emptyList()) }

    private fun hasLocationPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    private fun lastLocation(): Pair<Double, Double>? {
        if (!hasLocationPermission()) return null
        val manager = context.getSystemService<LocationManager>() ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        for (provider in providers) {
            val location = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            if (location != null) return location.latitude to location.longitude
        }
        return null
    }

    private fun fetchTarget(): SmartspaceTarget? {
        val (lat, lon) = lastLocation() ?: return null
        val json = runCatching { request(lat, lon) }.getOrNull() ?: return null
        val current = runCatching { json.getJSONObject("current") }.getOrNull() ?: return null
        val temp = runCatching { Math.round(current.getDouble("temperature_2m")).toInt() }
            .getOrNull() ?: return null
        val code = runCatching { current.getInt("weather_code") }.getOrDefault(-1)
        return SmartspaceTarget(
            id = "weather",
            headerAction = SmartspaceAction(
                id = "weatherAction",
                icon = Icon.createWithResource(context, iconFor(code)),
                title = context.getString(R.string.smartspace_weather_title, temp),
                subtitle = context.getString(conditionFor(code)),
            ),
            score = SmartspaceScores.SCORE_BATTERY,
            featureType = SmartspaceTarget.FeatureType.FEATURE_CALENDAR,
        )
    }

    private fun request(lat: Double, lon: Double): JSONObject {
        val url = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code&timezone=auto",
        )
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
        }
        try {
            if (connection.responseCode != 200) {
                throw IllegalStateException("weather http ${connection.responseCode}")
            }
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun conditionFor(code: Int): Int = when (code) {
        0 -> R.string.weather_clear
        1, 2 -> R.string.weather_partly_cloudy
        3 -> R.string.weather_cloudy
        45, 48 -> R.string.weather_fog
        in 51..67, in 80..82 -> R.string.weather_rain
        in 71..77, 85, 86 -> R.string.weather_snow
        in 95..99 -> R.string.weather_storm
        else -> R.string.weather_unknown
    }

    private fun iconFor(code: Int): Int = when (code) {
        0 -> R.drawable.ic_weather_clear
        1, 2, 3 -> R.drawable.ic_weather_cloud
        in 51..67, in 80..82, in 95..99 -> R.drawable.ic_weather_rain
        in 71..77, 85, 86 -> R.drawable.ic_weather_snow
        else -> R.drawable.ic_weather_cloud
    }

    private companion object {
        const val REFRESH_MS = 30 * 60 * 1000L
    }
}
