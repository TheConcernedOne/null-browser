package app.zen.browser.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider

class ZenFileProvider : FileProvider() {
    // Standard FileProvider implementation handles file sharing
    // Configuration is in res/xml/file_paths.xml
}