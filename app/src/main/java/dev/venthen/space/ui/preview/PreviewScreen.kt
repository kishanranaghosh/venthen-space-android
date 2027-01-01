package dev.venthen.space.ui.preview

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.venthen.space.ui.common.Formatters
import dev.venthen.space.ui.components.ConfirmPermanentDeleteDialog
import dev.venthen.space.ui.components.ErrorStateView
import dev.venthen.space.ui.components.FolderPickerDialog
import dev.venthen.space.ui.components.LoadingStateView
import dev.venthen.space.ui.components.RenameItemDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviewScreen(
    onNavigateBack: () -> Unit,
    viewModel: PreviewViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val currentItem = state.item
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(currentItem?.mimeType ?: "*/*")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportToUri(uri)
        }
    }

    LaunchedEffect(state.shouldNavigateBack) {
        if (state.shouldNavigateBack) {
            onNavigateBack()
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentItem?.name ?: "File Details", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (currentItem != null && !currentItem.isTrash) {
                        IconButton(onClick = viewModel::toggleStar) {
                            Icon(
                                imageVector = if (currentItem.isStarred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (currentItem.isStarred) "Unstar" else "Star"
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.isLoading -> LoadingStateView("Loading file details…")
                currentItem == null && state.errorMessage != null -> {
                    ErrorStateView(
                        message = state.errorMessage.orEmpty(),
                        onRetry = viewModel::refresh
                    )
                }
                currentItem != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (state.isExporting) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }

                        if (currentItem.isImage && !currentItem.fileUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = currentItem.fileUrl,
                                contentDescription = currentItem.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(280.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Fit
                            )
                        }

                        if (!currentItem.fileUrl.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(currentItem.fileUrl))
                                        runCatching { context.startActivity(intent) }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                                    Spacer(modifier = Modifier.padding(4.dp))
                                    Text("Open")
                                }
                                OutlinedButton(
                                    onClick = { exportLauncher.launch(currentItem.name) },
                                    enabled = !state.isExporting,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null)
                                    Spacer(modifier = Modifier.padding(4.dp))
                                    Text("Save As")
                                }
                            }
                        }

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Metadata", style = MaterialTheme.typography.titleMedium)
                                MetadataRow("Name", currentItem.name)
                                MetadataRow("Type", currentItem.mimeType)
                                MetadataRow("Size", Formatters.formatBytes(currentItem.size))
                                MetadataRow("Created", Formatters.formatTimestamp(currentItem.createdAtEpochMs))
                                MetadataRow("Updated", Formatters.formatTimestamp(currentItem.updatedAtEpochMs))
                                MetadataRow("Status", if (currentItem.isTrash) "In Trash" else "Active")
                            }
                        }

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Actions", style = MaterialTheme.typography.titleMedium)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.showRename(true) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null)
                                        Spacer(modifier = Modifier.padding(2.dp))
                                        Text("Rename")
                                    }
                                    OutlinedButton(
                                        onClick = viewModel::startMove,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.DriveFileMove, contentDescription = null)
                                        Spacer(modifier = Modifier.padding(2.dp))
                                        Text("Move")
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = viewModel::toggleTrash,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            if (currentItem.isTrash) Icons.Filled.RestoreFromTrash else Icons.Filled.Delete,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.padding(2.dp))
                                        Text(if (currentItem.isTrash) "Restore" else "Move to Trash")
                                    }
                                    if (currentItem.isTrash) {
                                        OutlinedButton(
                                            onClick = { viewModel.showDeleteConfirmation(true) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Delete Forever", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showRenameDialog && currentItem != null) {
        RenameItemDialog(
            currentName = currentItem.name,
            onDismiss = { viewModel.showRename(false) },
            onConfirm = viewModel::rename
        )
    }

    if (state.showMoveDialog && currentItem != null) {
        FolderPickerDialog(
            itemToMove = currentItem,
            folders = state.availableMoveFolders,
            isLoading = state.isMoveFoldersLoading,
            onDismiss = viewModel::dismissMove,
            onSelectDestination = viewModel::moveTo
        )
    }

    if (state.showDeleteDialog && currentItem != null) {
        ConfirmPermanentDeleteDialog(
            item = currentItem,
            onDismiss = { viewModel.showDeleteConfirmation(false) },
            onConfirm = viewModel::deletePermanently
        )
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
