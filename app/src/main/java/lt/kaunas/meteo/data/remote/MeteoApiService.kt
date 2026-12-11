package lt.kaunas.meteo.data.remote

import lt.kaunas.meteo.data.model.MeteoForecastResponse
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface MeteoApiService {

    @GET("v1/places/{placeCode}/forecasts/long-term")
    suspend fun getLongTermForecast(
        @Path("placeCode") placeCode: String = "kaunas"
    ): MeteoForecastResponse

    companion object {
        private const val BASE_URL = "https://api.meteo.lt/"

        fun create(): MeteoApiService {
            val userAgentInterceptor = Interceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "KaunasMeteoAndroid/1.0")
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(request)
            }

            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }

            val client = OkHttpClient.Builder()
                .addInterceptor(userAgentInterceptor)
                .addInterceptor(logging)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(MeteoApiService::class.java)
        }
    }
}
