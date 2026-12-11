package lt.kaunas.meteo.data.repository

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lt.kaunas.meteo.data.model.DailyForecastSummary
import lt.kaunas.meteo.data.model.KaunasForecastData
import lt.kaunas.meteo.data.remote.MeteoApiService
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

class MeteoRepository(
    private val apiService: MeteoApiService = MeteoApiService.create(),
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val utcFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
    private val vilniusZone = ZoneId.of("Europe/Vilnius")
    private val ltLocale = Locale("lt", "LT")
    private val shortDateFormatter = DateTimeFormatter.ofPattern("MM-dd", ltLocale)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("yyyy 'm.' MMMM d 'd.'", ltLocale)

    private data class ParsedForecastEntry(
        val localDateTime: LocalDateTime,
        val airTemperature: Double,
        val feelsLikeTemperature: Double?,
        val windSpeed: Double?,
        val relativeHumidity: Int?,
        val totalPrecipitation: Double?,
        val conditionCode: String?
    )

    suspend fun fetchKaunasForecast(): Result<KaunasForecastData> = withContext(Dispatchers.IO) {
        if (firebaseAuth.currentUser == null) {
            return@withContext Result.failure(
                IllegalStateException("Prisijunkite per Firebase Authentication, kad galėtumėte gauti orų prognozę.")
            )
        }

        runCatching {
            val response = apiService.getLongTermForecast("kaunas")
            val place = response.place
                ?: throw IllegalStateException("meteo.lt API negrąžino vietovės duomenų.")
            val coordinates = place.coordinates
                ?: throw IllegalStateException("meteo.lt API negrąžino vietovės koordinačių.")
            val latitude = coordinates.latitude?.takeIf { it.isFinite() }
                ?: throw IllegalStateException("meteo.lt API grąžino netinkamą platumą.")
            val longitude = coordinates.longitude?.takeIf { it.isFinite() }
                ?: throw IllegalStateException("meteo.lt API grąžino netinkamą ilgumą.")

            val todayVilnius = LocalDate.now(vilniusZone)

            val grouped = response.forecastTimestamps.orEmpty()
                .mapNotNull { entry ->
                    val localDt = parseUtcToVilnius(entry.forecastTimeUtc) ?: return@mapNotNull null
                    val airTemp = entry.airTemperature?.takeIf { it.isFinite() } ?: return@mapNotNull null
                    ParsedForecastEntry(
                        localDateTime = localDt,
                        airTemperature = airTemp,
                        feelsLikeTemperature = entry.feelsLikeTemperature?.takeIf { it.isFinite() },
                        windSpeed = entry.windSpeed?.takeIf { it.isFinite() },
                        relativeHumidity = entry.relativeHumidity,
                        totalPrecipitation = entry.totalPrecipitation?.takeIf { it.isFinite() },
                        conditionCode = entry.conditionCode
                    )
                }
                .groupBy { it.localDateTime.toLocalDate() }
                .toSortedMap()

            val dailySummaries = grouped.entries.map { (date, entries) ->
                summarizeDay(date, todayVilnius, entries)
            }

            if (dailySummaries.isEmpty()) {
                throw IllegalStateException("meteo.lt API negrąžino galiojančių prognozės įrašų.")
            }

            KaunasForecastData(
                placeName = place.name?.takeIf { it.isNotBlank() } ?: "Kaunas",
                latitude = latitude,
                longitude = longitude,
                forecastCreationTimeUtc = response.forecastCreationTimeUtc.orEmpty(),
                days = dailySummaries
            )
        }
    }

    private fun parseUtcToVilnius(utcString: String?): LocalDateTime? {
        if (utcString.isNullOrBlank()) return null
        val trimmed = utcString.trim()
        return try {
            val utcDateTime = LocalDateTime.parse(trimmed, utcFormatter)
            utcDateTime.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(vilniusZone)
                .toLocalDateTime()
        } catch (_: Exception) {
            try {
                Instant.parse(trimmed)
                    .atZone(vilniusZone)
                    .toLocalDateTime()
            } catch (_: Exception) {
                try {
                    OffsetDateTime.parse(trimmed)
                        .atZoneSameInstant(vilniusZone)
                        .toLocalDateTime()
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    private fun summarizeDay(
        date: LocalDate,
        today: LocalDate,
        entries: List<ParsedForecastEntry>
    ): DailyForecastSummary {
        val minTemp = entries.minOf { it.airTemperature }
        val maxTemp = entries.maxOf { it.airTemperature }
        val feelsLikeAvg = entries
            .mapNotNull { it.feelsLikeTemperature }
            .ifEmpty { entries.map { it.airTemperature } }
            .average()
        val maxWind = entries.mapNotNull { it.windSpeed }.maxOrNull() ?: 0.0
        val totalPrecip = entries.sumOf { it.totalPrecipitation ?: 0.0 }
        val humidityAvg = entries
            .mapNotNull { it.relativeHumidity }
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.roundToInt()
            ?: 0

        val daytimeEntries = entries
            .filter { it.localDateTime.hour in 8..19 }
            .ifEmpty { entries }

        val dominantCode = daytimeEntries
            .mapNotNull { it.conditionCode?.takeIf(String::isNotBlank) }
            .ifEmpty { entries.mapNotNull { it.conditionCode?.takeIf(String::isNotBlank) } }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            ?: "unknown"

        val chipTitle = when (date) {
            today -> "Šiandien"
            today.plusDays(1) -> "Rytoj"
            else -> shortWeekdayLt(date.dayOfWeek)
        }

        val fullLabel = when (date) {
            today -> "Šiandien, ${date.format(fullDateFormatter)}"
            today.plusDays(1) -> "Rytoj, ${date.format(fullDateFormatter)}"
            else -> "${fullWeekdayLt(date.dayOfWeek)}, ${date.format(fullDateFormatter)}"
        }

        return DailyForecastSummary(
            dateIso = date.toString(),
            chipTitle = chipTitle,
            chipSubtitle = date.format(shortDateFormatter),
            fullDateLabel = fullLabel,
            minTemp = minTemp,
            maxTemp = maxTemp,
            feelsLikeAvg = feelsLikeAvg,
            maxWindSpeed = maxWind,
            totalPrecipitation = totalPrecip,
            humidityAvg = humidityAvg,
            dominantConditionCode = dominantCode,
            conditionLabelLt = translateConditionCode(dominantCode)
        )
    }

    private fun shortWeekdayLt(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Pr"
        DayOfWeek.TUESDAY -> "An"
        DayOfWeek.WEDNESDAY -> "Tr"
        DayOfWeek.THURSDAY -> "Kt"
        DayOfWeek.FRIDAY -> "Pn"
        DayOfWeek.SATURDAY -> "Št"
        DayOfWeek.SUNDAY -> "Sk"
    }

    private fun fullWeekdayLt(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Pirmadienis"
        DayOfWeek.TUESDAY -> "Antradienis"
        DayOfWeek.WEDNESDAY -> "Trečiadienis"
        DayOfWeek.THURSDAY -> "Ketvirtadienis"
        DayOfWeek.FRIDAY -> "Penktadienis"
        DayOfWeek.SATURDAY -> "Šeštadienis"
        DayOfWeek.SUNDAY -> "Sekmadienis"
    }

    companion object {
        fun translateConditionCode(code: String?): String = when (code) {
            "clear" -> "Giedra"
            "partly-cloudy", "isolated-clouds" -> "Mažai debesuota"
            "cloudy-with-sunny-intervals", "scattered-clouds" -> "Debesuota su pragiedruliais"
            "cloudy", "overcast" -> "Debesuota"
            "light-rain" -> "Nedidelis lietus"
            "rain", "moderate-rain" -> "Lietus"
            "heavy-rain" -> "Smarkus lietus"
            "thunder" -> "Perkūnija"
            "isolated-thunderstorms" -> "Trumpalaikė perkūnija"
            "thunderstorms" -> "Audra su perkūnija"
            "heavy-rain-with-thunderstorms" -> "Smarki liūtis su perkūnija"
            "light-sleet" -> "Nedidelė šlapdriba"
            "sleet" -> "Šlapdriba"
            "freezing-rain" -> "Lijundra"
            "hail" -> "Kruša"
            "light-snow" -> "Nedidelis sniegas"
            "snow" -> "Sniegas"
            "heavy-snow" -> "Smarkus sniegas"
            "fog" -> "Rūkas"
            "mist" -> "Migla"
            else -> "Kintami orai"
        }
    }
}
