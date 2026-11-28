package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.WageLedgerRepository
import com.example.domain.DateUtils
import com.example.domain.WageReportCalculator
import com.example.model.AttendanceRecord
import com.example.model.DayStatus
import com.example.model.MonthlyWageReport
import com.example.model.PaymentMethod
import com.example.model.PaymentRecord
import com.example.model.PaymentType
import com.example.model.UiState
import com.example.model.UserPreferences
import com.example.model.Worker
import com.example.model.WorkerStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LedgerBundle(
    val preferences: UserPreferences,
    val workers: List<Worker>,
    val allAttendance: List<AttendanceRecord>,
    val allPayments: List<PaymentRecord>
)

class WageLedgerViewModel(
    private val repository: WageLedgerRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedDateKey = MutableStateFlow(DateUtils.todayDateKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _selectedMonthKey = MutableStateFlow(DateUtils.currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val ledgerState: StateFlow<UiState<LedgerBundle>> = combine(
        repository.observePreferences(currentUserId),
        repository.observeWorkers(currentUserId),
        repository.observeAllAttendance(currentUserId),
        repository.observeAllPayments(currentUserId)
    ) { prefs, workers, attendance, payments ->
        LedgerBundle(
            preferences = prefs,
            workers = workers,
            allAttendance = attendance,
            allPayments = payments
        )
    }
        .map<LedgerBundle, UiState<LedgerBundle>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing ledger streams", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync ledger data"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val monthlyReportState: StateFlow<MonthlyWageReport?> = combine(
        ledgerState,
        _selectedMonthKey
    ) { state, monthKey ->
        val bundle = (state as? UiState.Success)?.data ?: return@combine null
        WageReportCalculator.buildMonthlyReport(
            monthKey = monthKey,
            workers = bundle.workers,
            allAttendance = bundle.allAttendance,
            allPayments = bundle.allPayments
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    fun setSelectedDate(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun shiftSelectedDate(deltaDays: Int) {
        _selectedDateKey.value = DateUtils.shiftDateKey(_selectedDateKey.value, deltaDays)
    }

    fun setSelectedMonth(monthKey: String) {
        _selectedMonthKey.value = monthKey
    }

    fun shiftSelectedMonth(deltaMonths: Int) {
        _selectedMonthKey.value = DateUtils.shiftMonthKey(_selectedMonthKey.value, deltaMonths)
    }

    fun savePreferences(
        currencySymbol: String,
        standardShiftHours: Long,
        defaultOtMultiplier: Double,
        businessName: String?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.savePreferences(
                userId = currentUserId,
                currencySymbol = currencySymbol,
                standardShiftHours = standardShiftHours,
                defaultOtMultiplier = defaultOtMultiplier,
                businessName = businessName
            )
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Settings saved")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Could not save settings")
            }
        }
    }

    fun saveWorker(
        workerId: String?,
        name: String,
        role: String,
        phone: String?,
        dailyRate: Double,
        overtimeHourlyRate: Double,
        status: WorkerStatus
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveWorker(
                userId = currentUserId,
                workerId = workerId,
                name = name,
                role = role,
                phone = phone,
                dailyRate = dailyRate,
                overtimeHourlyRate = overtimeHourlyRate,
                status = status
            )
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit(if (workerId == null) "Worker added" else "Worker updated")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Could not save worker")
            }
        }
    }

    fun toggleWorkerStatus(worker: Worker) {
        val next = if (worker.workerStatus == WorkerStatus.ACTIVE) {
            WorkerStatus.INACTIVE
        } else {
            WorkerStatus.ACTIVE
        }
        viewModelScope.launch {
            val res = repository.updateWorkerStatus(currentUserId, worker.id, next)
            res.onSuccess {
                _messages.tryEmit("${worker.name} marked ${next.label.lowercase()}")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Failed to update status")
            }
        }
    }

    fun deleteWorker(worker: Worker) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteWorker(currentUserId, worker.id)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("${worker.name} removed")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Could not delete worker")
            }
        }
    }

    fun markAttendance(
        worker: Worker,
        dateKey: String,
        dayStatus: DayStatus,
        overtimeHours: Double,
        note: String?
    ) {
        viewModelScope.launch {
            val res = repository.upsertAttendance(
                userId = currentUserId,
                worker = worker,
                dateKey = dateKey,
                dayStatus = dayStatus,
                overtimeHours = overtimeHours,
                note = note
            )
            res.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Failed to save attendance")
            }
        }
    }

    fun markAllActivePresent(dateKey: String, workers: List<Worker>, existingRecords: List<AttendanceRecord>) {
        val existingIds = existingRecords.filter { it.dateKey == dateKey }.map { it.id }.toSet()
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.markWorkersPresentBatch(
                userId = currentUserId,
                workers = workers,
                existingRecordIds = existingIds,
                dateKey = dateKey
            )
            _isBusy.value = false
            res.onSuccess { count ->
                if (count > 0) {
                    _messages.tryEmit("Marked $count workers present")
                } else {
                    _messages.tryEmit("All active workers already logged for this date")
                }
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Bulk attendance update failed")
            }
        }
    }

    fun deleteAttendance(recordId: String) {
        viewModelScope.launch {
            val res = repository.deleteAttendance(currentUserId, recordId)
            res.onSuccess {
                _messages.tryEmit("Attendance entry cleared")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Could not clear attendance")
            }
        }
    }

    fun savePayment(
        paymentId: String?,
        worker: Worker,
        dateKey: String,
        amount: Double,
        paymentType: PaymentType,
        paymentMethod: PaymentMethod,
        note: String?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.savePayment(
                userId = currentUserId,
                paymentId = paymentId,
                worker = worker,
                dateKey = dateKey,
                amount = amount,
                paymentType = paymentType,
                paymentMethod = paymentMethod,
                note = note
            )
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit(if (paymentId == null) "Payment recorded" else "Payment updated")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Failed to record payment")
            }
        }
    }

    fun deletePayment(paymentId: String) {
        viewModelScope.launch {
            val res = repository.deletePayment(currentUserId, paymentId)
            res.onSuccess {
                _messages.tryEmit("Payment deleted")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Could not delete payment")
            }
        }
    }

    private companion object {
        const val TAG = "WageLedgerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
