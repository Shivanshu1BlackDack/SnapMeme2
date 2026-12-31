package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class ImgflipResponse(
    val success: Boolean = false,
    val data: ImgflipData? = null
)

@JsonClass(generateAdapter = true)
data class ImgflipData(
    val memes: List<ImgflipMeme> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ImgflipMeme(
    val id: String = "",
    val name: String = "",
    val url: String = "",
    val width: Int = 0,
    val height: Int = 0,
    @Json(name = "box_count") val boxCount: Int = 2
)

@JsonClass(generateAdapter = true)
data class MemeFeedResponse(
    val count: Int = 0,
    val memes: List<MemeFeedItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MemeFeedItem(
    val postLink: String = "",
    val subreddit: String = "",
    val title: String = "",
    val url: String = "",
    val nsfw: Boolean = false,
    val spoiler: Boolean = false,
    val author: String = "",
    val ups: Int = 0
)

interface ImgflipApi {
    @GET("get_memes")
    suspend fun getMemes(): ImgflipResponse
}

interface MemeFeedApi {
    @GET("gimme/{subreddit}/{count}")
    suspend fun getSubredditMemes(
        @Path("subreddit") subreddit: String,
        @Path("count") count: Int
    ): MemeFeedResponse
}

object MemeNetworkClient {
    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    val imgflipApi: ImgflipApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.imgflip.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(ImgflipApi::class.java)
    }

    val memeFeedApi: MemeFeedApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://meme-api.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(MemeFeedApi::class.java)
    }
}
