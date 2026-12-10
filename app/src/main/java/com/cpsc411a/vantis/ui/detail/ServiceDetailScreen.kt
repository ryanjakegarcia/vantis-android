package com.cpsc411a.vantis.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cpsc411a.vantis.data.local.ServiceEntity
import com.cpsc411a.vantis.ui.AppViewModelProvider
import com.cpsc411a.vantis.ui.common.LoadingState
import com.cpsc411a.vantis.ui.common.MessageState
import com.cpsc411a.vantis.ui.common.Pill
import com.cpsc411a.vantis.ui.common.StatusDot
import com.cpsc411a.vantis.ui.common.healthColor
import com.cpsc411a.vantis.ui.common.sinceLabel
import com.cpsc411a.vantis.ui.common.statusColor
import com.cpsc411a.vantis.ui.theme.StatusColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServiceDetailScreen(
    onBack: () -> Unit,
    viewModel: ServiceDetailViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmAction by rememberSaveable { mutableStateOf<String?>(null) }

    val extras = (uiState as? DetailUiState.Content)?.extras
    LaunchedEffect(extras?.message) {
        extras?.message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(viewModel.name, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    IconButton(onClick = { viewModel.load(); viewModel.loadLogs() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        when (val state = uiState) {
            DetailUiState.Loading -> LoadingState(Modifier.padding(padding))
            is DetailUiState.NotFound -> MessageState("Service not found", state.message, Modifier.padding(padding))
            is DetailUiState.Content -> DetailContent(
                service = state.service,
                extras = state.extras,
                modifier = Modifier.padding(padding),
                onAction = { action ->
                    // Stopping or restarting something running deserves a second tap.
                    if ((action == "stop" || action == "restart") && state.service.running) confirmAction = action
                    else viewModel.run(action)
                },
                onReloadLogs = viewModel::loadLogs
            )
        }
    }

    confirmAction?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text("${action.replaceFirstChar(Char::uppercase)} ${viewModel.name}?") },
            text = { Text("Anyone using it right now will be disconnected.") },
            confirmButton = {
                TextButton(onClick = { confirmAction = null; viewModel.run(action) }) { Text(action.replaceFirstChar(Char::uppercase)) }
            },
            dismissButton = { TextButton(onClick = { confirmAction = null }) { Text("Cancel") } }
        )
    }

    extras?.blocked?.let { b ->
        AlertDialog(
            onDismissRequest = viewModel::dismissBlocked,
            title = { Text("GPU is full") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(b.message)
                    b.admit?.let { a ->
                        if (a.holders.isNotEmpty()) Text("Holding the card: ${a.holders.joinToString()}", style = MaterialTheme.typography.bodySmall)
                        if (a.yieldable.isNotEmpty()) Text("Could be stopped: ${a.yieldable.joinToString()}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissBlocked(); viewModel.run(b.action, confirmVram = true) }) { Text("Start anyway") }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissBlocked) { Text("Cancel") } }
        )
    }
}

@Composable
private fun DetailContent(
    service: ServiceEntity,
    extras: DetailExtras,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
    onReloadLogs: () -> Unit
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = statusColor(service.status).copy(alpha = 0.12f))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(statusColor(service.status), size = 14)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            service.statusText.ifBlank { service.status }.replaceFirstChar(Char::uppercase),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor(service.status)
                        )
                        Spacer(Modifier.weight(1f))
                        val up = sinceLabel(service.since)
                        if (up.isNotBlank()) Text(up, style = MaterialTheme.typography.labelLarge)
                    }
                    if (service.description.isNotBlank()) Text(service.description, style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(service.healthStatus, healthColor(service.healthStatus))
                        Text(service.healthSummary, style = MaterialTheme.typography.bodySmall)
                    }
                    if (service.healthDetail.isNotBlank()) {
                        Text(service.healthDetail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (service.error.isNotBlank()) Text(service.error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    if (service.bootDrift.isNotBlank()) Text("Boot drift: ${service.bootDrift}", color = StatusColors.warn, style = MaterialTheme.typography.bodySmall)
                    extras.loadError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }

        item {
            val allowed = service.allowedList.filter { it != "logs" && it != "console" }
            if (allowed.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allowed.forEach { action ->
                        val busy = extras.actionInFlight == action
                        val primary = (action == "start" && !service.running) || (action == "stop" && service.running)
                        if (primary) {
                            Button(onClick = { onAction(action) }, enabled = extras.actionInFlight == null) {
                                ActionLabel(action, busy)
                            }
                        } else {
                            OutlinedButton(onClick = { onAction(action) }, enabled = extras.actionInFlight == null) {
                                ActionLabel(action, busy)
                            }
                        }
                    }
                }
            } else {
                Text("No actions permitted for this account.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    KV("Unit", extras.unit.ifBlank { service.unit })
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    KV("Scope", service.scope)
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    KV("Boot", "${service.boot} (systemd: ${service.enabled})")
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    KV("Active", service.active)
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    KV("Restarts", service.restarts.toString())
                    if (service.vramMb > 0) {
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        KV("VRAM needed", "${service.vramMb} MB")
                        extras.admit?.let { a ->
                            HorizontalDivider(Modifier.padding(vertical = 6.dp))
                            KV("GPU admission", when {
                                service.running -> "holding ${service.vramMb} MB"
                                a.blocked -> "blocked: ${a.reason}"
                                else -> "fits (${a.freeMb} MB free)"
                            })
                        }
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Recent log", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                if (extras.logsLoading) CircularProgressIndicator(Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                else TextButton(onClick = onReloadLogs) { Text("Reload") }
            }
        }

        when {
            extras.logsError != null -> item { Text(extras.logsError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            extras.logs.isEmpty() && !extras.logsLoading -> item { Text("No log lines.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else -> items(extras.logs.asReversed()) { line ->
                Text(
                    line,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ActionLabel(action: String, busy: Boolean) {
    if (busy) CircularProgressIndicator(Modifier.height(16.dp).width(16.dp), strokeWidth = 2.dp)
    else Text(action.replaceFirstChar(Char::uppercase))
}

@Composable
private fun KV(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f, fill = false).padding(start = 16.dp))
    }
}
