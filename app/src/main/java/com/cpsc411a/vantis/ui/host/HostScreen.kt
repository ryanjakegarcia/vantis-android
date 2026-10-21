package com.cpsc411a.vantis.ui.host

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cpsc411a.vantis.data.remote.HostDto
import com.cpsc411a.vantis.ui.AppViewModelProvider
import com.cpsc411a.vantis.ui.common.LoadingState
import com.cpsc411a.vantis.ui.common.MessageState
import com.cpsc411a.vantis.ui.common.Pill
import com.cpsc411a.vantis.ui.common.StatusDot
import com.cpsc411a.vantis.ui.common.UsageBar
import com.cpsc411a.vantis.ui.theme.StatusColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostScreen(
    onBack: () -> Unit,
    viewModel: HostViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Host", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        when (val s = uiState) {
            HostUiState.Loading -> LoadingState(Modifier.padding(padding))
            is HostUiState.Failed -> MessageState("Host view unavailable", s.message, Modifier.padding(padding), "Retry", viewModel::refresh)
            is HostUiState.Content -> PullToRefreshBox(
                isRefreshing = s.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.padding(padding).fillMaxSize()
            ) {
                HostContent(s.host)
            }
        }
    }
}

@Composable
private fun HostContent(host: HostDto) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (host.problems > 0) {
            Pill("${host.problems} problem${if (host.problems == 1) "" else "s"} need attention", StatusColors.warn)
        }

        Section("GPU") {
            val g = host.gpu
            if (!g.present) {
                Text(g.error.ifBlank { "No GPU reported." }, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("${g.tempC}°C", color = if (g.tempC >= 80) StatusColors.err else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                Text("VRAM ${g.usedMb} / ${g.totalMb} MB (${g.usedPct}%)", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                UsageBar(g.usedPct / 100f, barColor(g.usedPct))
                if (g.holders.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    g.holders.forEach { h ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(h.who, style = MaterialTheme.typography.bodySmall)
                            Text(if (h.usedKnown) "${h.usedMb} MB" else "?", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (g.unattributedMb > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("unattributed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${g.unattributedMb} MB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Section("Interfaces") {
            host.interfaces.forEachIndexed { i, iface ->
                if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(if (iface.up) StatusColors.ok else StatusColors.off)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(iface.name, fontWeight = FontWeight.SemiBold)
                        val addrs = iface.addrs.orEmpty()
                        Text(
                            if (addrs.isEmpty()) "no address" else addrs.joinToString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (iface.drift.isNotBlank()) Text(iface.drift, style = MaterialTheme.typography.bodySmall, color = StatusColors.warn)
                    }
                }
            }
        }

        Section("Storage") {
            val disks = host.disks.distinctBy { it.path.substringBeforeLast('/', "").ifBlank { it.path } to it.totalGb }
            disks.forEachIndexed { i, d ->
                if (i > 0) Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(d.path, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text(
                        if (d.unreachable) "unreachable" else "%.0f / %.0f GB free".format(d.freeGb, d.totalGb),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (d.unreachable) StatusColors.err else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                UsageBar(if (d.unreachable) 0f else d.usedPct / 100f, barColor(d.usedPct))
            }
            if (host.exports.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("NFS exports", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                host.exports.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }

        Section("Firewall") {
            val fw = host.firewall
            if (!fw.readable) {
                Text(fw.error.ifBlank { "No ufw snapshot." }, color = StatusColors.warn)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("${fw.rules} rules", MaterialTheme.colorScheme.primary)
                    if (fw.defaultKnown) Pill("default ${fw.defaultIncoming}", MaterialTheme.colorScheme.secondary)
                    if (fw.stale) Pill("stale (${fw.snapshotAge})", StatusColors.warn)
                    else if (fw.snapshotAge.isNotBlank()) Text("snapshot ${fw.snapshotAge} old", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (fw.drift.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Live ruleset matches the manifests.", style = MaterialTheme.typography.bodySmall, color = StatusColors.ok)
                } else {
                    fw.drift.forEach { d ->
                        Spacer(Modifier.height(6.dp))
                        Text("${d.kind}${if (d.service.isNotBlank()) " · ${d.service}" else ""}", fontWeight = FontWeight.SemiBold, color = StatusColors.warn, style = MaterialTheme.typography.bodySmall)
                        Text(d.detail, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun barColor(pct: Int) = when {
    pct >= 90 -> StatusColors.err
    pct >= 75 -> StatusColors.warn
    else -> StatusColors.ok
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}
