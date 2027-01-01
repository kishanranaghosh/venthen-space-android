package dev.venthen.space.ui.files

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.domain.model.UploadCandidate
import dev.venthen.space.domain.model.UploadConstraints
import dev.venthen.space.domain.model.UploadProgress
import dev.venthen.space.domain.model.UploadStatus
import dev.venthen.space.ui.common.Formatters
import dev.venthen.space.ui.components.CreateFolderDialog
import dev.venthen.space.ui.components.EmptyStateView
import dev.venthen.space.ui.components.ErrorStateView
import dev.venthen.space.ui.components.FolderPickerDialog
import dev.venthen.space.ui.components.LoadingStateView
import dev.venthen.space.ui.components.RenameItemDialog
import dev.venthen.space.ui.components.SpaceItemRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    onOpenFilePreview: (SpaceItem) -> Unit,
    viewModel: FilesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var searchExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = state.breadcrumbs.size > 1) {
        viewModel.navigateBack()
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val candidates = uris.map { uri -> resolveUploadCandidate(context, uri) }
            viewModel.enqueueUploads(candidates)
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.breadcrumbs.lastOrNull()?.title ?: "My Space",
                        maxLines = 1
                    )
                },
                actions = {
                    IconButton(onClick = { searchExpanded = !searchExpanded }) {
                        Icon(Icons.Filled.Search, contentDescription = "Search current folder")
                    }
                    IconButton(onClick = { viewModel.showCreateFolderDialog(true) }) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = "New folder")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    documentPickerLauncher.launch(UploadConstraints.ALLOWED_MIME_TYPES.toTypedArray())
                }
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = "Upload files")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (searchExpanded) {
                OutlinedTextField(
                    value = state.localSearchQuery,
                    onValueChange = viewModel::onSearchQueryChanged,
                    placeholder = { Text("Search current folder…") },
                    singleLine = true,
                    trailingIcon = {
                        if (state.localSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            BreadcrumbBar(
                breadcrumbs = state.breadcrumbs,
                onBreadcrumbClick = viewModel::navigateToBreadcrumb
            )

            if (state.currentFolderFileBytes > 0L) {
                Text(
                    text = "Current folder files: ${Formatters.formatBytes(state.currentFolderFileBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            if (state.uploads.isNotEmpty()) {
                UploadProgressCard(
                    uploads = state.uploads,
                    onCancel = viewModel::cancelUpload,
                    onRetry = viewModel::retryUpload,
                    onDismiss = viewModel::dismissCompletedUploads
                )
            }

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = viewModel::refreshCurrentFolder,
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    state.isInitialLoading && state.items.isEmpty() -> {
                        LoadingStateView("Loading folder…")
                    }
                    state.errorMessage != null && state.items.isEmpty() -> {
                        ErrorStateView(
                            message = state.errorMessage.orEmpty(),
                            onRetry = viewModel::refreshCurrentFolder
                        )
                    }
                    state.items.isEmpty() -> {
                        EmptyStateView(
                            title = if (state.localSearchQuery.isNotBlank()) {
                                "No matching items"
                            } else {
                                "This folder is empty"
                            },
                            subtitle = if (state.localSearchQuery.isNotBlank()) {
                                "No items in this folder match \"${state.localSearchQuery}\"."
                            } else {
                                "Upload a file or create a folder to get started."
                            },
                            actionLabel = if (state.localSearchQuery.isBlank()) "Create folder" else null,
                            onAction = if (state.localSearchQuery.isBlank()) {
                                { viewModel.showCreateFolderDialog(true) }
                            } else {
                                null
                            }
                        )
                    }
                    else -> {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(state.items, key = { it.id }) { item ->
                                SpaceItemRow(
                                    item = item,
                                    onClick = {
                                        if (item.isFolder) {
                                            viewModel.openFolder(item)
                                        } else {
                                            onOpenFilePreview(item)
                                        }
                                    },
                                    onToggleStar = { viewModel.toggleStar(item) },
                                    onRename = { viewModel.startRename(item) },
                                    onMove = { viewModel.startMove(item) },
                                    onTrash = { viewModel.moveToTrash(item) }
                                )
                                HorizontalDivider(thickness = 0.5.dp)
                            }
                            item { Spacer(modifier = Modifier.height(80.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (state.showCreateFolderDialog) {
        CreateFolderDialog(
            onDismiss = { viewModel.showCreateFolderDialog(false) },
            onConfirm = viewModel::createFolder
        )
    }

    state.itemToRename?.let { item ->
        RenameItemDialog(
            currentName = item.name,
            onDismiss = { viewModel.startRename(null) },
            onConfirm = { newName -> viewModel.renameItem(item.id, newName) }
        )
    }

    state.itemToMove?.let { item ->
        FolderPickerDialog(
            itemToMove = item,
            folders = state.availableMoveFolders,
            isLoading = state.isMoveFoldersLoading,
            onDismiss = viewModel::dismissMove,
            onSelectDestination = { targetParentId ->
                viewModel.moveItem(item.id, targetParentId)
            }
        )
    }
}

@Composable
private fun BreadcrumbBar(
    breadcrumbs: List<dev.venthen.space.domain.model.BreadcrumbItem>,
    onBreadcrumbClick: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        breadcrumbs.forEachIndexed { index, crumb ->
            val isLast = index == breadcrumbs.lastIndex
            Text(
                text = crumb.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isLast) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier
                    .clickable(enabled = !isLast) { onBreadcrumbClick(index) }
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            )
            if (!isLast) {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun UploadProgressCard(
    uploads: List<UploadProgress>,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val hasActive = uploads.any { it.status == UploadStatus.QUEUED || it.status == UploadStatus.UPLOADING }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Uploads (${uploads.size})",
                    style = MaterialTheme.typography.titleSmall
                )
                if (!hasActive) {
                    TextButton(onClick = onDismiss) {
                        Text("Dismiss")
                    }
                }
            }
            uploads.forEach { upload ->
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = upload.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1
                        )
                        when (upload.status) {
                            UploadStatus.QUEUED -> Text(
                                text = "Queued…",
                                style = MaterialTheme.typography.labelSmall
                            )
                            UploadStatus.UPLOADING -> {
                                val progress = if (upload.totalBytes > 0L) {
                                    (upload.bytesUploaded.toFloat() / upload.totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                )
                            }
                            UploadStatus.SUCCEEDED -> Text(
                                text = "Uploaded",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            UploadStatus.FAILED -> Text(
                                text = upload.errorMessage ?: "Upload failed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            UploadStatus.CANCELLED -> Text(
                                text = "Cancelled",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (upload.status == UploadStatus.QUEUED || upload.status == UploadStatus.UPLOADING) {
                        IconButton(onClick = { onCancel(upload.uriString) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel upload")
                        }
                    } else if (upload.status == UploadStatus.FAILED && !upload.errorMessage.orEmpty().contains("limit") && !upload.errorMessage.orEmpty().contains("Unsupported")) {
                        IconButton(onClick = { onRetry(upload.uriString) }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Retry upload")
                        }
                    }
                }
            }
        }
    }
}

private fun resolveUploadCandidate(context: Context, uri: Uri): UploadCandidate {
    val resolver = context.contentResolver
    var displayName = "document"
    var sizeBytes = -1L

    resolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
        null,
        null,
        null
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx != -1) {
                cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
            }
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (sizeIdx != -1 && !cursor.isNull(sizeIdx)) {
                sizeBytes = cursor.getLong(sizeIdx)
            }
        }
    }

    val mimeType = resolver.getType(uri)
    return UploadCandidate(
        uriString = uri.toString(),
        displayName = displayName,
        mimeType = mimeType,
        sizeBytes = sizeBytes
    )
}
