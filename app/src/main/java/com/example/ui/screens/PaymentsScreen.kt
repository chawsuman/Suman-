package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import com.example.model.PaymentRecord
import com.example.model.PaymentType
import com.example.ui.LedgerBundle
import com.example.ui.components.EmptyCrewCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.PeriodSelectorBar
import com.example.ui.components.WorkerAvatarBadge
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun PaymentsScreen(
    bundle: LedgerBundle,
    selectedMonthKey: String,
    onShiftMonth: (Int) -> Unit,
    onJumpCurrentMonth: () -> Unit,
    onEditPayment: (PaymentRecord) -> Unit,
    onAddWorker: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTypeFilter by remember { mutableStateOf<PaymentType?>(null) }
    val currency = bundle.preferences.currencySymbol
    val currentMonthKey = remember { DateUtils.currentMonthKey() }

    val monthPayments = remember(bundle.allPayments, selectedMonthKey) {
        bundle.allPayments.filter { it.monthKey == selectedMonthKey }
    }

    val filteredPayments = remember(monthPayments, selectedTypeFilter) {
        if (selectedTypeFilter == null) monthPayments
        else monthPayments.filter { it.typeEnum == selectedTypeFilter }
    }

    val totalPaid = remember(monthPayments) { monthPayments.sumOf { it.amount } }
    val totalAdvance = remember(monthPayments) {
        monthPayments.filter { it.typeEnum == PaymentType.ADVANCE }.sumOf { it.amount }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PeriodSelectorBar(
                title = DateUtils.formatDisplayMonth(selectedMonthKey),
                subtitle = "PAYMENTS & ADVANCES",
                isCurrentPeriod = selectedMonthKey == currentMonthKey,
                onPrevious = { onShiftMonth(-1) },
                onNext = { onShiftMonth(1) },
                onJumpCurrent = onJumpCurrentMonth,
                currentLabel = "This Month"
            )
        }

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
                    label = "Total Paid",
                    value = DateUtils.formatCurrency(totalPaid, currency),
                    caption = "${monthPayments.size} entries",
                    valueColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    label = "Advances",
                    value = DateUtils.formatCurrency(totalAdvance, currency),
                    caption = "Mid-month payouts",
                    valueColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTypeFilter == null,
                    onClick = { selectedTypeFilter = null },
                    label = { Text("All (${monthPayments.size})") }
                )
                PaymentType.entries.forEach { type ->
                    val count = monthPayments.count { it.typeEnum == type }
                    FilterChip(
                        selected = selectedTypeFilter == type,
                        onClick = { selectedTypeFilter = type },
                        label = { Text("${type.label} ($count)") }
                    )
                }
            }
        }

        if (filteredPayments.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No payments logged in ${DateUtils.formatDisplayMonth(selectedMonthKey)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Tap the + Record Payment button below to log wages, advances, or bonuses.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredPayments, key = { it.id }) { payment ->
                PaymentItemCard(
                    payment = payment,
                    currencySymbol = currency,
                    onClick = { onEditPayment(payment) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(72.dp))
        }
    }
}

@Composable
private fun PaymentItemCard(
    payment: PaymentRecord,
    currencySymbol: String,
    onClick: () -> Unit
) {
    val badgeBg = when (payment.typeEnum) {
        PaymentType.WAGE -> MaterialTheme.colorScheme.tertiaryContainer
        PaymentType.ADVANCE -> MaterialTheme.colorScheme.secondaryContainer
        PaymentType.BONUS -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = when (payment.typeEnum) {
        PaymentType.WAGE -> MaterialTheme.colorScheme.onTertiaryContainer
        PaymentType.ADVANCE -> MaterialTheme.colorScheme.onSecondaryContainer
        PaymentType.BONUS -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("payment_card_${payment.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WorkerAvatarBadge(name = payment.workerName)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = payment.workerName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                        Text(
                            text = payment.typeEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${payment.methodEnum.label} • ${DateUtils.formatShortDate(payment.dateKey)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!payment.note.isNullOrBlank()) {
                    Text(
                        text = payment.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = DateUtils.formatCurrency(payment.amount, currencySymbol),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
