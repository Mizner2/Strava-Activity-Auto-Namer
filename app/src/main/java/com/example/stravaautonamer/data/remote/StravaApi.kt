// app/src/main/java/com/example/stravaautonamer/data/remote/StravaApi.kt
package com.example.stravaautonamer.data.remote

import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface StravaApi {
    @GET("athlete/activities")
    suspend fun listActivities(
        @Header("Authorization") auth: String,
        @Query("page") page: Int,
        @Query("per_page") perPage: Int
    ): List<ActivityDto>

    @GET("activities/{id}/streams")
    suspend fun getStreams(
        @Header("Authorization") auth: String,
        @Path("id") id: Long,
        @Query("keys") keys: String,
        @Query("key_by_type") keyByType: Boolean
    ): StreamSetDto

    @PUT("activities/{id}")
    suspend fun updateActivity(
        @Header("Authorization") auth: String,
        @Path("id") id: Long,
        @Body update: ActivityUpdateDto
    ): ActivityDto
}

interface StravaAuthApi {
    @FormUrlEncoded
    @POST("oauth/token")
    suspend fun exchangeCode(
        @Field("client_id") clientId: String,
        @Field("client_secret") clientSecret: String,
        @Field("code") code: String,
        @Field("grant_type") grantType: String = "authorization_code"
    ): TokenDto

    @FormUrlEncoded
    @POST("oauth/token")
    suspend fun refresh(
        @Field("client_id") clientId: String,
        @Field("client_secret") clientSecret: String,
        @Field("refresh_token") refreshToken: String,
        @Field("grant_type") grantType: String = "refresh_token"
    ): TokenDto

    @FormUrlEncoded
    @POST("oauth/revoke")
    suspend fun revoke(
        @Header("Authorization") basicAuth: String,
        @Field("token") token: String
    ): ResponseBody
}
