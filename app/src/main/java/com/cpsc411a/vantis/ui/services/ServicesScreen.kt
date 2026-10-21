package com.cpsc411a.vantis.ui.services

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cpsc411a.vantis.data.local.ServiceEntity
import com.cpsc411a.vantis.ui.AppViewModelProvider
import com.cpsc411a.vantis.ui.common.Banner
import com.cpsc411a.vantis.ui.common.LoadingState
import com.cpsc411a.vantis.ui.common.MessageState
import com.cpsc411a.vantis.ui.common.Pill
import com.cpsc411a.vantis.ui.common.StatusDot
import com.cpsc411a.vantis.ui.common.agoLabel
import com.cpsc411a.vantis.ui.common.healthColor
import com.cpsc411a.vantis.ui.common.sinceLabel
import com.cpsc411a.vantis.ui.common.statusColor
import com.cpsc411a.vantis.ui.theme.StatusColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicesScreen(
    onServiceClick: (String) -> Unit,
    onHostClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSignInAgain: () -> Unit,
    viewModel: ServicesViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Vantis fleet", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onHostClick) { Icon(Icons.Default.Info, contentDescription = "Host") }
                    IconButton(onClick = { viewModel.refresh() }) { Icon(Icons.Default.Refresh, contentDescription = "Refresh") }
                    IconButton(onClick = onSettingsClick) { Icon(Icons.Default.Settings, contentDescription = "Settings") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        when (val state = uiState) {
            ServicesUiState.Loading -> LoadingState(Modifier.padding(padding), "Contacting vantisd…")
            is ServicesUiState.Failed -> MessageState(
                title = if (state.unauthorized) "Signed out" else "Fleet unreachable",
                message = state.message,
                modifier = Modifier.padding(padding),
                actionLabel = if (state.unauthorized) "Sign in" else "Retry",
                onAction = if (state.unauthorized) onSignInAgain else ({ viewModel.refresh() })
            )
            is ServicesUiState.Content -> PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier.padding(padding).fillMaxSize()
            ) {
                Column(Modifier.fillMaxSize()) {
                    if (state.demoMode) Banner("Demo mode: canned data, nothing is really running", StatusColors.warn)
                    if (state.offlineReason != null) {
                        Banner(
                            text = "Offline, showing snapshot from ${state.lastFetchMillis?.let(::agoLabel) ?: "earlier"}. ${state.offlineReason}",
                            color = StatusColors.err,
                            modifier = if (state.unauthorized) Modifier.clickable(onClick = onSignInAgain) else Modifier
                        )
                    }
                    SummaryRow(state)
                    FilterRow(state.filter, viewModel::setFilter)
                    if (state.services.isEmpty()) {
                        MessageState("Nothing here", "No services match \"${state.filter.label}\".")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(state.services, key = { it.name }) { svc ->
                                ServiceCard(
                                    service = svc,
                                    onClick = { onServiceClick(svc.name) },
                                    onQuickStart = if ("start" in svc.allowedList && !svc.running) ({ viewModel.quickAction(svc.name, "start") }) else null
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
private fun SummaryRow(state: ServicesUiState.Content) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Stat("Running", "${state.runningCount}/${state.totalCount}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        Stat("Healthy", state.summary.pass.toString(), StatusColors.ok, Modifier.weight(1f))
        Stat("Failing", state.summary.fail.toString(), if (state.summary.fail > 0) StatusColors.err else StatusColors.off, Modifier.weight(1f))
        Stat("Skipped", state.summary.skip.toString(), StatusColors.off, Modifier.weight(1f))
    }
}

@Composable
private fun Stat(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f))) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FilterRow(selected: ServiceFilter, onSelect: (ServiceFilter) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ServiceFilter.entries.forEach { f ->
            FilterChip(selected = f == selected, onClick = { onSelect(f) }, label = { Text(f.label) })
        }
    }
}

@Composable
fun ServiceCard(service: ServiceEntity, onClick: () -> Unit, onQuickStart: (() -> Unit)?, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Row(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusDot(statusColor(service.status), size = 12)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(service.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (service.vramMb > 0) {
                        Spacer(Modifier.width(8.dp))
                        Pill("${service.vramMb} MB VRAM", MaterialTheme.colorScheme.tertiary)
                    }
                }
                if (service.description.isNotBlank()) {
                    Text(
                        service.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(service.statusText.ifBlank { service.status }, statusColor(service.status))
                    Text(
                        service.healthSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = healthColor(service.healthStatus),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    val up = sinceLabel(service.since)
                    if (up.isNotBlank()) Text(up, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onQuickStart != null) {
                IconButton(onClick = onQuickStart) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Start ${service.name}", tint = StatusColors.ok)
                }
            }
        }
    }
}
