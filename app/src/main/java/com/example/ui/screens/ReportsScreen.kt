package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.DateUtils
import com.example.model.MonthlyWageReport
import com.example.model.WorkerMonthlySummary
import com.example.ui.LedgerBundle
import com.example.ui.components.EmptyCrewCard
import com.example.ui.components.PeriodSelectorBar
import com.example.ui.components.WorkerAvatarBadge
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ReportsScreen(
    bundle: LedgerBundle,
    report: MonthlyWageReport?,
    selectedMonthKey: String,
    onShiftMonth: (Int) -> Unit,
    onJumpCurrentMonth: () -> Unit,
    onExportPdf: (MonthlyWageReport) -> Unit,
    onExportCsv: (MonthlyWageReport) -> Unit,
    onOpenWorkerReport: (String) -> Unit,
    onAddWorker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = bundle.preferences.currencySymbol
    val currentMonthKey = remember { DateUtils.currentMonthKey() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PeriodSelectorBar(
                title = DateUtils.formatDisplayMonth(selectedMonthKey),
                subtitle = "MONTHLY WAGE STATEMENT",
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

        if (report != null) {
            item {
                MonthlySummaryHeroCard(
                    report = report,
                    businessName = bundle.preferences.businessName,
                    currencySymbol = currency
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onExportPdf(report) },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.export_pdf))
                    }
                    FilledTonalButton(
                        onClick = { onExportCsv(report) },
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("export_csv_button")
                    ) {
                        Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.export_csv))
                    }
                }
            }

            item {
                Text(
                    text = "Worker Breakdown (${report.workerSummaries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(report.workerSummaries, key = { it.workerId }) { summary ->
                WorkerReportCard(
                    summary = summary,
                    currencySymbol = currency,
                    onClick = { onOpenWorkerReport(summary.workerId) }
                )
            }
        }
    }
}

@Composable
private fun MonthlySummaryHeroCard(
    report: MonthlyWageReport,
    businessName: String?,
    currencySymbol: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.86f)
                    )
                )
            )
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column {
                Text(
                    text = (businessName ?: "WAGE LEDGER STATEMENT").uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = DateUtils.formatCurrency(report.totalGrossEarned, currencySymbol),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Text(
                    text = "Gross Monthly Wages (Base ${DateUtils.formatCurrency(report.totalBaseEarned, currencySymbol)} + OT ${DateUtils.formatCurrency(report.totalOvertimeEarned, currencySymbol)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HeroStat("Days Logged", "${DateUtils.formatDays(report.totalDayUnits)}d")
                HeroStat("Overtime", DateUtils.formatHours(report.totalOvertimeHours))
                HeroStat("Paid", DateUtils.formatCurrency(report.totalPaid, currencySymbol))
                HeroStat("Net Due", DateUtils.formatCurrency(report.totalMonthlyBalance, currencySymbol))
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onPrimary
        )
    }
}

@Composable
private fun WorkerReportCard(
    summary: WorkerMonthlySummary,
    currencySymbol: String,
    onClick: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("report_worker_card_${summary.workerId}")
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
                WorkerAvatarBadge(name = summary.workerName)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.workerName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${summary.workerRole} • ${summary.fullDays}P ${summary.halfDays}H ${summary.absentDays}A • ${DateUtils.formatHours(summary.overtimeHours)} OT",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "View worker payslip",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ReportColumn("Earned", DateUtils.formatCurrency(summary.grossEarned, currencySymbol))
                    ReportColumn("OT Pay", DateUtils.formatCurrency(summary.overtimeEarned, currencySymbol))
                    ReportColumn("Paid", DateUtils.formatCurrency(summary.totalPaid, currencySymbol))
                    ReportColumn(
                        label = "Month Due",
                        value = DateUtils.formatCurrency(summary.monthlyBalance, currencySymbol),
                        highlight = summary.monthlyBalance > 0.01
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportColumn(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
        )
    }
}
