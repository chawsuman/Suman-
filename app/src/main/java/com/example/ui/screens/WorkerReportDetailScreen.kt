package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.DateUtils
import com.example.model.DayStatus
import com.example.model.WorkerMonthlySummary
import com.example.ui.components.KpiMetricCard
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerReportDetailScreen(
    summary: WorkerMonthlySummary?,
    monthKey: String,
    currencySymbol: String,
    onBack: () -> Unit,
    onPayWorker: (String) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = summary?.workerName ?: "Worker Payslip",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = DateUtils.formatDisplayMonth(monthKey),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("payslip_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (summary == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("No report data found for this worker.")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        label = "Gross Earned",
                        value = DateUtils.formatCurrency(summary.grossEarned, currencySymbol),
                        caption = "Base ${DateUtils.formatCurrency(summary.baseEarned, currencySymbol)} + OT ${DateUtils.formatCurrency(summary.overtimeEarned, currencySymbol)}",
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Month Balance",
                        value = DateUtils.formatCurrency(summary.monthlyBalance, currencySymbol),
                        caption = "Overall due: ${DateUtils.formatCurrency(summary.cumulativeBalance, currencySymbol)}",
                        valueColor = if (summary.monthlyBalance > 0.01) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        label = "Attendance",
                        value = "${DateUtils.formatDays(summary.totalDayUnits)} days",
                        caption = "${summary.fullDays} Full • ${summary.halfDays} Half • ${summary.absentDays} Abs",
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Overtime & Paid",
                        value = DateUtils.formatHours(summary.overtimeHours),
                        caption = "Paid ${DateUtils.formatCurrency(summary.totalPaid, currencySymbol)}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Button(
                    onClick = { onPayWorker(summary.workerId) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("payslip_record_payment_button")
                ) {
                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Record Payment for ${summary.workerName}")
                }
            }

            item {
                Text(
                    text = "Attendance Log (${summary.dailyLogs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            if (summary.dailyLogs.isEmpty()) {
                item {
                    Text(
                        text = "No attendance records logged in ${DateUtils.formatDisplayMonth(monthKey)}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(summary.dailyLogs, key = { it.id }) { log ->
                    Card(
                        shape = MaterialTheme.shapes.small,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = DateUtils.formatDisplayDate(log.dateKey),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = buildString {
                                        append(log.statusEnum.label)
                                        if (log.overtimeHours > 0) append(" • +${DateUtils.formatHours(log.overtimeHours)} OT")
                                        if (!log.note.isNullOrBlank()) append(" • ${log.note}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when (log.statusEnum) {
                                    DayStatus.PRESENT -> MaterialTheme.colorScheme.tertiaryContainer
                                    DayStatus.HALF_DAY -> MaterialTheme.colorScheme.secondaryContainer
                                    DayStatus.ABSENT -> MaterialTheme.colorScheme.errorContainer
                                }
                            ) {
                                Text(
                                    text = DateUtils.formatCurrency(log.earnedAmount, currencySymbol),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Payments & Advances (${summary.paymentLogs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            if (summary.paymentLogs.isEmpty()) {
                item {
                    Text(
                        text = "No payments logged in ${DateUtils.formatDisplayMonth(monthKey)}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(summary.paymentLogs, key = { it.id }) { pay ->
                    Card(
                        shape = MaterialTheme.shapes.small,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${pay.typeEnum.label} • ${pay.methodEnum.label}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = buildString {
                                        append(DateUtils.formatDisplayDate(pay.dateKey))
                                        if (!pay.note.isNullOrBlank()) append(" • ${pay.note}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = DateUtils.formatCurrency(pay.amount, currencySymbol),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
