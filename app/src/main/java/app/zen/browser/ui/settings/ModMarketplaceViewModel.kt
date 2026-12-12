package app.zen.browser.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.zen.browser.service.ModMarketplaceService
import app.zen.browser.service.ModSummary
import app.zen.browser.service.ModSort
import app.zen.browser.service.ModCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ModMarketplaceViewModel @Inject constructor(
    private val modMarketplaceService: ModMarketplaceService
) : ViewModel() {

    data class UiState(
        val searchQuery: String = "",
        val selectedCategory: ModCategory = ModCategory.THEME,
        val mods: List<ModSummary> = emptyList(),
        val isLoading: Boolean = false,
        val error: String? = null
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState = _uiState.asStateFlow()
    private var loadJob: Job? = null

    init {
        loadMods()
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onSearch() {
        loadMods()
    }

    fun onCategorySelected(category: ModCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
        loadMods()
    }

    fun retry() {
        loadMods()
    }

    private fun loadMods() {
        loadJob?.cancel()
        val state = _uiState.value
        _uiState.update { it.copy(isLoading = true, error = null) }
        loadJob = viewModelScope.launch {
            val result = if (state.searchQuery.isNotBlank()) {
                modMarketplaceService.searchMods(state.searchQuery, 1, 20, state.selectedCategory, ModSort.POPULAR)
            } else {
                modMarketplaceService.getFeaturedMods(1, 20)
            }
            result.fold(
                onSuccess = { response ->
                    _uiState.update { it.copy(mods = response.results, isLoading = false) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isLoading = false, error = error.message ?: "Could not load mods")
                    }
                }
            )
        }
    }
}
