package test1.example.finalapp.data.api

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

interface CloudEditApiService {

    @Multipart
    @POST("/smart-fill")
    suspend fun smartFill(
        @Part image: MultipartBody.Part,
        @Part mask: MultipartBody.Part,
        @Part("prompt") prompt: RequestBody,
        @Part("vibe_strength") vibeStrength: RequestBody
    ): Response<ResponseBody>

    @Multipart
    @POST("/harmonize")
    suspend fun harmonize(
        @Part image: MultipartBody.Part,
        @Part mask: MultipartBody.Part
    ): Response<ResponseBody>
}