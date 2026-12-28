package com.github.deadknight.aaproxycompanion.service.apis

import com.github.deadknight.aaproxycompanion.displayinjection.DisplayInjectionResponse
import com.github.deadknight.aaproxycompanion.displayinjection.DisplayInjectionSettingsUpdate
import com.github.deadknight.aaproxycompanion.displayinjection.InjectDisplayProfile
import com.github.deadknight.aaproxycompanion.service.apis.models.BatteryData
import com.github.deadknight.aaproxycompanion.service.apis.models.BtDevicesResponse
import com.github.deadknight.aaproxycompanion.service.apis.models.HdmiSettings
import com.github.deadknight.aaproxycompanion.service.apis.models.BtRemoveDeviceResponse
import com.github.deadknight.aaproxycompanion.service.apis.models.C
import com.github.deadknight.aaproxycompanion.service.apis.models.ConfigJson
import com.github.deadknight.aaproxycompanion.service.apis.models.ConfigEntryUpdate
import com.github.deadknight.aaproxycompanion.service.apis.models.CrashClearResponseDto
import com.github.deadknight.aaproxycompanion.service.apis.models.CrashDeleteResponseDto
import com.github.deadknight.aaproxycompanion.service.apis.models.CrashListResponseDto
import com.github.deadknight.aaproxycompanion.service.apis.models.MediaTapsResponse
import com.github.deadknight.aaproxycompanion.service.apis.models.OverlayStateDto
import com.github.deadknight.aaproxycompanion.service.apis.models.OverlayDisplayDto
import com.github.deadknight.aaproxycompanion.service.apis.models.OverlayUpdateDto
import com.github.deadknight.aaproxycompanion.service.apis.models.OpenMediaTapResponse
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiCurrentDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiProfilesFileDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiProfilesResponseDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiVehicleProfileDto
import com.github.deadknight.aaproxycompanion.service.apis.models.ServiceDiscoveryResponseDto
import com.github.deadknight.aaproxycompanion.service.apis.models.Version
import com.github.deadknight.aaproxycompanion.service.apis.models.WasmHookInfoDto
import com.github.deadknight.aaproxycompanion.service.apis.models.WasmHookUploadDto
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface WebApi {
    @GET("app-services/registrations")
    suspend fun wasmUiRegistrations(): Response<ResponseBody>

    @POST("app-services/frame")
    suspend fun wasmUiFrame(@Body frame: RequestBody): Response<ResponseBody>

    @GET("logs")
    suspend fun getLiveLogs(@Query("after") after: Long?, @Query("run_id") runId: String?, @Query("limit") limit: Int = 16): Response<ResponseBody>

    @GET("wasm-hooks-runtime")
    suspend fun getWasmRuntime(): Response<ResponseBody>

    @GET("audio-source-test")
    suspend fun getAudioSourceStatus(): Response<ResponseBody>

    // The proxy paths are intentionally unchanged (20 Nov 2026 main merge).
    @GET("wasm-runtime-info")
    suspend fun getWasmRuntimeInfo(): Response<com.github.deadknight.aaproxycompanion.service.apis.models.WasmRuntimeInfoDto>

    @GET("wasm-hooks")
    suspend fun getWasmHooks(): Response<List<WasmHookInfoDto>>

    @PUT("wasm-hooks/{name}")
    suspend fun putWasmHook(
        @Path("name") name: String,
        @Body body: RequestBody,
    ): Response<WasmHookUploadDto>

    @DELETE("wasm-hooks/{name}")
    suspend fun deleteWasmHook(@Path("name") name: String): Response<Unit>

    @GET("overlay")
    suspend fun getOverlay(): Response<OverlayStateDto>

    @PUT("overlay")
    suspend fun putOverlay(@Body update: OverlayUpdateDto): Response<OverlayStateDto>

    /** Multi-display support: `main` remains compatible with the original /overlay. */
    @GET("overlay/displays")
    suspend fun getOverlayDisplays(): Response<List<OverlayDisplayDto>>

    @GET("overlay")
    suspend fun getOverlayForDisplay(@Query("display") display: String): Response<OverlayStateDto>

    @PUT("overlay")
    suspend fun putOverlayForDisplay(
        @Query("display") display: String,
        @Body update: OverlayUpdateDto,
    ): Response<OverlayStateDto>

    @DELETE("overlay")
    suspend fun deleteOverlayForDisplay(@Query("display") display: String): Response<OverlayStateDto>

    /** Dynamic Overlay V9/V10: authenticated sensor data, separate from the layout API. */
    @GET("overlay/data")
    suspend fun getOverlayDynamicData(@Header("Authorization") authorization: String): Response<Map<String, Any?>>

    @POST("overlay/data")
    suspend fun postOverlayDynamicData(
        @Header("Authorization") authorization: String,
        @Body update: Map<String, Any?>,
    ): Response<Map<String, Any?>>

    @GET("config")
    suspend fun getConfig(): Response<Map<*, *>>

    @GET("config-data")
    suspend fun getConfigData(): Response<ConfigJson>

    @GET("config-data-tree")
    suspend fun getConfigDataTree(): Response<ConfigJson>

    @Headers("Content-Type: application/json")
    @POST("config")
    suspend fun postConfig(@Body config: String): Response<Unit>

    @Headers("Content-Type: application/json")
    @POST("config-entry")
    suspend fun updateConfigEntry(@Body config: ConfigEntryUpdate): Response<Unit>

    @POST("reboot")
    suspend fun reboot(): Response<Unit>

    @POST("restart")
    suspend fun restart(): Response<Unit>

    @POST("upload-hex-model")
    suspend fun sendVemModel(@Body vem: String): Response<Unit>

    @GET("certs-info")
    suspend fun getC(): Response<C>

    @Headers("Content-Type: application/gzip")
    @POST("upload-certs")
    suspend fun postC(@Body body: RequestBody): Response<Unit>

    @POST("set-time")
    suspend fun setTime(@Body time: String): Response<Unit>

    @Streaming
    @GET("userdata-backup")
    suspend fun userdataBackup(): Response<ResponseBody>

    @Headers("Content-Type: application/gzip")
    @GET("userdata-restore")
    suspend fun userdataRestore(@Body body: RequestBody): Response<Unit>

    @Streaming
    @GET("download")
    suspend fun downloadMessages(): Response<ResponseBody>

    @GET("battery-status")
    suspend fun getLastBatteryData(): Response<BatteryData?>

    @GET("battery-status")
    suspend fun getBatteryRuntimeStatus(
        @Query("includeRuntime") includeRuntime: String = "1",
    ): Response<com.github.deadknight.aaproxycompanion.service.apis.models.BatteryRuntimeStatus>

    @GET("hdmi")
    suspend fun getHdmiSettings(): Response<HdmiSettings?>

    @PUT("hdmi")
    suspend fun putHdmiSettings(@Body settings: HdmiSettings): Response<HdmiSettings?>

    @POST("battery")
    suspend fun postBatteryData(@Body data: RequestBody): Response<Unit>

    @GET("bt/devices")
    suspend fun getDevices(): Response<BtDevicesResponse>

    @GET("bt/devices/paired")
    suspend fun getPairedDevices(): Response<BtDevicesResponse>

    @DELETE("bt/devices/{id}")
    suspend fun removeDevice(
        @Path("id", encoded = true) mac: String
    ): Response<BtRemoveDeviceResponse>

    @GET("version")
    suspend fun getVersion(): Response<Version>

    @GET("service-discovery-response")
    suspend fun getSDR(): Response<ServiceDiscoveryResponseDto>

    @GET("sdr-ui/profiles")
    suspend fun getSDRUiProfiles(): Response<SdrUiProfilesResponseDto>

    @GET("sdr-ui/current")
    suspend fun getSDRUiCurrent(): Response<SdrUiCurrentDto>

    @GET("sdr-ui/profiles/{vehicleId}")
    suspend fun getSDRUiProfile(
        @Path("vehicleId") vehicleId: String,
    ): Response<SdrUiVehicleProfileDto>

    @PUT("sdr-ui/profiles/{vehicleId}")
    suspend fun putSDRUiProfile(
        @Path("vehicleId") vehicleId: String,
        @Body profile: SdrUiVehicleProfileDto,
    ): Response<SdrUiVehicleProfileDto>

    @DELETE("sdr-ui/profiles/{vehicleId}")
    suspend fun deleteSDRUiProfile(
        @Path("vehicleId") vehicleId: String,
    ): Response<Unit>

    @GET("crashes")
    suspend fun getCrashes(): Response<CrashListResponseDto>

    @GET("crashes/{filename}")
    suspend fun readCrash(
        @Path(value = "filename", encoded = true) filename: String,
    ): Response<String>

    @DELETE("crashes/{filename}")
    suspend fun deleteCrash(
        @Path(value = "filename", encoded = true) filename: String,
    ): Response<CrashDeleteResponseDto>

    @DELETE("crashes")
    suspend fun deleteAllCrashes(): Response<CrashClearResponseDto>

    @GET("display-injection")
    suspend fun getDisplayInjection(): Response<DisplayInjectionResponse>

    @PUT("display-injection")
    suspend fun updateDisplayInjectionSettings(
        @Body body: DisplayInjectionSettingsUpdate,
    ): Response<DisplayInjectionResponse>

    @POST("display-injection/displays")
    suspend fun addDisplay(
        @Body body: InjectDisplayProfile,
    ): Response<DisplayInjectionResponse>

    @PUT("display-injection/displays/{id}")
    suspend fun updateDisplay(
        @Path("id") id: String,
        @Body body: InjectDisplayProfile,
    ): Response<DisplayInjectionResponse>

    @DELETE("display-injection/displays/{id}")
    suspend fun deleteDisplay(
        @Path("id") id: String,
    ): Response<DisplayInjectionResponse>

    @GET("media-taps")
    suspend fun getMediaTaps(): Response<MediaTapsResponse>

    @POST("media-taps/{endpointId}/open")
    suspend fun openMediaTap(
        @Path(value = "endpointId", encoded = true) endpointId: String
    ): Response<OpenMediaTapResponse>
}