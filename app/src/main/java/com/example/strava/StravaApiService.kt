package com.example.strava

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class StravaTokenResponse(
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "refresh_token") val refreshToken: String,
    @Json(name = "expires_at") val expiresAt: Long,
    @Json(name = "athlete") val athlete: StravaAthleteSummary? = null
)

@JsonClass(generateAdapter = true)
data class StravaAthleteSummary(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "firstname") val firstname: String? = null,
    @Json(name = "lastname") val lastname: String? = null
)

@JsonClass(generateAdapter = true)
data class StravaAthleteResponse(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "firstname") val firstname: String? = null,
    @Json(name = "lastname") val lastname: String? = null,
    @Json(name = "bikes") val bikes: List<StravaGearDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class StravaGearDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "primary") val primary: Boolean = false,
    @Json(name = "distance") val distanceMeters: Double = 0.0,
    @Json(name = "brand_name") val brandName: String? = null,
    @Json(name = "model_name") val modelName: String? = null
) {
    val distanceKm: Double
        get() = distanceMeters / 1000.0
}

@JsonClass(generateAdapter = true)
data class StravaActivityDto(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "name") val name: String = "",
    @Json(name = "distance") val distanceMeters: Double = 0.0,
    @Json(name = "sport_type") val sportType: String? = null,
    @Json(name = "gear_id") val gearId: String? = null,
    @Json(name = "start_date_local") val startDateLocal: String? = null
)

interface StravaApiService {

    @FormUrlEncoded
    @POST("oauth/token")
    suspend fun exchangeCodeForToken(
        @Field("client_id") clientId: String,
        @Field("client_secret") clientSecret: String,
        @Field("code") code: String,
        @Field("grant_type") grantType: String = "authorization_code"
    ): StravaTokenResponse

    @FormUrlEncoded
    @POST("oauth/token")
    suspend fun refreshAccessToken(
        @Field("client_id") clientId: String,
        @Field("client_secret") clientSecret: String,
        @Field("refresh_token") refreshToken: String,
        @Field("grant_type") grantType: String = "refresh_token"
    ): StravaTokenResponse

    @GET("api/v3/athlete")
    suspend fun getAuthenticatedAthlete(
        @Header("Authorization") bearerToken: String
    ): StravaAthleteResponse

    @GET("api/v3/athlete/activities")
    suspend fun getRecentActivities(
        @Header("Authorization") bearerToken: String,
        @Query("per_page") perPage: Int = 20
    ): List<StravaActivityDto>

    companion object {
        private const val BASE_URL = "https://www.strava.com/"

        fun create(): StravaApiService {
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()
            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(StravaApiService::class.java)
        }
    }
}
