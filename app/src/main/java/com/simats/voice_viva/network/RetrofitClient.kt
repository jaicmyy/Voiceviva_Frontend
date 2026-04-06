package com.simats.voice_viva.network

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
object RetrofitClient {
    // FORCE LAN IP (Wi-Fi Connection) for robust physical device testing
    const val BASE_URL = "http://180.235.121.253:8034/"

    private var client: OkHttpClient? = null
    private val cookieManager = java.net.CookieManager().apply {
        setCookiePolicy(java.net.CookiePolicy.ACCEPT_ALL)
    }

    private fun getClient(context: Context): OkHttpClient {
        if (client == null) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }

            client = OkHttpClient.Builder()
                .cookieJar(okhttp3.JavaNetCookieJar(cookieManager))
                .addInterceptor(logging)
                .addInterceptor { chain ->
                    val session = SessionManager(context)
                    val original = chain.request()
                    val requestBuilder = original.newBuilder()
                    session.getRegId()?.let {
                        requestBuilder.header("X-Registration-Number", it)
                    }
                    chain.proceed(requestBuilder.build())
                }
                .connectTimeout(600, TimeUnit.SECONDS)
                .readTimeout(600, TimeUnit.SECONDS)
                .writeTimeout(600, TimeUnit.SECONDS)
                .build()
        }
        return client!!
    }

    fun getService(context: Context): ApiService {
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(getClient(context.applicationContext))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
//STUA0GWPWRF