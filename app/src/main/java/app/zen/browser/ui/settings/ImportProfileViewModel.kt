package app.zen.browser.ui.settings

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.zen.browser.service.DesktopImportService
import app.zen.browser.service.ProfilePreview
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ImportProfileViewModel @Inject constructor(
    application: Application,
    private val desktopImportService: DesktopImportService
) : AndroidViewModel(application) {

    data class UiState(
        val selectedFileName: String? = null,
        val isLoading: Boolean = false,
        val preview: ProfilePreview? = null,
        val error: String? = null
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState = _uiState.asStateFlow()
    private var selectedFileUri: Uri? = null

    fun onFileSelected(uri: Uri) {
        selectedFileUri = uri
        _uiState.value = UiState(selectedFileName = getFileName(uri))
    }

    fun previewProfile() {
        val uri = selectedFileUri ?: return
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, preview = null, error = null) }

        viewModelScope.launch {
            desktopImportService.previewProfile(uri).fold(
                onSuccess = { preview ->
                    _uiState.update { it.copy(isLoading = false, preview = preview) }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(isLoading = false, error = "Could not read this Zen Desktop profile JSON.")
                    }
                }
            )
        }
    }

    private fun getFileName(uri: Uri): String = runCatching {
        val resolver = getApplication<Application>().contentResolver
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: "profile.json"
}
