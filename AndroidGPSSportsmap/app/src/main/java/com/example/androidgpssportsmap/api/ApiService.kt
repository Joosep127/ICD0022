package com.example.androidgpssportsmap.api

import com.example.androidgpssportsmap.model.RenewRefreshTokenRequest
import com.example.androidgpssportsmap.model.CredentialRequest
import com.example.androidgpssportsmap.model.SessionRequest
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap

interface ApiService {

    // Account
    @POST("account/Register")
    suspend fun register(
        @Query("jwtExpiresInSeconds") jwtExpiresInSeconds: Int,
        @Query("refreshTokenExpiresInSeconds") refreshTokenExpiresInSeconds: Int,
        @Body body: CredentialRequest
    ): JsonElement

    @POST("account/Login")
    suspend fun login(
        @Query("jwtExpiresInSeconds") jwtExpiresInSeconds: Int,
        @Query("refreshTokenExpiresInSeconds") refreshTokenExpiresInSeconds: Int,
        @Body body: CredentialRequest
    ): JsonElement

    @GET("account/Me")
    suspend fun me(): JsonElement

    @POST("account/RenewRefreshToken")
    suspend fun renewRefreshToken(
        @Header("Authorization") authorization: String,
        @Query("jwtExpiresInSeconds") jwtExpiresInSeconds: Int,
        @Query("refreshTokenExpiresInSeconds") refreshTokenExpiresInSeconds: Int,
        @Body body: RenewRefreshTokenRequest
    ): Response<JsonElement>

    @POST("account/Logout")
    suspend fun logout(
        @Header("Authorization") authorization: String,
        @Body body: JsonObject
    ): Response<Unit>

    @GET("recordings/types")
    suspend fun getRecordingTypes(@Header("Authorization") authorization: String): Response<JsonElement>

    @GET("recordings/settings")
    suspend fun getRecordingSettings(): JsonElement

    @POST("recordings")
    suspend fun startRecording(
        @Header("Authorization") authorization: String,
        @Body body: SessionRequest): Response<JsonElement>

    @GET("recordings/current")
    suspend fun getCurrentRecording(
        @Header("Authorization") authorization: String
    ): Response<JsonElement>

    @POST("recordings/{id}/locations")
    suspend fun uploadLocations(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Body body: JsonElement
    ): JsonElement

    @POST("recordings/{id}/stop")
    suspend fun stopRecording(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Body body: JsonElement
    ): JsonElement

    @GET("recordings")
    suspend fun getRecordings(
        @QueryMap paging: Map<String, String> = emptyMap()
    ): JsonElement

    @GET("recordings/{id}")
    suspend fun getRecording(@Header("Authorization") authorization: String, @Path("id") id: String): JsonElement

    @GET("recordings/{id}/locations")
    suspend fun getRecordingLocations(
        @Path("id") id: String,
        @QueryMap paging: Map<String, String> = emptyMap()
    ): JsonElement

    @PUT("recordings/{id}/settings")
    suspend fun updateRecordingSettings(
        @Path("id") id: String,
        @Body body: JsonElement
    ): JsonElement

    @DELETE("recordings/{id}")
    suspend fun deleteRecording(@Path("id") id: String): Response<Unit>

    @DELETE("recordings")
    suspend fun deleteRecordings(): Response<Unit>

    // Competition
    @GET("participation/current")
    suspend fun getCurrentParticipation(): JsonElement

    @POST("participation/discovery")
    suspend fun discoverCompetition(@Body body: JsonElement): JsonElement

    @POST("participation/competitions/{competitionId}/sessions/{sessionId}/confirm")
    suspend fun confirmCourse(
        @Path("competitionId") competitionId: String,
        @Path("sessionId") sessionId: String,
        @Body body: JsonElement
    ): JsonElement

    @GET("participation/competitions/{competitionId}/sessions/{sessionId}/my-course")
    suspend fun getMyCourse(
        @Path("competitionId") competitionId: String,
        @Path("sessionId") sessionId: String
    ): JsonElement

    @GET("participation/competitions/{competitionId}/sessions/{sessionId}/progress")
    suspend fun getProgress(
        @Path("competitionId") competitionId: String,
        @Path("sessionId") sessionId: String
    ): JsonElement

    @POST("participation/competitions/{competitionId}/sessions/{sessionId}/submissions")
    suspend fun submitCompetitionCode(
        @Path("competitionId") competitionId: String,
        @Path("sessionId") sessionId: String,
        @Body body: JsonElement
    ): JsonElement

    @POST("participation/competitions/{competitionId}/sessions/{sessionId}/cancel")
    suspend fun cancelParticipation(
        @Path("competitionId") competitionId: String,
        @Path("sessionId") sessionId: String,
        @Body body: JsonElement
    ): JsonElement

    @GET("participation/participations")
    suspend fun getParticipationHistory(
        @QueryMap paging: Map<String, String> = emptyMap()
    ): JsonElement

    @GET("participation/competitions/{competitionId}/sessions/{sessionId}/participations/{participationId}")
    suspend fun getParticipation(
        @Path("competitionId") competitionId: String,
        @Path("sessionId") sessionId: String,
        @Path("participationId") participationId: String
    ): JsonElement
}