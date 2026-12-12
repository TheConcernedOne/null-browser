package app.zen.browser.service

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Service for interacting with the AMO (Add-ons Mozilla.org) API
 * to browse, search, and install WebExtensions.
 */
class ExtensionStoreService @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val baseUrl = "https://addons.mozilla.org/api/v5"

    companion object {
        private const val TAG = "ExtensionStoreService"
    }

    /**
     * Search for extensions on AMO
     */
    suspend fun searchExtensions(
        query: String,
        page: Int = 1,
        pageSize: Int = 20,
        category: String? = null,
        sort: SearchSort = SearchSort.RELEVANCE
    ): Result<ExtensionSearchResponse> = withContext(Dispatchers.IO) {
        try {
            val url = StringBuilder("$baseUrl/addons/search/")
                .append("?q=").append(query)
                .append("&page=$page")
                .append("&page_size=$pageSize")
                .append("&app=android")
                .append("&type=extension")
                .append("&sort=${sort.value}")

            category?.let { url.append("&category=$it") }

            val request = Request.Builder()
                .url(url.toString())
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
                    val searchResponse = Json.decodeFromString(ExtensionSearchResponse.serializer(), body)
                    Result.success(searchResponse)
                } else {
                    Result.failure(Exception("Search failed: ${response.code} ${response.message}"))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Search error", e)
            Result.failure(e)
        }
    }

    /**
     * Get featured/recommended extensions
     */
    suspend fun getFeaturedExtensions(page: Int = 1, pageSize: Int = 20): Result<ExtensionSearchResponse> = withContext(Dispatchers.IO) {
        try {
            val url = StringBuilder("$baseUrl/addons/featured/")
                .append("?page=$page")
                .append("&page_size=$pageSize")
                .append("&app=android")
                .append("&type=extension")

            val request = Request.Builder()
                .url(url.toString())
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
                    val searchResponse = Json.decodeFromString(ExtensionSearchResponse.serializer(), body)
                    Result.success(searchResponse)
                } else {
                    Result.failure(Exception("Featured failed: ${response.code} ${response.message}"))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Featured error", e)
            Result.failure(e)
        }
    }

    /**
     * Get extension details by ID/slug
     */
    suspend fun getExtensionDetails(addonId: String): Result<ExtensionDetail> = withContext(Dispatchers.IO) {
        try {
            val url = "$baseUrl/addons/addon/$addonId/"

            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
                    val detail = Json.decodeFromString(ExtensionDetail.serializer(), body)
                    Result.success(detail)
                } else {
                    Result.failure(Exception("Detail failed: ${response.code} ${response.message}"))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Detail error", e)
            Result.failure(e)
        }
    }

    /**
     * Get available versions for an extension
     */
    suspend fun getExtensionVersions(addonId: String): Result<ExtensionVersionsResponse> = withContext(Dispatchers.IO) {
        try {
            val url = "$baseUrl/addons/addon/$addonId/versions/"

            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
                    val versions = Json.decodeFromString(ExtensionVersionsResponse.serializer(), body)
                    Result.success(versions)
                } else {
                    Result.failure(Exception("Versions failed: ${response.code} ${response.message}"))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Versions error", e)
            Result.failure(e)
        }
    }

    /**
     * Download an extension XPI file
     */
    suspend fun downloadExtension(downloadUrl: String, destinationPath: String): Result<File> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(downloadUrl)
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.byteStream() ?: return@withContext Result.failure(Exception("Empty response body"))
                    val file = File(destinationPath)
                    file.parentFile?.mkdirs()
                    file.outputStream().use { output ->
                        body.copyTo(output)
                    }
                    Result.success(file)
                } else {
                    Result.failure(Exception("Download failed: ${response.code} ${response.message}"))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Download error", e)
            Result.failure(e)
        }
    }

    /**
     * Get extension categories
     */
    suspend fun getCategories(): Result<ExtensionCategoriesResponse> = withContext(Dispatchers.IO) {
        try {
            val url = "$baseUrl/categories/"

            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
                    val categories = Json.decodeFromString(ExtensionCategoriesResponse.serializer(), body)
                    Result.success(categories)
                } else {
                    Result.failure(Exception("Categories failed: ${response.code} ${response.message}"))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Categories error", e)
            Result.failure(e)
        }
    }
}

// Data classes for AMO API responses

@kotlinx.serialization.Serializable
data class ExtensionSearchResponse(
    val count: Int,
    val next: String?,
    val previous: String?,
    val results: List<ExtensionSummary>
)

@kotlinx.serialization.Serializable
data class ExtensionSummary(
    val id: Int,
    val guid: String,
    val name: String,
    val summary: String?,
    val description: String?,
    val icon_url: String?,
    val current_version: ExtensionVersionSummary?,
    val ratings: ExtensionRatings?,
    val average_daily_users: Int,
    val weekly_downloads: Int,
    val categories: Map<String, List<String>>,
    val tags: List<String>,
    val is_experimental: Boolean,
    val is_featured: Boolean,
    val is_source_public: Boolean,
    val developer_comments: String?,
    val homepage: String?,
    val support_url: String?,
    val version: ExtensionVersionSummary?,
    val last_updated: String,
    val created: String,
    val compatibility: ExtensionCompatibility?
)

@kotlinx.serialization.Serializable
data class ExtensionVersionSummary(
    val id: Int,
    val version: String,
    val files: List<ExtensionFile>,
    val reviewed: String?,
    val compatibility: ExtensionCompatibility?
)

@kotlinx.serialization.Serializable
data class ExtensionFile(
    val id: Int,
    val platform: String,
    val size: Int,
    val hash: String,
    val url: String,
    val is_signed: Boolean,
    val is_webextension: Boolean,
    val is_restart_required: Boolean,
    val status: String
)

@kotlinx.serialization.Serializable
data class ExtensionRatings(
    val average: Double,
    val count: Int,
    val bayesian_average: Double
)

@kotlinx.serialization.Serializable
data class ExtensionCompatibility(
    val android: ExtensionCompatibilityDetail?,
    val firefox: ExtensionCompatibilityDetail?
)

@kotlinx.serialization.Serializable
data class ExtensionCompatibilityDetail(
    val min: String,
    val max: String
)

@kotlinx.serialization.Serializable
data class ExtensionDetail(
    val id: Int,
    val guid: String,
    val name: String,
    val summary: String?,
    val description: DescriptionText?,
    val icon_url: String?,
    val current_version: ExtensionVersionSummary?,
    val versions: List<ExtensionVersionSummary>,
    val ratings: ExtensionRatings?,
    val average_daily_users: Int,
    val weekly_downloads: Int,
    val categories: Map<String, List<String>>,
    val tags: List<String>,
    val is_experimental: Boolean,
    val is_featured: Boolean,
    val is_source_public: Boolean,
    val developer_comments: String?,
    val homepage: String?,
    val support_url: String?,
    val last_updated: String,
    val created: String,
    val compatibility: ExtensionCompatibility?,
    val license: ExtensionLicense?,
    val privacy_policy: ExtensionPrivacyPolicy?,
    val eula: ExtensionEula?
)

@kotlinx.serialization.Serializable
data class DescriptionText(
    val en_US: String?
)

@kotlinx.serialization.Serializable
data class ExtensionLicense(
    val name: String?,
    val url: String?
)

@kotlinx.serialization.Serializable
data class ExtensionPrivacyPolicy(
    val url: String?
)

@kotlinx.serialization.Serializable
data class ExtensionEula(
    val url: String?
)

@kotlinx.serialization.Serializable
data class ExtensionVersionsResponse(
    val count: Int,
    val next: String?,
    val previous: String?,
    val results: List<ExtensionVersionSummary>
)

@kotlinx.serialization.Serializable
data class ExtensionCategoriesResponse(
    val count: Int,
    val next: String?,
    val previous: String?,
    val results: List<ExtensionCategory>
)

@kotlinx.serialization.Serializable
data class ExtensionCategory(
    val name: String,
    val slug: String,
    val count: Int
)

enum class SearchSort(val value: String) {
    RELEVANCE("relevance"),
    USERS("users"),
    RATING("rating"),
    CREATED("created"),
    UPDATED("updated"),
    DOWNLOADS("downloads")
}
