package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DateUtils
import com.example.model.AttendanceRecord
import com.example.model.DayStatus
import com.example.model.Worker
import com.example.model.WorkerStatus
import com.example.ui.LedgerBundle
import com.example.ui.components.EmptyCrewCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.PeriodSelectorBar
import com.example.ui.components.WorkerAvatarBadge
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun AttendanceScreen(
    bundle: LedgerBundle,
    selectedDateKey: String,
    onShiftDate: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onQuickMarkStatus: (Worker, DayStatus, AttendanceRecord?) -> Unit,
    onOpenDetailEditor: (Worker, AttendanceRecord?) -> Unit,
    onMarkAllPresent: () -> Unit,
    onAddWorker: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val currency = bundle.preferences.currencySymbol
    val todayKey = remember { DateUtils.todayDateKey() }

    val recordsForDate = remember(bundle.allAttendance, selectedDateKey) {
        bundle.allAttendance.filter { it.dateKey == selectedDateKey }.associateBy { it.workerId }
    }

    val visibleWorkers = remember(bundle.workers, recordsForDate, searchQuery) {
        val base = bundle.workers.filter { w ->
            w.workerStatus == WorkerStatus.ACTIVE || recordsForDate.containsKey(w.id)
        }
        if (searchQuery.isBlank()) base
        else base.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.role.contains(searchQuery, ignoreCase = true)
        }
    }

    val activeUnmarkedCount = remember(bundle.workers, recordsForDate) {
        bundle.workers.count { it.workerStatus == WorkerStatus.ACTIVE && !recordsForDate.containsKey(it.id) }
    }

    val dayTotalEarned = remember(recordsForDate) {
        recordsForDate.values.sumOf { it.earnedAmount }
    }
    val dayPresentCount = remember(recordsForDate) {
        recordsForDate.values.count { it.statusEnum == DayStatus.PRESENT || it.statusEnum == DayStatus.HALF_DAY }
    }
    val dayOtHours = remember(recordsForDate) {
        recordsForDate.values.sumOf { it.overtimeHours }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PeriodSelectorBar(
                title = DateUtils.formatDisplayDate(selectedDateKey),
                subtitle = if (selectedDateKey == todayKey) "TODAY'S ROLL CALL" else "HISTORICAL LOG",
                isCurrentPeriod = selectedDateKey == todayKey,
                onPrevious = { onShiftDate(-1) },
                onNext = { onShiftDate(1) },
                onJumpCurrent = onJumpToday,
                currentLabel = "Today"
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
                    label = "Present",
                    value = "$dayPresentCount/${bundle.workers.count { it.workerStatus == WorkerStatus.ACTIVE }}",
                    caption = "${recordsForDate.size} logged",
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    label = "OT Hours",
                    value = DateUtils.formatHours(dayOtHours),
                    caption = "Extra time",
                    valueColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    label = "Day Payroll",
                    value = DateUtils.formatCurrency(dayTotalEarned, currency),
                    caption = "Earned today",
                    valueColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1.2f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search crew...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                )
                if (activeUnmarkedCount > 0) {
                    FilledTonalButton(
                        onClick = onMarkAllPresent,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("mark_all_present_button")
                    ) {
                        Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("All Present ($activeUnmarkedCount)")
                    }
                }
            }
        }

        items(visibleWorkers, key = { it.id }) { worker ->
            val record = recordsForDate[worker.id]
            WorkerAttendanceCard(
                worker = worker,
                record = record,
                currencySymbol = currency,
                onSelectStatus = { status -> onQuickMarkStatus(worker, status, record) },
                onOpenEditor = { onOpenDetailEditor(worker, record) }
            )
        }
    }
}

@Composable
private fun WorkerAttendanceCard(
    worker: Worker,
    record: AttendanceRecord?,
    currencySymbol: String,
    onSelectStatus: (DayStatus) -> Unit,
    onOpenEditor: () -> Unit
) {
    val currentStatus = record?.statusEnum
    val otHours = record?.overtimeHours ?: 0.0
    val earned = record?.earnedAmount ?: 0.0

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenEditor)
            .testTag("attendance_card_${worker.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                WorkerAvatarBadge(
                    name = worker.name,
                    isActive = worker.workerStatus == WorkerStatus.ACTIVE
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = worker.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${worker.role} • ${DateUtils.formatCurrency(worker.dailyRate, currencySymbol)}/day • OT ${DateUtils.formatCurrency(worker.overtimeHourlyRate, currencySymbol)}/hr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    if (record != null) {
                        Text(
                            text = DateUtils.formatCurrency(earned, currencySymbol),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (earned > 0.0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Not marked",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusActionChip(
                    label = "Present",
                    selected = currentStatus == DayStatus.PRESENT,
                    selectedContainer = MaterialTheme.colorScheme.tertiaryContainer,
                    selectedContent = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { onSelectStatus(DayStatus.PRESENT) },
                    modifier = Modifier.weight(1f)
                )
                StatusActionChip(
                    label = "Half",
                    selected = currentStatus == DayStatus.HALF_DAY,
                    selectedContainer = MaterialTheme.colorScheme.secondaryContainer,
                    selectedContent = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { onSelectStatus(DayStatus.HALF_DAY) },
                    modifier = Modifier.weight(0.85f)
                )
                StatusActionChip(
                    label = "Absent",
                    selected = currentStatus == DayStatus.ABSENT,
                    selectedContainer = MaterialTheme.colorScheme.errorContainer,
                    selectedContent = MaterialTheme.colorScheme.onErrorContainer,
                    onClick = { onSelectStatus(DayStatus.ABSENT) },
                    modifier = Modifier.weight(0.95f)
                )
                OutlinedButton(
                    onClick = onOpenEditor,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    border = BorderStroke(
                        1.dp,
                        if (otHours > 0.0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = if (otHours > 0.0) Icons.Filled.AccessTime else Icons.Filled.EditNote,
                        contentDescription = "Edit overtime and note",
                        tint = if (otHours > 0.0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (otHours > 0.0) "+${DateUtils.formatHours(otHours)}" else "OT",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = if (otHours > 0.0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (!record?.note.isNullOrBlank()) {
                Text(
                    text = "Note: ${record?.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatusActionChip(
    label: String,
    selected: Boolean,
    selectedContainer: Color,
    selectedContent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) selectedContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = if (selected) BorderStroke(1.5.dp, selectedContent.copy(alpha = 0.4f)) else null,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = selectedContent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) selectedContent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
