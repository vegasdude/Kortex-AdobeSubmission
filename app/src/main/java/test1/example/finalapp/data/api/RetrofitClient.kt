package test1.example.finalapp.data.api

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

// Singleton Retrofit client for all API calls
object RetrofitClient {

    private const val BASE_URL = "https://8001-01kb7j9609z1454trrcffwxn2w.cloudspaces.litng.ai/"

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(120, TimeUnit.SECONDS)  // 2 mins to establish connection
        .readTimeout(300, TimeUnit.SECONDS)     // 5 mins for API to process and respond
        .writeTimeout(120, TimeUnit.SECONDS)    // 2 mins to upload request data
        .build()

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val apiService: RetouchApiService by lazy {
        retrofit.create(RetouchApiService::class.java)
    }
}

