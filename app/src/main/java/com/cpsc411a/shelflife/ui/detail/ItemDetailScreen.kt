package com.cpsc411a.shelflife.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.cpsc411a.shelflife.ui.common.color
import com.cpsc411a.shelflife.ui.common.label
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: ItemDetailViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Item details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val content = uiState as? DetailUiState.Content
                    if (content != null) {
                        IconButton(onClick = { onEdit(content.item.id) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit")
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                        }
                    }
                }
            )
        }
    ) { padding ->
        when (val state = uiState) {
            DetailUiState.Loading -> LoadingState(Modifier.padding(padding))
            DetailUiState.NotFound -> EmptyState(
                title = "Item not found",
                message = "It may have been removed.",
                emoji = "🤷",
                modifier = Modifier.padding(padding)
            )
            is DetailUiState.Content -> DetailContent(
                state = state,
                modifier = Modifier.padding(padding),
                onUseOne = viewModel::useOne,
                onAddOne = viewModel::addOne
            )
        }
    }

    if (showDeleteDialog) {
        val name = (uiState as? DetailUiState.Content)?.item?.name ?: "this item"
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Remove $name?") },
            text = { Text("This permanently deletes it from your pantry.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.delete(onDeleted = onBack)
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DetailContent(
    state: DetailUiState.Content,
    modifier: Modifier = Modifier,
    onUseOne: () -> Unit,
    onAddOne: () -> Unit
) {
    val item = state.item
    val category = Category.fromName(item.category)
    val location = StorageLocation.fromName(item.location)
    val dateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(category.emoji, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(item.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(category.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = state.status.color().copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(status = state.status, text = state.status.label())
                Text(
                    expiryLabel(state.daysLeft),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = state.status.color()
                )
                Text(
                    "Best by " + LocalDate.ofEpochDay(item.expiresOnEpochDay).format(dateFormatter),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                DetailRow("Quantity", if (item.quantity == 0) "0 (out of stock)" else item.quantity.toString())
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                DetailRow("Stored in", location.label)
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                DetailRow("Added", LocalDate.ofEpochDay(item.addedOnEpochDay).format(dateFormatter))
                if (item.notes.isNotBlank()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    DetailRow("Notes", item.notes)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = onUseOne, enabled = item.quantity > 0, modifier = Modifier.weight(1f)) {
                Text("Used one")
            }
            OutlinedButton(onClick = onAddOne, modifier = Modifier.weight(1f)) {
                Text("Add one")
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f, fill = false).padding(start = 16.dp))
    }
}
