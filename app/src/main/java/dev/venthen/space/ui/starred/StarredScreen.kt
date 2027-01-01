package dev.venthen.space.ui.starred

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.ui.components.EmptyStateView
import dev.venthen.space.ui.components.ErrorStateView
import dev.venthen.space.ui.components.LoadingStateView
import dev.venthen.space.ui.components.RenameItemDialog
import dev.venthen.space.ui.components.SpaceItemRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredScreen(
    onOpenFilePreview: (SpaceItem) -> Unit,
    viewModel: StarredViewModel = hiltViewModel()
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
            TopAppBar(title = { Text("Starred") })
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
                    LoadingStateView("Scanning folders for starred items…")
                }
                state.errorMessage != null && state.items.isEmpty() -> {
                    ErrorStateView(
                        message = state.errorMessage.orEmpty(),
                        onRetry = viewModel::refresh
                    )
                }
                state.items.isEmpty() -> {
                    EmptyStateView(
                        title = "No starred items",
                        subtitle = "Star files or folders to find them quickly here.",
                        actionLabel = "Refresh",
                        onAction = viewModel::refresh
                    )
                }
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(state.items, key = { it.id }) { item ->
                            SpaceItemRow(
                                item = item,
                                onClick = {
                                    if (!item.isFolder) {
                                        onOpenFilePreview(item)
                                    }
                                },
                                onToggleStar = { viewModel.toggleStar(item) },
                                onRename = { viewModel.startRename(item) },
                                onTrash = { viewModel.moveToTrash(item) }
                            )
                            HorizontalDivider(thickness = 0.5.dp)
                        }
                    }
                }
            }
        }
    }

    state.itemToRename?.let { item ->
        RenameItemDialog(
            currentName = item.name,
            onDismiss = { viewModel.startRename(null) },
            onConfirm = { newName -> viewModel.renameItem(item.id, newName) }
        )
    }
}
