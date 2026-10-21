package com.cpsc411a.shelflife.ui.pantry

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cpsc411a.shelflife.data.Category
import com.cpsc411a.shelflife.data.StorageLocation
import com.cpsc411a.shelflife.data.expiryLabel
import com.cpsc411a.shelflife.ui.AppViewModelProvider
import com.cpsc411a.shelflife.ui.common.EmptyState
import com.cpsc411a.shelflife.ui.common.LoadingState
import com.cpsc411a.shelflife.ui.common.StatusBadge
import com.cpsc411a.shelflife.ui.theme.StatusColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantryScreen(
    onItemClick: (Long) -> Unit,
    onAddClick: () -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: PantryViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ShelfLife", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Default.Add, contentDescription = "Add item")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        when (val state = uiState) {
            PantryUiState.Loading -> LoadingState(Modifier.padding(padding))
            is PantryUiState.Content -> PantryContent(
                state = state,
                contentPadding = padding,
                onFilterChange = viewModel::setFilter,
                onItemClick = onItemClick,
                onDelete = { row ->
                    viewModel.delete(row.item)
                    scope.launch {
                        val result = snackbarHostState.showSnackbar(
                            message = "Removed ${row.item.name}",
                            actionLabel = "Undo"
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.restore(row.item)
                    }
                }
            )
        }
    }
}

@Composable
private fun PantryContent(
    state: PantryUiState.Content,
    contentPadding: PaddingValues,
    onFilterChange: (PantryFilter) -> Unit,
    onItemClick: (Long) -> Unit,
    onDelete: (PantryRow) -> Unit
) {
    Column(modifier = Modifier.padding(contentPadding)) {
        SummaryRow(state)
        FilterRow(selected = state.filter, onFilterChange = onFilterChange)
        when {
            state.isEmptyPantry -> EmptyState(
                title = "Your pantry is empty",
                message = "Tap + to add the first item you want to keep an eye on."
            )
            state.isEmptyFilter -> EmptyState(
                title = "Nothing here",
                message = "No items match the \"${state.filter.label}\" filter.",
                emoji = "✨"
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.rows, key = { it.item.id }) { row ->
                    DismissibleRow(row = row, onDelete = onDelete) {
                        PantryItemCard(row = row, onClick = { onItemClick(row.item.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(state: PantryUiState.Content) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatCard("Items", state.totalCount.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        StatCard("Soon", state.expiringSoonCount.toString(), StatusColors.expiringSoon, Modifier.weight(1f))
        StatCard("Expired", state.expiredCount.toString(), StatusColors.expired, Modifier.weight(1f))
    }
}

@Composable
private fun StatCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.12f))
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = accent, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FilterRow(selected: PantryFilter, onFilterChange: (PantryFilter) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PantryFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onFilterChange(filter) },
                label = { Text(filter.label) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DismissibleRow(
    row: PantryRow,
    onDelete: (PantryRow) -> Unit,
    content: @Composable () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onDelete(row)
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Card(
                modifier = Modifier.fillMaxSize(),
                colors = CardDefaults.cardColors(containerColor = StatusColors.expired.copy(alpha = 0.25f))
            ) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) { Text("Remove", color = StatusColors.expired, fontWeight = FontWeight.SemiBold) }
            }
        }
    ) { content() }
}

@Composable
fun PantryItemCard(row: PantryRow, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val category = Category.fromName(row.item.category)
    val location = StorageLocation.fromName(row.item.location)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(category.emoji, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    row.item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "${row.item.quantity} · ${category.label} · ${location.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                StatusBadge(status = row.status, text = expiryLabel(row.daysLeft))
            }
        }
    }
}
