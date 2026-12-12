package app.yourfeed.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class WeatherHour(val label: String, val temp: Int, val code: Int, val isDay: Boolean, val rainChance: Int, val hour: Int)
data class WeatherDay(val label: String, val code: Int, val high: Int, val low: Int, val rainChance: Int)

data class Weather(
    val place: String,
    val temp: Int,
    val feelsLike: Int,
    val code: Int,
    val isDay: Boolean,
    val high: Int,
    val low: Int,
    /** Highest chance of rain in the remaining hours of today. */
    val rainChance: Int,
    val hours: List<WeatherHour>,
    val days: List<WeatherDay>,
) {
    val description get() = describe(code)
}

/** WMO weather codes, as Open-Meteo returns them. */
fun describe(code: Int): String = when (code) {
    0 -> "Clear"
    1 -> "Mostly clear"
    2 -> "Partly cloudy"
    3 -> "Cloudy"
    45, 48 -> "Fog"
    51, 53, 55, 56, 57 -> "Drizzle"
    61, 63, 66, 80, 81 -> "Rain"
    65, 67, 82 -> "Heavy rain"
    71, 73, 77, 85 -> "Snow"
    75, 86 -> "Heavy snow"
    95, 96, 99 -> "Thunderstorms"
    else -> "—"
}

object WeatherSource {
    private const val PREFS = "location"

    suspend fun load(context: Context): Weather? = withContext(Dispatchers.IO) {
        val loc = currentLocation(context) ?: return@withContext null
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${loc.first}&longitude=${loc.second}" +
            "&current=temperature_2m,apparent_temperature,weather_code,is_day" +
            "&hourly=temperature_2m,weather_code,is_day,precipitation_probability" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&forecast_days=6&timezone=auto"
        val json = JSONObject(Http.get(url))
        val current = json.getJSONObject("current")
        val hourly = json.getJSONObject("hourly")
        val daily = json.getJSONObject("daily")

        // Hourly times are local to the place; start at the current hour.
        val now = LocalDateTime.parse(current.getString("time")).withMinute(0)
        val times = hourly.getJSONArray("time")
        val hours = (0 until times.length())
            .map { LocalDateTime.parse(times.getString(it)) to it }
            .filter { !it.first.isBefore(now) }
            .take(6)
            .mapIndexed { n, (t, i) ->
                WeatherHour(
                    label = if (n == 0) "Now" else "%02d:00".format(t.hour),
                    temp = hourly.getJSONArray("temperature_2m").getDouble(i).roundToInt(),
                    code = hourly.getJSONArray("weather_code").getInt(i),
                    isDay = hourly.getJSONArray("is_day").getInt(i) == 1,
                    rainChance = hourly.getJSONArray("precipitation_probability").optInt(i, 0),
                    hour = t.hour,
                )
            }
        // Chance of rain for what's left of today, not the whole day.
        val restOfToday = (0 until times.length())
            .map { LocalDateTime.parse(times.getString(it)) to it }
            .filter { !it.first.isBefore(now) && it.first.toLocalDate() == now.toLocalDate() }
            .maxOfOrNull { hourly.getJSONArray("precipitation_probability").optInt(it.second, 0) } ?: 0

        val dates = daily.getJSONArray("time")
        val days = (0 until dates.length()).map { i ->
            val date = LocalDate.parse(dates.getString(i))
            WeatherDay(
                label = if (i == 0) "Today" else date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                code = daily.getJSONArray("weather_code").getInt(i),
                high = daily.getJSONArray("temperature_2m_max").getDouble(i).roundToInt(),
                low = daily.getJSONArray("temperature_2m_min").getDouble(i).roundToInt(),
                rainChance = daily.getJSONArray("precipitation_probability_max").optInt(i, 0),
            )
        }
        Weather(
            place = loc.third,
            temp = current.getDouble("temperature_2m").roundToInt(),
            feelsLike = current.getDouble("apparent_temperature").roundToInt(),
            code = current.getInt("weather_code"),
            isDay = current.getInt("is_day") == 1,
            high = days.firstOrNull()?.high ?: 0,
            low = days.firstOrNull()?.low ?: 0,
            rainChance = restOfToday,
            hours = hours,
            days = days.drop(1),
        )
    }

    /** Latitude, longitude and place name. Falls back to the last place seen, so travel days still work offline. */
    private suspend fun currentLocation(context: Context): Triple<Double, Double, String>? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Android may refuse a location fix while the feed loads in the background;
        // the last place seen is then used instead of giving up.
        val fresh = if (Access.location(context)) runCatching { freshLocation(context) }.getOrNull() else null
        if (fresh != null) {
            val place = placeName(context, fresh) ?: prefs.getString("place", null) ?: ""
            prefs.edit()
                .putString("lat", fresh.latitude.toString())
                .putString("lon", fresh.longitude.toString())
                .putString("place", place)
                .apply()
            return Triple(round(fresh.latitude), round(fresh.longitude), place)
        }
        val lat = prefs.getString("lat", null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString("lon", null)?.toDoubleOrNull() ?: return null
        return Triple(round(lat), round(lon), prefs.getString("place", "") ?: "")
    }

    /** Two decimals is about a kilometre: plenty for weather, and less precise data leaves the phone. */
    private fun round(v: Double) = (v * 100).roundToInt() / 100.0

    @SuppressLint("MissingPermission")
    private suspend fun freshLocation(context: Context): Location? {
        val lm = context.getSystemService(LocationManager::class.java)
        val provider = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { lm.hasProvider(it) && lm.isProviderEnabled(it) }
        val current = if (provider != null) {
            withTimeoutOrNull(8_000) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    lm.getCurrentLocation(provider, signal, context.mainExecutor) { cont.resume(it) }
                }
            }
        } else {
            null
        }
        return current ?: lm.getProviders(true)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
    }

    @Suppress("DEPRECATION")
    private fun placeName(context: Context, location: Location): String? = runCatching {
        if (!Geocoder.isPresent()) return null
        val address = Geocoder(context).getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull()
        address?.locality ?: address?.subAdminArea ?: address?.adminArea
    }.getOrNull()
}
