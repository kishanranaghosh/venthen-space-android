package dev.venthen.space.ui.trash

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.venthen.space.ui.components.ConfirmPermanentDeleteDialog
import dev.venthen.space.ui.components.EmptyStateView
import dev.venthen.space.ui.components.ErrorStateView
import dev.venthen.space.ui.components.LoadingStateView
import dev.venthen.space.ui.components.SpaceItemRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    viewModel: TrashViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trash") },
                actions = {
                    if (state.items.isNotEmpty()) {
                        IconButton(onClick = { viewModel.promptEmptyTrash(true) }) {
                            Icon(
                                imageVector = Icons.Filled.DeleteForever,
                                contentDescription = "Empty trash",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.isInitialLoading && state.items.isEmpty() -> {
                    LoadingStateView("Scanning folders for trashed items…")
                }
                state.errorMessage != null && state.items.isEmpty() -> {
                    ErrorStateView(
                        message = state.errorMessage.orEmpty(),
                        onRetry = viewModel::refresh
                    )
                }
                state.items.isEmpty() -> {
                    EmptyStateView(
                        title = "Trash is empty",
                        subtitle = "Items you move to Trash appear here.",
                        actionLabel = "Refresh",
                        onAction = viewModel::refresh
                    )
                }
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(state.items, key = { it.id }) { item ->
                            SpaceItemRow(
                                item = item,
                                onClick = { viewModel.restoreItem(item) },
                                onRestore = { viewModel.restoreItem(item) },
                                onDeletePermanently = { viewModel.promptDeletePermanently(item) }
                            )
                            HorizontalDivider(thickness = 0.5.dp)
                        }
                    }
                }
            }
        }
    }

    state.itemToDeletePermanently?.let { item ->
        ConfirmPermanentDeleteDialog(
            item = item,
            onDismiss = { viewModel.promptDeletePermanently(null) },
            onConfirm = { viewModel.confirmDeletePermanently(item) }
        )
    }

    if (state.showEmptyTrashConfirmation) {
        AlertDialog(
            onDismissRequest = { viewModel.promptEmptyTrash(false) },
            title = { Text("Empty Trash?") },
            text = {
                Text(
                    "All trashed files and folders (including any nested items inside trashed folders) will be permanently deleted. This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmEmptyTrash,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Empty Trash")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.promptEmptyTrash(false) }) {
                    Text("Cancel")
                }
            }
        )
    }
}
