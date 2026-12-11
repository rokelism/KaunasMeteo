package lt.kaunas.meteo.data.model

import com.google.gson.annotations.SerializedName

data class MeteoForecastResponse(
    @SerializedName("place") val place: MeteoPlace? = null,
    @SerializedName("forecastType") val forecastType: String? = null,
    @SerializedName("forecastCreationTimeUtc") val forecastCreationTimeUtc: String? = null,
    @SerializedName("forecastTimestamps") val forecastTimestamps: List<ForecastTimestamp>? = null
)

data class MeteoPlace(
    @SerializedName("code") val code: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("administrativeDivision") val administrativeDivision: String? = null,
    @SerializedName("country") val country: String? = null,
    @SerializedName("coordinates") val coordinates: MeteoCoordinates? = null
)

data class MeteoCoordinates(
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null
)

data class ForecastTimestamp(
    @SerializedName("forecastTimeUtc") val forecastTimeUtc: String? = null,
    @SerializedName("airTemperature") val airTemperature: Double? = null,
    @SerializedName("feelsLikeTemperature") val feelsLikeTemperature: Double? = null,
    @SerializedName("windSpeed") val windSpeed: Double? = null,
    @SerializedName("windGust") val windGust: Double? = null,
    @SerializedName("windDirection") val windDirection: Int? = null,
    @SerializedName("cloudCover") val cloudCover: Int? = null,
    @SerializedName("seaLevelPressure") val seaLevelPressure: Double? = null,
    @SerializedName("relativeHumidity") val relativeHumidity: Int? = null,
    @SerializedName("totalPrecipitation") val totalPrecipitation: Double? = null,
    @SerializedName("conditionCode") val conditionCode: String? = null
)

data class DailyForecastSummary(
    val dateIso: String,
    val chipTitle: String,
    val chipSubtitle: String,
    val fullDateLabel: String,
    val minTemp: Double,
    val maxTemp: Double,
    val feelsLikeAvg: Double,
    val maxWindSpeed: Double,
    val totalPrecipitation: Double,
    val humidityAvg: Int,
    val dominantConditionCode: String,
    val conditionLabelLt: String
)

data class KaunasForecastData(
    val placeName: String,
    val latitude: Double,
    val longitude: Double,
    val forecastCreationTimeUtc: String,
    val days: List<DailyForecastSummary>
)
