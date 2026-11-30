package com.github.deadknight.aaproxycompanion.service.apis

import com.github.deadknight.aaproxycompanion.service.apis.models.AppVersionInfo
import com.github.deadknight.aaproxycompanion.service.apis.models.C
import com.github.deadknight.aaproxycompanion.service.apis.models.CP
import com.github.deadknight.aaproxycompanion.service.apis.models.MakerModelVariants
import com.github.deadknight.aaproxycompanion.service.apis.models.MakerModels
import com.github.deadknight.aaproxycompanion.service.apis.models.Makers
import com.github.deadknight.aaproxycompanion.service.apis.models.ReleaseInfo
import com.github.deadknight.aaproxycompanion.service.apis.models.VariantData
import com.github.deadknight.aaproxycompanion.service.apis.models.VariantInfo
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface VemApi {
    @GET("makers.php")
    suspend fun getMakers(): Response<Makers>

    @GET("maker_models.php")
    suspend fun getModels(@Query("maker") maker: String): Response<MakerModels>

    @GET("maker_model_variants.php")
    suspend fun getVariants(@Query("maker") maker: String, @Query("model") model: String): Response<MakerModelVariants>

    @GET("variant_data.php")
    suspend fun getVariantData(@Query("variant") variant: String): Response<VariantData>

    @POST("c.php")
    suspend fun getC(@Header("h") h: String, @Body cp: CP): Response<C>

    @POST("get_proto.php")
    suspend fun getProto(@Body variandData: VariantInfo): Response<String>

    @POST("share_values.php")
    suspend fun shareValues(@Body variandData: VariantInfo): Response<Unit>

    @GET("swupdate.php")
    suspend fun getSwUpdate(): Response<List<ReleaseInfo>>

    @GET("app_version.php")
    suspend fun getAppVersion(): Response<AppVersionInfo>
}