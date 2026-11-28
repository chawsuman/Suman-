package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DateUtils
import com.example.domain.WageReportCalculator
import com.example.model.Worker
import com.example.model.WorkerStatus
import com.example.ui.LedgerBundle
import com.example.ui.components.EmptyCrewCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.WorkerAvatarBadge
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun WorkersScreen(
    bundle: LedgerBundle,
    onAddWorker: () -> Unit,
    onEditWorker: (Worker) -> Unit,
    onPayWorker: (Worker) -> Unit,
    modifier: Modifier = Modifier
) {
    var showInactive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val currency = bundle.preferences.currencySymbol

    val balances = remember(bundle.allAttendance, bundle.allPayments) {
        WageReportCalculator.computeCumulativeBalanceByWorker(
            allAttendance = bundle.allAttendance,
            allPayments = bundle.allPayments
        )
    }

    val activeCount = remember(bundle.workers) {
        bundle.workers.count { it.workerStatus == WorkerStatus.ACTIVE }
    }
    val totalPendingDue = remember(balances) {
        balances.values.filter { it > 0.0 }.sum()
    }

    val filteredWorkers = remember(bundle.workers, showInactive, searchQuery) {
        bundle.workers.filter { worker ->
            val statusMatch = showInactive || worker.workerStatus == WorkerStatus.ACTIVE
            val queryMatch = searchQuery.isBlank() ||
                worker.name.contains(searchQuery, ignoreCase = true) ||
                worker.role.contains(searchQuery, ignoreCase = true)
            statusMatch && queryMatch
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (bundle.workers.isEmpty()) {
            item {
                EmptyCrewCard(onAddWorker = onAddWorker)
            }
            return@LazyColumn
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMetricCard(
                    label = "Active Crew",
                    value = "$activeCount",
                    caption = "${bundle.workers.size} total",
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    label = "Total Balance Due",
                    value = DateUtils.formatCurrency(totalPendingDue, currency),
                    caption = "Across all months",
                    valueColor = if (totalPendingDue > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1.4f)
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by name or role...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showInactive,
                        onClick = { showInactive = false },
                        label = { Text("Active ($activeCount)") }
                    )
                    FilterChip(
                        selected = showInactive,
                        onClick = { showInactive = true },
                        label = { Text("All Workers (${bundle.workers.size})") }
                    )
                }
            }
        }

        items(filteredWorkers, key = { it.id }) { worker ->
            val due = balances[worker.id] ?: 0.0
            WorkerRosterCard(
                worker = worker,
                balanceDue = due,
                currencySymbol = currency,
                onEdit = { onEditWorker(worker) },
                onPay = { onPayWorker(worker) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(72.dp))
        }
    }
}

@Composable
private fun WorkerRosterCard(
    worker: Worker,
    balanceDue: Double,
    currencySymbol: String,
    onEdit: () -> Unit,
    onPay: () -> Unit
) {
    val isActive = worker.workerStatus == WorkerStatus.ACTIVE

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("worker_card_${worker.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                WorkerAvatarBadge(name = worker.name, isActive = isActive)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = worker.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!isActive) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "Inactive",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = worker.role,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!worker.phone.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = worker.phone,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = when {
                            balanceDue > 0.01 -> "Due ${DateUtils.formatCurrency(balanceDue, currencySymbol)}"
                            balanceDue < -0.01 -> "Adv ${DateUtils.formatCurrency(kotlin.math.abs(balanceDue), currencySymbol)}"
                            else -> "Settled"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = when {
                            balanceDue > 0.01 -> MaterialTheme.colorScheme.secondary
                            balanceDue < -0.01 -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.tertiary
                        }
                    )
                    Text(
                        text = "Net balance",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "Day ${DateUtils.formatCurrency(worker.dailyRate, currencySymbol)}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "OT ${DateUtils.formatCurrency(worker.overtimeHourlyRate, currencySymbol)}/hr",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }

                FilledTonalButton(
                    onClick = onPay,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pay")
                }
            }
        }
    }
}
