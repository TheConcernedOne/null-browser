package app.zen.browser.ui.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.ComponentActivity.finish
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberAsyncImagePainter
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.AndroidEntryPoint
import androidx.compose.material.icons.Icons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ExtensionStoreActivity : ComponentActivity() {

    private val viewModel: ExtensionStoreViewModel by hiltViewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContent {
            MaterialTheme {
                ExtensionStoreScreen(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun ExtensionStoreScreen(viewModel: ExtensionStoreViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {
        androidx.compose.material3.Scaffold(
            topBar = {
                androidx.compose.material3.TopAppBar(
                    title = { androidx.compose.material3.Text(text = "Extension Store") },
                    navigationIcon = {
                        androidx.compose.material3.IconButton(onClick = { finish() }) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    actions = {
                        androidx.compose.material3.IconButton(onClick = { viewModel.onSearchClick() }) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.Search,
                                contentDescription = "Search"
                            )
                        }
                    },
                    colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            }
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                // Search bar
                androidx.compose.material3.SearchBar(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    text = state.searchQuery,
                    onTextChange = { viewModel.onSearchQueryChange(it) },
                    onSearchClick = { viewModel.onSearch() },
                    placeholder = "Search extensions...",
                    leadingIcon = {
                        androidx.compose.material3.Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.Search,
                            contentDescription = null
                        )
                    }
                )

                // Category chips
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                ) {
                    ExtensionCategory.values().forEach { category ->
                        androidx.compose.material3.FilterChip(
                            selected = state.selectedCategory == category,
                            onClick = { viewModel.onCategorySelected(category) },
                            label = { androidx.compose.material3.Text(text = category.displayName) }
                        )
                    }
                }

                // Extensions list
                when {
                    state.isLoading -> {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier
                                .fillMaxSize()
                                .wrapContentSize(Alignment.Center)
                        )
                    }
                    state.error != null -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                androidx.compose.material3.Text(
                                    text = "Error: ${state.error}",
                                    style = androidx.compose.material3.Typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.error
                                )
                                androidx.compose.material3.Button(
                                    onClick = { viewModel.retry() },
                                    modifier = Modifier.padding(top = 16.dp)
                                ) {
                                    androidx.compose.material3.Text("Retry")
                                }
                            }
                        }
                    }
                    state.extensions.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.material3.Text(
                                text = "No extensions found",
                                style = androidx.compose.material3.Typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.extensions) { extension ->
                                ExtensionListItem(
                                    extension = extension,
                                    onClick = { viewModel.onExtensionClick(extension) },
                                    onInstallClick = { viewModel.onInstallClick(extension) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExtensionListItem(
    extension: ExtensionSummary,
    onClick: () -> Unit,
    onInstallClick: () -> Unit
) {
    val colors = androidx.compose.material3.MaterialTheme.colorScheme

    androidx.compose.material3.Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick),
        containerColor = colors.surfaceContainer,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            // Extension icon
            extension.icon_url?.let { url ->
                androidx.compose.foundation.Image(
                    painter = androidx.compose.foundation.rememberAsyncImagePainter(url),
                    contentDescription = extension.name,
                    modifier = Modifier.size(48.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                )
            } ?: androidx.compose.foundation.layout.Box(
                modifier = Modifier.size(48.dp)
                    .background(colors.surfaceContainerHighest)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
            )

            // Extension info
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.weight(1f)
            ) {
                androidx.compose.material3.Text(
                    text = extension.name,
                    style = androidx.compose.material3.Typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.TextOverflow.Ellipsis
                )
                extension.summary?.let { summary ->
                    androidx.compose.material3.Text(
                        text = summary,
                        style = androidx.compose.material3.Typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                ) {
                    if (extension.ratings != null) {
                        androidx.compose.foundation.layout.Row(
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.Star,
                                contentDescription = "Rating",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            androidx.compose.material3.Text(
                                text = "%.1f".format(extension.ratings!!.average),
                                style = androidx.compose.material3.Typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        )
                    }
                    extension.current_version?.let { version ->
                        androidx.compose.material3.Text(
                            text = "v${version.version}",
                            style = androidx.compose.material3.Typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            // Install button
            androidx.compose.material3.Button(
                onClick = onInstallClick,
                modifier = Modifier.height(40.dp)
            ) {
                androidx.compose.material3.Text("Install")
            }
        }
    }
}

enum class ExtensionCategory(val displayName: String) {
    ALL("All"),
    PRIVACY("Privacy & Security"),
    PRODUCTIVITY("Productivity"),
    APPEARANCE("Appearance"),
    DEVELOPER("Developer Tools"),
    SHOPPING("Shopping"),
    SOCIAL("Social & Communication")
}
