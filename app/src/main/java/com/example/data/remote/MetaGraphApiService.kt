package com.example.data.remote

import android.net.Uri
import com.example.BuildConfig
import com.example.data.model.InstagramInsightsSnapshot
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class MetaProfileResponse(
    val id: String = "",
    val username: String = "",
    @Json(name = "account_type") val accountType: String = "CREATOR",
    @Json(name = "media_count") val mediaCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class MetaMediaItem(
    val id: String = "",
    val caption: String? = null,
    @Json(name = "media_type") val mediaType: String? = null,
    @Json(name = "like_count") val likeCount: Int? = null,
    @Json(name = "comments_count") val commentsCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class MetaMediaListResponse(
    val data: List<MetaMediaItem> = emptyList()
)

interface MetaGraphApiService {
    @GET("me")
    suspend fun getProfile(
        @Query("fields") fields: String = "id,username,account_type,media_count",
        @Query("access_token") accessToken: String
    ): MetaProfileResponse

    @GET("me/media")
    suspend fun getRecentMedia(
        @Query("fields") fields: String = "id,caption,media_type,like_count,comments_count",
        @Query("limit") limit: Int = 5,
        @Query("access_token") accessToken: String
    ): MetaMediaListResponse
}

object MetaIntegrationClient {
    private const val BASE_URL = "https://graph.instagram.com/v21.0/"

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    val api: MetaGraphApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(MetaGraphApiService::class.java)
    }

    fun isMetaAppConfigured(): Boolean =
        BuildConfig.META_APP_ID.isNotBlank() && !BuildConfig.META_APP_ID.startsWith("YOUR_")

    fun buildOfficialOAuthUri(stateNonce: String): Uri? {
        if (!isMetaAppConfigured()) return null
        val appId = BuildConfig.META_APP_ID
        val redirectUri = BuildConfig.META_REDIRECT_URI.ifBlank { "followx://oauth/instagram" }
        return Uri.Builder()
            .scheme("https")
            .authority("www.instagram.com")
            .appendPath("oauth")
            .appendPath("authorize")
            .appendQueryParameter("client_id", appId)
            .appendQueryParameter("redirect_uri", redirectUri)
            .appendQueryParameter("scope", "instagram_business_basic,instagram_business_manage_insights")
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("state", stateNonce)
            .build()
    }

    suspend fun fetchLiveCreatorInsights(accessToken: String): Result<InstagramInsightsSnapshot> {
        return try {
            val profile = api.getProfile(accessToken = accessToken)
            val media = api.getRecentMedia(accessToken = accessToken)
            val totalInteractions = media.data.sumOf { (it.likeCount ?: 0) + (it.commentsCount ?: 0) }
            val avgEngagement = if (media.data.isNotEmpty()) {
                String.format("%.1f%%", (totalInteractions.toFloat() / media.data.size.coerceAtLeast(1)).coerceAtMost(25f))
            } else "N/A"
            Result.success(
                InstagramInsightsSnapshot(
                    handle = "@${profile.username}",
                    accountType = profile.accountType,
                    followersLabel = "Authorized via Meta API",
                    reach7d = "${media.data.size} recent posts",
                    engagementRate = avgEngagement,
                    mediaCount = profile.mediaCount,
                    isDemoData = false,
                    recentCaptions = media.data.mapNotNull { it.caption?.take(80) }
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sampleDemoSnapshot(handle: String?): InstagramInsightsSnapshot {
        val cleanHandle = handle?.takeIf { it.isNotBlank() }?.let { if (it.startsWith("@")) it else "@$it" }
            ?: "@creator_preview"
        return InstagramInsightsSnapshot(
            handle = cleanHandle,
            accountType = "CREATOR (DEMO PREVIEW)",
            followersLabel = "12.4K (Demo)",
            reach7d = "48.2K (Demo)",
            engagementRate = "4.8% (Demo)",
            mediaCount = 142,
            isDemoData = true,
            recentCaptions = listOf(
                "[Demo] 3 Hook Formulas That Doubled Save Rates This Week",
                "[Demo] Behind the Scenes: Weekly Reel Planning Workflow",
                "[Demo] Creator Bio Audit: Turning Profile Visits into Community"
            )
        )
    }
}
