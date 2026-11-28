package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WorkerStatus(val label: String) {
    ACTIVE("Active"),
    INACTIVE("Inactive");

    companion object {
        fun fromRaw(raw: String?): WorkerStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class DayStatus(val label: String, val fraction: Double) {
    PRESENT("Present", 1.0),
    HALF_DAY("Half Day", 0.5),
    ABSENT("Absent", 0.0);

    companion object {
        fun fromRaw(raw: String?): DayStatus =
            entries.firstOrNull { it.name == raw } ?: ABSENT
    }
}

enum class PaymentType(val label: String) {
    WAGE("Wage"),
    ADVANCE("Advance"),
    BONUS("Bonus");

    companion object {
        fun fromRaw(raw: String?): PaymentType =
            entries.firstOrNull { it.name == raw } ?: WAGE
    }
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    BANK_TRANSFER("Bank"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val currencySymbol: String = "₹",
    val standardShiftHours: Long = 8L,
    val defaultOtMultiplier: Double = 1.5,
    val businessName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Worker(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val role: String = "",
    val phone: String? = null,
    val dailyRate: Double = 0.0,
    val overtimeHourlyRate: Double = 0.0,
    val status: String = WorkerStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val workerStatus: WorkerStatus
        get() = WorkerStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workerId: String = "",
    val workerName: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val dayStatus: String = DayStatus.ABSENT.name,
    val dayFraction: Double = 0.0,
    val overtimeHours: Double = 0.0,
    val dailyRateSnapshot: Double = 0.0,
    val overtimeRateSnapshot: Double = 0.0,
    val earnedAmount: Double = 0.0,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: DayStatus
        get() = DayStatus.fromRaw(dayStatus)
}

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workerId: String = "",
    val workerName: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val amount: Double = 0.0,
    val paymentType: String = PaymentType.WAGE.name,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: PaymentType
        get() = PaymentType.fromRaw(paymentType)
    val methodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(paymentMethod)
}

data class WorkerMonthlySummary(
    val workerId: String,
    val workerName: String,
    val workerRole: String,
    val fullDays: Int,
    val halfDays: Int,
    val absentDays: Int,
    val totalDayUnits: Double,
    val overtimeHours: Double,
    val baseEarned: Double,
    val overtimeEarned: Double,
    val grossEarned: Double,
    val wagePaid: Double,
    val advancePaid: Double,
    val bonusPaid: Double,
    val totalPaid: Double,
    val monthlyBalance: Double,
    val cumulativeBalance: Double,
    val dailyLogs: List<AttendanceRecord>,
    val paymentLogs: List<PaymentRecord>
)

data class MonthlyWageReport(
    val monthKey: String,
    val totalWorkersWorked: Int,
    val totalFullDays: Int,
    val totalHalfDays: Int,
    val totalDayUnits: Double,
    val totalOvertimeHours: Double,
    val totalBaseEarned: Double,
    val totalOvertimeEarned: Double,
    val totalGrossEarned: Double,
    val totalPaid: Double,
    val totalMonthlyBalance: Double,
    val workerSummaries: List<WorkerMonthlySummary>
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
