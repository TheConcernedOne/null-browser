package app.zen.browser.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.zen.browser.service.ExtensionStoreService
import app.zen.browser.service.ExtensionSummary
import app.zen.browser.service.SearchSort
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ExtensionStoreViewModel @Inject constructor(
    private val extensionStoreService: ExtensionStoreService
) : ViewModel() {

    data class UiState(
        val searchQuery: String = "",
        val selectedCategory: ExtensionCategory = ExtensionCategory.ALL,
        val extensions: List<ExtensionSummary> = emptyList(),
        val isLoading: Boolean = false,
        val error: String? = null
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState = _uiState.asStateFlow()
    private var loadJob: Job? = null

    init {
        loadExtensions()
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onSearch() {
        loadExtensions()
    }

    fun onCategorySelected(category: ExtensionCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
        loadExtensions()
    }

    fun retry() {
        loadExtensions()
    }

    private fun loadExtensions() {
        loadJob?.cancel()
        val state = _uiState.value
        _uiState.update { it.copy(isLoading = true, error = null) }
        loadJob = viewModelScope.launch {
            val category = state.selectedCategory.takeUnless { it == ExtensionCategory.ALL }
                ?.displayName?.lowercase()
            val result = if (state.searchQuery.isNotBlank()) {
                extensionStoreService.searchExtensions(state.searchQuery, 1, 20, category, SearchSort.RELEVANCE)
            } else {
                extensionStoreService.getFeaturedExtensions(1, 20)
            }
            result.fold(
                onSuccess = { response ->
                    _uiState.update { it.copy(extensions = response.results, isLoading = false) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isLoading = false, error = error.message ?: "Could not load extensions")
                    }
                }
            )
        }
    }
}
