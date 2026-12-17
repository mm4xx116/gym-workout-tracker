package ua.kpi.gymtracker.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import ua.kpi.gymtracker.shared.AuthRequest
import ua.kpi.gymtracker.shared.AuthResponse
import ua.kpi.gymtracker.shared.SyncRequest
import ua.kpi.gymtracker.shared.SyncResponse
import java.util.concurrent.TimeUnit

interface GymApi {

    @POST("api/auth/register")
    suspend fun register(@Body request: AuthRequest): AuthResponse

    @POST("api/auth/login")
    suspend fun login(@Body request: AuthRequest): AuthResponse

    @POST("api/sync")
    suspend fun sync(@Header("Authorization") authorization: String, @Body request: SyncRequest): SyncResponse
}

@Serializable
data class WgerPage(val count: Int, val next: String? = null, val results: List<WgerExercise>)

@Serializable
data class WgerExercise(
    val id: Int,
    val equipment: List<WgerEquipment> = emptyList(),
    val translations: List<WgerTranslation> = emptyList()
)

@Serializable
data class WgerEquipment(val id: Int, val name: String)

@Serializable
data class WgerTranslation(val name: String, val description: String = "", val language: Int)

interface WgerApi {

    @GET("api/v2/exerciseinfo/?format=json")
    suspend fun exercises(
        @Query("category") category: Int,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int
    ): WgerPage
}

class ApiFactory {

    val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun gymApi(serverUrl: String): GymApi = retrofit(serverUrl).create(GymApi::class.java)

    fun wgerApi(baseUrl: String = "https://wger.de"): WgerApi = retrofit(baseUrl).create(WgerApi::class.java)

    private fun retrofit(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl.trimEnd('/') + "/")
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
