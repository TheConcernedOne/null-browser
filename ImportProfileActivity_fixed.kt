package app.zen.browser.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.ComponentActivity.finish
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ImportProfileActivity : ComponentActivity() {

    private val viewModel: ImportProfileViewModel by hiltViewModel()

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onFileSelected(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContent {
            MaterialTheme {
                ImportProfileScreen(
                    viewModel = viewModel,
                    onPickFile = { pickFile.launch(arrayOf("application/json")) }
                )
            }
        }
    }
}

@Composable
fun ImportProfileScreen(
    viewModel: ImportProfileViewModel,
    onPickFile: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {
        androidx.compose.material3.Scaffold(
            topBar = {
                androidx.compose.material3.TopAppBar(
                    title = { androidx.compose.material3.Text(text = "Import from Desktop") },
                    navigationIcon = {
                        androidx.compose.material3.IconButton(onClick = { finish() }) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp)
            ) {
                // Icon
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.ImportExport,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.primary
                )

                // Title
                androidx.compose.material3.Text(
                    text = "Import Zen Desktop Profile",
                    style = androidx.compose.material3.Typography.headlineSmall,
                    textAlign = androidx.compose.ui.text.TextAlign.Center
                )

                // Description
                androidx.compose.material3.Text(
                    text = "Export your profile from Zen Desktop (Settings → Advanced → Export Profile) and select the JSON file to import bookmarks, history, passwords, settings, and extensions.",
                    style = androidx.compose.material3.Typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.TextAlign.Center
                )

                // Pick file button
                Button(
                    onClick = onPickFile,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isImporting
                ) {
                    if (state.isImporting) {
                        androidx.compose.material3.Text("Importing...")
                    } else {
                        androidx.compose.material3.Text("Select Profile JSON File")
                    }
                }

                // Selected file info
                state.selectedFileName?.let { fileName ->
                    androidx.compose.material3.Text(
                        text = "Selected: $fileName",
                        style = androidx.compose.material3.Typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Import button
                state.selectedFileName?.let {
                    Button(
                        onClick = { viewModel.startImport() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isImporting,
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        if (state.isImporting) {
                            androidx.compose.material3.Text("Importing...")
                        } else {
                            androidx.compose.material3.Text("Start Import")
                        }
                    }
                }

                // Progress
                state.progress?.let { progress ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = progress.fraction,
                            modifier = Modifier.fillMaxWidth()
                        )
                        androidx.compose.material3.Text(
                            text = "${progress.current}/${progress.total} - ${progress.message}",
                            style = androidx.compose.material3.Typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }

                // Result
                state.result?.let { result ->
                    ImportResultCard(result = result)
                }

                // Error
                state.error?.let { error ->
                    androidx.compose.material3.Text(
                        text = "Error: $error",
                        style = androidx.compose.material3.Typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = androidx.compose.ui.text.TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun ImportResultCard(result: ImportProfileViewModel.ImportResult) {
    val colors = androidx.compose.material3.MaterialTheme.colorScheme

    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.surfaceContainer,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(16.dp)
        ) {
            androidx.compose.material3.Text(
                text = "Import Complete",
                style = androidx.compose.material3.Typography.titleMedium,
                color = colors.primary
            )

            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
            ) {
                ResultStat(label = "Bookmarks", value = result.bookmarks.toString(), icon = androidx.compose.material.icons.Icons.Default.Bookmark)
                ResultStat(label = "History", value = result.history.toString(), icon = androidx.compose.material.icons.Icons.Default.History)
                ResultStat(label = "Passwords", value = result.passwords.toString(), icon = androidx.compose.material.icons.Icons.Default.Lock)
                ResultStat(label = "Extensions", value = result.extensions.toString(), icon = androidx.compose.material.icons.Icons.Default.Extension)
            }

            if (result.settings) {
                androidx.compose.material3.Text(
                    text = "Settings imported successfully",
                    style = androidx.compose.material3.Typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp).fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun ResultStat(label: String, value: String, icon: androidx.compose.material.icons.Icons) {
    val colors = androidx.compose.material3.MaterialTheme.colorScheme

    androidx.compose.foundation.layout.Column(
        modifier = Modifier.weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        androidx.compose.material3.Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(24.dp)
        )
        androidx.compose.material3.Text(
            text = value,
            style = androidx.compose.material3.Typography.titleMedium,
            color = colors.onSurface
        )
        androidx.compose.material3.Text(
            text = label,
            style = androidx.compose.material3.Typography.labelSmall,
            color = colors.onSurfaceVariant
        )
    }
}
