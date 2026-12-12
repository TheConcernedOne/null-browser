package app.zen.browser.service

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class DesktopImportService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun previewProfile(uri: Uri): Result<ProfilePreview> = withContext(Dispatchers.IO) {
        runCatching {
            val contents = context.contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }
                ?: error("Could not open the profile file")
            val profile = json.decodeFromString(DesktopProfile.serializer(), contents)
            ProfilePreview(
                bookmarks = profile.bookmarks.orEmpty().size,
                history = profile.history.orEmpty().size,
                passwords = profile.passwords.orEmpty().size,
                settings = profile.settings != null,
                extensions = profile.extensions.orEmpty().size
            )
        }
    }
}

// Data classes for Desktop Profile

@kotlinx.serialization.Serializable
data class DesktopProfile(
    val version: Int,
    val exportedAt: String,
    val bookmarks: List<DesktopBookmark>? = null,
    val history: List<DesktopHistoryEntry>? = null,
    val passwords: List<DesktopPassword>? = null,
    val settings: DesktopSettings? = null,
    val extensions: List<DesktopExtension>? = null
)

@kotlinx.serialization.Serializable
data class DesktopBookmark(
    val id: String,
    val title: String,
    val url: String,
    val parentId: String?,
    val index: Int,
    val dateAdded: Long,
    val tags: List<String>
)

@kotlinx.serialization.Serializable
data class DesktopHistoryEntry(
    val id: String,
    val url: String,
    val title: String,
    val visitCount: Int,
    val lastVisitTime: Long,
    val typedCount: Int
)

@kotlinx.serialization.Serializable
data class DesktopPassword(
    val id: String,
    val origin: String,
    val username: String,
    val passwordEncrypted: String, // Encrypted with desktop's master password
    val dateCreated: Long,
    val dateLastUsed: Long
)

@kotlinx.serialization.Serializable
data class DesktopSettings(
    val prefs: Map<String, String>,
    val workspaceSettings: Map<String, String>
)

@kotlinx.serialization.Serializable
data class DesktopExtension(
    val id: String,
    val name: String,
    val version: String,
    val isEnabled: Boolean,
    val source: String, // "amo", "local", "developer"
    val installUrl: String?
)

data class ProfilePreview(
    val bookmarks: Int,
    val history: Int,
    val passwords: Int,
    val settings: Boolean,
    val extensions: Int
)
