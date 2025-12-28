package test1.example.finalapp.data.api

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*
import test1.example.finalapp.data.model.RetouchApiResponse

// Retrofit API interface for the AI retouch feature
// API returns exact slider values (not processed images) so we can apply them locally
interface RetouchApiService {

    // Send source + reference image, get back matching adjustment values
    // POST /retouch
    @Multipart
    @POST("retouch")
    suspend fun retouchWithReference(
        @Part source_image: MultipartBody.Part,
        @Part reference_image: MultipartBody.Part
    ): Response<RetouchApiResponse>

    // Send source image + text instructions, get back adjustment values
    // POST /retouch/instruction
    @Multipart
    @POST("retouch/instruction")
    suspend fun retouchWithInstruction(
        @Part source_image: MultipartBody.Part,
        @Part prompt: MultipartBody.Part
    ): Response<RetouchApiResponse>
}

