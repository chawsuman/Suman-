package com.example.domain

import com.example.model.AttendanceRecord
import com.example.model.DayStatus
import com.example.model.MonthlyWageReport
import com.example.model.PaymentRecord
import com.example.model.PaymentType
import com.example.model.Worker
import com.example.model.WorkerMonthlySummary
import com.example.model.WorkerStatus
import kotlin.math.roundToLong

object WageReportCalculator {

    fun calculateEarnedAmount(
        dayStatus: DayStatus,
        overtimeHours: Double,
        dailyRate: Double,
        overtimeHourlyRate: Double
    ): Double {
        val base = dayStatus.fraction * dailyRate
        val ot = overtimeHours.coerceAtLeast(0.0) * overtimeHourlyRate.coerceAtLeast(0.0)
        return roundTwoDecimals(base + ot)
    }

    fun roundTwoDecimals(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0

    fun buildMonthlyReport(
        monthKey: String,
        workers: List<Worker>,
        allAttendance: List<AttendanceRecord>,
        allPayments: List<PaymentRecord>
    ): MonthlyWageReport {
        val monthAttendance = allAttendance.filter { it.monthKey == monthKey }
        val monthPayments = allPayments.filter { it.monthKey == monthKey }

        val attendanceByWorker = monthAttendance.groupBy { it.workerId }
        val paymentsByWorker = monthPayments.groupBy { it.workerId }

        val allAttendanceByWorker = allAttendance.groupBy { it.workerId }
        val allPaymentsByWorker = allPayments.groupBy { it.workerId }

        // Include all active workers plus any inactive/historical workers who have activity in this month
        val relevantWorkerIds = linkedSetOf<String>()
        workers.filter { it.workerStatus == WorkerStatus.ACTIVE }.forEach { relevantWorkerIds.add(it.id) }
        attendanceByWorker.keys.forEach { relevantWorkerIds.add(it) }
        paymentsByWorker.keys.forEach { relevantWorkerIds.add(it) }

        val workerMap = workers.associateBy { it.id }

        val summaries = relevantWorkerIds.mapNotNull { workerId ->
            val worker = workerMap[workerId]
            val logs = attendanceByWorker[workerId].orEmpty().sortedByDescending { it.dateKey }
            val pays = paymentsByWorker[workerId].orEmpty().sortedByDescending { it.dateKey }

            val name = worker?.name ?: logs.firstOrNull()?.workerName ?: pays.firstOrNull()?.workerName ?: return@mapNotNull null
            val role = worker?.role ?: "Labour"

            var fullDays = 0
            var halfDays = 0
            var absentDays = 0
            var totalDayUnits = 0.0
            var overtimeHours = 0.0
            var baseEarned = 0.0
            var overtimeEarned = 0.0

            logs.forEach { record ->
                when (record.statusEnum) {
                    DayStatus.PRESENT -> fullDays++
                    DayStatus.HALF_DAY -> halfDays++
                    DayStatus.ABSENT -> absentDays++
                }
                totalDayUnits += record.dayFraction
                overtimeHours += record.overtimeHours
                val dayBase = record.dayFraction * record.dailyRateSnapshot
                val dayOt = record.overtimeHours * record.overtimeRateSnapshot
                baseEarned += dayBase
                overtimeEarned += dayOt
            }

            val grossEarned = roundTwoDecimals(baseEarned + overtimeEarned)

            var wagePaid = 0.0
            var advancePaid = 0.0
            var bonusPaid = 0.0
            pays.forEach { pay ->
                when (pay.typeEnum) {
                    PaymentType.WAGE -> wagePaid += pay.amount
                    PaymentType.ADVANCE -> advancePaid += pay.amount
                    PaymentType.BONUS -> bonusPaid += pay.amount
                }
            }
            val totalPaid = roundTwoDecimals(wagePaid + advancePaid + bonusPaid)
            val monthlyBalance = roundTwoDecimals(grossEarned - totalPaid)

            val cumEarned = allAttendanceByWorker[workerId].orEmpty().sumOf { it.earnedAmount }
            val cumPaid = allPaymentsByWorker[workerId].orEmpty().sumOf { it.amount }
            val cumulativeBalance = roundTwoDecimals(cumEarned - cumPaid)

            WorkerMonthlySummary(
                workerId = workerId,
                workerName = name,
                workerRole = role,
                fullDays = fullDays,
                halfDays = halfDays,
                absentDays = absentDays,
                totalDayUnits = roundTwoDecimals(totalDayUnits),
                overtimeHours = roundTwoDecimals(overtimeHours),
                baseEarned = roundTwoDecimals(baseEarned),
                overtimeEarned = roundTwoDecimals(overtimeEarned),
                grossEarned = grossEarned,
                wagePaid = roundTwoDecimals(wagePaid),
                advancePaid = roundTwoDecimals(advancePaid),
                bonusPaid = roundTwoDecimals(bonusPaid),
                totalPaid = totalPaid,
                monthlyBalance = monthlyBalance,
                cumulativeBalance = cumulativeBalance,
                dailyLogs = logs,
                paymentLogs = pays
            )
        }.sortedByDescending { it.grossEarned }

        return MonthlyWageReport(
            monthKey = monthKey,
            totalWorkersWorked = summaries.count { it.totalDayUnits > 0.0 || it.overtimeHours > 0.0 },
            totalFullDays = summaries.sumOf { it.fullDays },
            totalHalfDays = summaries.sumOf { it.halfDays },
            totalDayUnits = roundTwoDecimals(summaries.sumOf { it.totalDayUnits }),
            totalOvertimeHours = roundTwoDecimals(summaries.sumOf { it.overtimeHours }),
            totalBaseEarned = roundTwoDecimals(summaries.sumOf { it.baseEarned }),
            totalOvertimeEarned = roundTwoDecimals(summaries.sumOf { it.overtimeEarned }),
            totalGrossEarned = roundTwoDecimals(summaries.sumOf { it.grossEarned }),
            totalPaid = roundTwoDecimals(summaries.sumOf { it.totalPaid }),
            totalMonthlyBalance = roundTwoDecimals(summaries.sumOf { it.monthlyBalance }),
            workerSummaries = summaries
        )
    }

    fun computeCumulativeBalanceByWorker(
        allAttendance: List<AttendanceRecord>,
        allPayments: List<PaymentRecord>
    ): Map<String, Double> {
        val earned = allAttendance.groupBy { it.workerId }.mapValues { (_, list) ->
            list.sumOf { it.earnedAmount }
        }
        val paid = allPayments.groupBy { it.workerId }.mapValues { (_, list) ->
            list.sumOf { it.amount }
        }
        val keys = earned.keys + paid.keys
        return keys.associateWith { id ->
            roundTwoDecimals((earned[id] ?: 0.0) - (paid[id] ?: 0.0))
        }
    }
}
