package com.example

import com.example.domain.WageReportCalculator
import com.example.model.AttendanceRecord
import com.example.model.DayStatus
import com.example.model.PaymentMethod
import com.example.model.PaymentRecord
import com.example.model.PaymentType
import com.example.model.Worker
import com.example.model.WorkerStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class WageReportCalculatorTest {

    @Test
    fun calculateEarnedAmount_handlesPresentHalfAbsentWithOvertime() {
        val fullWithOt = WageReportCalculator.calculateEarnedAmount(
            dayStatus = DayStatus.PRESENT,
            overtimeHours = 2.5,
            dailyRate = 800.0,
            overtimeHourlyRate = 150.0
        )
        assertEquals(1175.0, fullWithOt, 0.001)

        val halfWithOt = WageReportCalculator.calculateEarnedAmount(
            dayStatus = DayStatus.HALF_DAY,
            overtimeHours = 1.0,
            dailyRate = 800.0,
            overtimeHourlyRate = 150.0
        )
        assertEquals(550.0, halfWithOt, 0.001)

        val absentNoOt = WageReportCalculator.calculateEarnedAmount(
            dayStatus = DayStatus.ABSENT,
            overtimeHours = 0.0,
            dailyRate = 800.0,
            overtimeHourlyRate = 150.0
        )
        assertEquals(0.0, absentNoOt, 0.001)
    }

    @Test
    fun buildMonthlyReport_aggregatesDaysOvertimePaymentsAndBalances() {
        val workers = listOf(
            Worker(
                id = "w1",
                userId = "u1",
                name = "Mahesh",
                role = "Mason",
                dailyRate = 800.0,
                overtimeHourlyRate = 150.0,
                status = WorkerStatus.ACTIVE.name
            ),
            Worker(
                id = "w2",
                userId = "u1",
                name = "Raju",
                role = "Helper",
                dailyRate = 600.0,
                overtimeHourlyRate = 100.0,
                status = WorkerStatus.ACTIVE.name
            )
        )

        val attendance = listOf(
            AttendanceRecord(
                id = "w1_2026-11-01",
                userId = "u1",
                workerId = "w1",
                workerName = "Mahesh",
                dateKey = "2026-11-01",
                monthKey = "2026-11",
                dayStatus = DayStatus.PRESENT.name,
                dayFraction = 1.0,
                overtimeHours = 2.0,
                dailyRateSnapshot = 800.0,
                overtimeRateSnapshot = 150.0,
                earnedAmount = 1100.0
            ),
            AttendanceRecord(
                id = "w1_2026-11-02",
                userId = "u1",
                workerId = "w1",
                workerName = "Mahesh",
                dateKey = "2026-11-02",
                monthKey = "2026-11",
                dayStatus = DayStatus.HALF_DAY.name,
                dayFraction = 0.5,
                overtimeHours = 0.0,
                dailyRateSnapshot = 800.0,
                overtimeRateSnapshot = 150.0,
                earnedAmount = 400.0
            ),
            // Prior month record to verify cumulative balance vs monthly balance
            AttendanceRecord(
                id = "w1_2026-10-30",
                userId = "u1",
                workerId = "w1",
                workerName = "Mahesh",
                dateKey = "2026-10-30",
                monthKey = "2026-10",
                dayStatus = DayStatus.PRESENT.name,
                dayFraction = 1.0,
                overtimeHours = 0.0,
                dailyRateSnapshot = 800.0,
                overtimeRateSnapshot = 150.0,
                earnedAmount = 800.0
            )
        )

        val payments = listOf(
            PaymentRecord(
                id = "p1",
                userId = "u1",
                workerId = "w1",
                workerName = "Mahesh",
                dateKey = "2026-11-02",
                monthKey = "2026-11",
                amount = 500.0,
                paymentType = PaymentType.ADVANCE.name,
                paymentMethod = PaymentMethod.UPI.name
            )
        )

        val report = WageReportCalculator.buildMonthlyReport(
            monthKey = "2026-11",
            workers = workers,
            allAttendance = attendance,
            allPayments = payments
        )

        assertEquals(1, report.totalWorkersWorked)
        assertEquals(1, report.totalFullDays)
        assertEquals(1, report.totalHalfDays)
        assertEquals(1.5, report.totalDayUnits, 0.001)
        assertEquals(2.0, report.totalOvertimeHours, 0.001)
        assertEquals(1200.0, report.totalBaseEarned, 0.001)
        assertEquals(300.0, report.totalOvertimeEarned, 0.001)
        assertEquals(1500.0, report.totalGrossEarned, 0.001)
        assertEquals(500.0, report.totalPaid, 0.001)
        assertEquals(1000.0, report.totalMonthlyBalance, 0.001)

        val mahesh = report.workerSummaries.first { it.workerId == "w1" }
        assertEquals(1000.0, mahesh.monthlyBalance, 0.001)
        assertEquals(1800.0, mahesh.cumulativeBalance, 0.001)
    }
}
