package app.zen.browser.service

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Service for fetching community Mods from the Zen Browser mod repository
 * (or a compatible mod marketplace API)
 */
class ModMarketplaceService @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val baseUrl = "https://api.zen-browser.app/mods" // Zen's mod API endpoint

    companion object {
        private const val TAG = "ModMarketplaceService"
    }

    /**
     * Search for mods
     */
    suspend fun searchMods(
        query: String,
        page: Int = 1,
        pageSize: Int = 20,
        category: ModCategory? = null,
        sort: ModSort = ModSort.POPULAR
    ): Result<ModSearchResponse> = withContext(Dispatchers.IO) {
        try {
            val url = StringBuilder("$baseUrl/search/")
                .append("?q=").append(query)
                .append("&page=$page")
                .append("&page_size=$pageSize")
                .append("&sort=${sort.value}")

            category?.let { url.append("&category=${it.value}") }

            val request = Request.Builder()
                .url(url.toString())
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
                    val searchResponse = Json.decodeFromString(ModSearchResponse.serializer(), body)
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
     * Get featured/popular mods
     */
    suspend fun getFeaturedMods(page: Int = 1, pageSize: Int = 20): Result<ModSearchResponse> = withContext(Dispatchers.IO) {
        try {
            val url = StringBuilder("$baseUrl/featured/")
                .append("?page=$page")
                .append("&page_size=$pageSize")

            val request = Request.Builder()
                .url(url.toString())
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
                    val searchResponse = Json.decodeFromString(ModSearchResponse.serializer(), body)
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
     * Get mod details by ID
     */
    suspend fun getModDetails(modId: String): Result<ModDetail> = withContext(Dispatchers.IO) {
        try {
            val url = "$baseUrl/mod/$modId/"

            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
                    val detail = Json.decodeFromString(ModDetail.serializer(), body)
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
     * Download a mod (CSS/JS files)
     */
    suspend fun downloadMod(modId: String, version: String): Result<ModFiles> = withContext(Dispatchers.IO) {
        try {
            val url = "$baseUrl/mod/$modId/download/$version/"

            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
                    val files = Json.decodeFromString(ModFiles.serializer(), body)
                    Result.success(files)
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
     * Get mod categories
     */
    suspend fun getCategories(): Result<ModCategoriesResponse> = withContext(Dispatchers.IO) {
        try {
            val url = "$baseUrl/categories/"

            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
                    val categories = Json.decodeFromString(ModCategoriesResponse.serializer(), body)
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

// Data classes for Mod Marketplace API

@kotlinx.serialization.Serializable
data class ModSearchResponse(
    val count: Int,
    val next: String?,
    val previous: String?,
    val results: List<ModSummary>
)

@kotlinx.serialization.Serializable
data class ModSummary(
    val id: String,
    val name: String,
    val description: String,
    val author: ModAuthor,
    val version: String,
    val thumbnail_url: String?,
    val category: ModCategory,
    val tags: List<String>,
    val downloads: Int,
    val rating: Double,
    val rating_count: Int,
    val is_featured: Boolean,
    val is_verified: Boolean,
    val created_at: String,
    val updated_at: String,
    val compatibility: ModCompatibility
)

@kotlinx.serialization.Serializable
data class ModAuthor(
    val id: String,
    val username: String,
    val avatar_url: String?,
    val is_verified: Boolean
)

@kotlinx.serialization.Serializable
data class ModDetail(
    val id: String,
    val name: String,
    val description: String,
    val author: ModAuthor,
    val version: String,
    val thumbnail_url: String?,
    val category: ModCategory,
    val tags: List<String>,
    val downloads: Int,
    val rating: Double,
    val rating_count: Int,
    val is_featured: Boolean,
    val is_verified: Boolean,
    val created_at: String,
    val updated_at: String,
    val compatibility: ModCompatibility,
    val files: List<ModFile>,
    val changelog: String?,
    val license: String?,
    val source_url: String?,
    val support_url: String?
)

@kotlinx.serialization.Serializable
data class ModFile(
    val filename: String,
    val type: ModFileType,
    val size: Int,
    val url: String,
    val hash: String
)

@kotlinx.serialization.Serializable
data class ModFiles(
    val css: String?,
    val js: String?,
    val manifest: ModManifest
)

@kotlinx.serialization.Serializable
data class ModManifest(
    val name: String,
    val version: String,
    val description: String,
    val author: String,
    val matches: List<String>, // URL patterns this mod applies to
    val inject_css: Boolean,
    val inject_js: Boolean,
    val run_at: String, // document_start, document_end, document_idle
    val permissions: List<String>
)

@kotlinx.serialization.Serializable
data class ModCompatibility(
    val min_zen_version: String,
    val max_zen_version: String?,
    val platforms: List<String> // desktop, android, etc.
)

@kotlinx.serialization.Serializable
data class ModCategoriesResponse(
    val results: List<ModCategoryInfo>
)

@kotlinx.serialization.Serializable
data class ModCategoryInfo(
    val name: String,
    val slug: String,
    val count: Int
)

enum class ModCategory(val value: String, val displayName: String) {
    THEME("theme", "Themes"),
    UI("ui", "UI Tweaks"),
    PRODUCTIVITY("productivity", "Productivity"),
    PRIVACY("privacy", "Privacy & Security"),
    ACCESSIBILITY("accessibility", "Accessibility"),
    DEVELOPER("developer", "Developer Tools"),
    FUN("fun", "Fun & Games"),
    OTHER("other", "Other")
}

enum class ModFileType(val value: String) {
    CSS("css"),
    JS("js"),
    MANIFEST("manifest")
}

enum class ModSort(val value: String) {
    POPULAR("popular"),
    NEWEST("newest"),
    UPDATED("updated"),
    RATING("rating"),
    DOWNLOADS("downloads")
}
