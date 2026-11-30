package com.github.deadknight.aaproxycompanion.service

import com.github.deadknight.aaproxycompanion.service.apis.models.AppVersionInfo
import retrofit2.Response
import retrofit2.http.GET

interface VemApi {
    @GET("app_version.php")
    suspend fun getAppVersion(): Response<AppVersionInfo>
}