package com.github.deadknight.aaproxycompanion.service.apis

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Streaming

interface SWUpdateApi {
    @Streaming
    @Multipart
    @POST("upload")
    suspend fun upload(@Part file: MultipartBody.Part): Response<Unit>

    @POST("restart")
    suspend fun restart(): Response<Unit>
}