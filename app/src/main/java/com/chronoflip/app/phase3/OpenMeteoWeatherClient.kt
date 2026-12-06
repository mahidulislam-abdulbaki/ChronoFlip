package com.chronoflip.app.phase3

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Manual-location weather client. Call only after the user explicitly enables Weather. */
class OpenMeteoWeatherClient(
    private val connectTimeoutMs: Int = 8_000,
    private val readTimeoutMs: Int = 8_000
) {
    private companion object { const val MAX_RESPONSE_BYTES = 256 * 1024 }
    suspend fun current(latitude: Double, longitude: Double, locationLabel: String): WeatherSnapshot =
        withContext(Dispatchers.IO) {
            require(latitude in -90.0..90.0 && longitude in -180.0..180.0) { "Invalid coordinates" }
            val url = URL("https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,weather_code&timezone=auto")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "ChronoFlip/0.1")
            }
            try {
                val status = connection.responseCode
                check(status in 200..299) { "Weather provider returned HTTP $status" }
                val stream = connection.inputStream
                val body = stream.use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(2 * 1024)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_RESPONSE_BYTES) { "Weather response exceeds the size limit" }
                        output.write(buffer, 0, count)
                    }
                    output.toString(Charsets.UTF_8.name())
                }
                val current = JSONObject(body).getJSONObject("current")
                val temperature = current.getDouble("temperature_2m")
                val code = current.getInt("weather_code")
                require(temperature.isFinite()) { "Invalid weather temperature" }
                WeatherSnapshot(locationLabel, temperature, code.toString(), System.currentTimeMillis())
            } finally {
                connection.disconnect()
            }
        }
}

/** Open-Meteo WMO weather interpretation; unknown codes remain explicit. */
fun weatherConditionLabel(code: String): String = when (code.toIntOrNull()) {
    0 -> "Clear sky"
    1 -> "Mainly clear"
    2 -> "Partly cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    51, 53, 55 -> "Drizzle"
    56, 57 -> "Freezing drizzle"
    61, 63, 65 -> "Rain"
    66, 67 -> "Freezing rain"
    71, 73, 75, 77 -> "Snow"
    80, 81, 82 -> "Rain showers"
    85, 86 -> "Snow showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "Weather code $code"
}
