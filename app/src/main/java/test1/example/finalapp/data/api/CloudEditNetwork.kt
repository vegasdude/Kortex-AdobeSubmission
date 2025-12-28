 package test1.example.finalapp.data.api

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object CloudEditNetwork {
    // REPLACE THIS with your actual Lightning AI Public URL
    private const val BASE_URL = "https://8080-01kba3tygbv5pz1362qdg71kw1.cloudspaces.litng.ai                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       "

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(120, TimeUnit.SECONDS) // Long timeout for SDXL generation
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val apiService: CloudEditApiService by lazy {
        retrofit.create(CloudEditApiService::class.java)
    }
}