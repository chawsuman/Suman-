package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.DateUtils
import com.example.domain.WageReportCalculator
import com.example.model.AttendanceRecord
import com.example.model.DayStatus
import com.example.model.PaymentMethod
import com.example.model.PaymentRecord
import com.example.model.PaymentType
import com.example.model.UserPreferences
import com.example.model.Worker
import com.example.model.WorkerStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class WageLedgerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user operation." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun workersCol(uid: String) = userDoc(uid).collection("workers")
    private fun attendanceCol(uid: String) = userDoc(uid).collection("attendance")
    private fun paymentsCol(uid: String) = userDoc(uid).collection("payments")

    fun observePreferences(userId: String): Flow<UserPreferences> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: UserPreferences(userId = uid)
                    } else {
                        UserPreferences(userId = uid)
                    }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun savePreferences(
        userId: String,
        currencySymbol: String,
        standardShiftHours: Long,
        defaultOtMultiplier: Double,
        businessName: String?
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val cleanCurrency = currencySymbol.trim().take(5).ifEmpty { "₹" }
            val cleanHours = standardShiftHours.coerceIn(1L, 24L)
            val cleanMult = defaultOtMultiplier.coerceIn(0.5, 5.0)
            val cleanBiz = businessName?.trim()?.take(60)

            val ref = userDoc(uid)
            docPath = ref.path
            val exists = ref.get().await().exists()

            if (exists) {
                val updates = mutableMapOf<String, Any>(
                    "currencySymbol" to cleanCurrency,
                    "standardShiftHours" to cleanHours,
                    "defaultOtMultiplier" to cleanMult,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanBiz.isNullOrEmpty()) {
                    updates["businessName"] = FieldValue.delete()
                } else {
                    updates["businessName"] = cleanBiz
                }
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "currencySymbol" to cleanCurrency,
                    "standardShiftHours" to cleanHours,
                    "defaultOtMultiplier" to cleanMult,
                    "businessName" to cleanBiz?.ifEmpty { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeWorkers(userId: String): Flow<List<Worker>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/workers"
        emitAll(
            workersCol(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Worker::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<Worker> { it.workerStatus != WorkerStatus.ACTIVE }
                            .thenBy { it.name.lowercase() }
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveWorker(
        userId: String,
        workerId: String?,
        name: String,
        role: String,
        phone: String?,
        dailyRate: Double,
        overtimeHourlyRate: Double,
        status: WorkerStatus
    ): Result<Unit> {
        var docPath = "users/$userId/workers"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(60)
            val cleanRole = role.trim().take(40)
            val cleanPhone = phone?.trim()?.take(20)
            require(cleanName.isNotEmpty()) { "Worker name cannot be empty." }
            require(cleanRole.isNotEmpty()) { "Worker role cannot be empty." }
            require(dailyRate > 0.0 && dailyRate <= 1_000_000.0) { "Daily rate must be positive." }
            require(overtimeHourlyRate >= 0.0 && overtimeHourlyRate <= 100_000.0) { "Invalid overtime rate." }

            if (workerId.isNullOrBlank()) {
                val ref = workersCol(uid).document()
                docPath = ref.path
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "name" to cleanName,
                    "role" to cleanRole,
                    "phone" to cleanPhone?.ifEmpty { null },
                    "dailyRate" to WageReportCalculator.roundTwoDecimals(dailyRate),
                    "overtimeHourlyRate" to WageReportCalculator.roundTwoDecimals(overtimeHourlyRate),
                    "status" to status.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                ref.set(payload).await()
            } else {
                val ref = workersCol(uid).document(workerId)
                docPath = ref.path
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "role" to cleanRole,
                    "dailyRate" to WageReportCalculator.roundTwoDecimals(dailyRate),
                    "overtimeHourlyRate" to WageReportCalculator.roundTwoDecimals(overtimeHourlyRate),
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPhone.isNullOrEmpty()) {
                    updates["phone"] = FieldValue.delete()
                } else {
                    updates["phone"] = cleanPhone
                }
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (workerId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun updateWorkerStatus(userId: String, workerId: String, status: WorkerStatus): Result<Unit> {
        var docPath = "users/$userId/workers/$workerId"
        return try {
            val uid = requireUserId(userId)
            require(workerId.isNotBlank()) { "Worker ID is required." }
            val ref = workersCol(uid).document(workerId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWorker(userId: String, workerId: String): Result<Unit> {
        var docPath = "users/$userId/workers/$workerId"
        return try {
            val uid = requireUserId(userId)
            require(workerId.isNotBlank()) { "Worker ID is required." }
            val ref = workersCol(uid).document(workerId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeAllAttendance(userId: String): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/attendance"
        emitAll(
            attendanceCol(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateKey }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun upsertAttendance(
        userId: String,
        worker: Worker,
        dateKey: String,
        dayStatus: DayStatus,
        overtimeHours: Double,
        note: String?
    ): Result<Unit> {
        val recordId = "${worker.id}_$dateKey"
        var docPath = "users/$userId/attendance/$recordId"
        return try {
            val uid = requireUserId(userId)
            require(worker.id.isNotBlank()) { "Worker ID is required." }
            val cleanOt = overtimeHours.coerceIn(0.0, 16.0)
            val cleanNote = note?.trim()?.take(200)
            val monthKey = DateUtils.monthKeyFromDate(dateKey)
            val earned = WageReportCalculator.calculateEarnedAmount(
                dayStatus = dayStatus,
                overtimeHours = cleanOt,
                dailyRate = worker.dailyRate,
                overtimeHourlyRate = worker.overtimeHourlyRate
            )

            val ref = attendanceCol(uid).document(recordId)
            docPath = ref.path
            val existingSnap = ref.get().await()

            if (existingSnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "workerName" to worker.name.trim().take(60),
                    "dayStatus" to dayStatus.name,
                    "dayFraction" to dayStatus.fraction,
                    "overtimeHours" to WageReportCalculator.roundTwoDecimals(cleanOt),
                    "dailyRateSnapshot" to worker.dailyRate,
                    "overtimeRateSnapshot" to worker.overtimeHourlyRate,
                    "earnedAmount" to earned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNote.isNullOrEmpty()) {
                    updates["note"] = FieldValue.delete()
                } else {
                    updates["note"] = cleanNote
                }
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "workerId" to worker.id,
                    "workerName" to worker.name.trim().take(60),
                    "dateKey" to dateKey,
                    "monthKey" to monthKey,
                    "dayStatus" to dayStatus.name,
                    "dayFraction" to dayStatus.fraction,
                    "overtimeHours" to WageReportCalculator.roundTwoDecimals(cleanOt),
                    "dailyRateSnapshot" to worker.dailyRate,
                    "overtimeRateSnapshot" to worker.overtimeHourlyRate,
                    "earnedAmount" to earned,
                    "note" to cleanNote?.ifEmpty { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markWorkersPresentBatch(
        userId: String,
        workers: List<Worker>,
        existingRecordIds: Set<String>,
        dateKey: String
    ): Result<Int> {
        val path = "users/$userId/attendance"
        return try {
            val uid = requireUserId(userId)
            val targets = workers.filter {
                it.workerStatus == WorkerStatus.ACTIVE && "${it.id}_$dateKey" !in existingRecordIds
            }
            if (targets.isEmpty()) return Result.success(0)

            val monthKey = DateUtils.monthKeyFromDate(dateKey)
            targets.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { worker ->
                    val recordId = "${worker.id}_$dateKey"
                    val ref = attendanceCol(uid).document(recordId)
                    val earned = WageReportCalculator.calculateEarnedAmount(
                        dayStatus = DayStatus.PRESENT,
                        overtimeHours = 0.0,
                        dailyRate = worker.dailyRate,
                        overtimeHourlyRate = worker.overtimeHourlyRate
                    )
                    val payload = mapOf<String, Any>(
                        "userId" to uid,
                        "workerId" to worker.id,
                        "workerName" to worker.name.trim().take(60),
                        "dateKey" to dateKey,
                        "monthKey" to monthKey,
                        "dayStatus" to DayStatus.PRESENT.name,
                        "dayFraction" to DayStatus.PRESENT.fraction,
                        "overtimeHours" to 0.0,
                        "dailyRateSnapshot" to worker.dailyRate,
                        "overtimeRateSnapshot" to worker.overtimeHourlyRate,
                        "earnedAmount" to earned,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(ref, payload)
                }
                batch.commit().await()
            }
            Result.success(targets.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAttendance(userId: String, recordId: String): Result<Unit> {
        var docPath = "users/$userId/attendance/$recordId"
        return try {
            val uid = requireUserId(userId)
            require(recordId.isNotBlank()) { "Record ID is required." }
            val ref = attendanceCol(uid).document(recordId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeAllPayments(userId: String): Flow<List<PaymentRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/payments"
        emitAll(
            paymentsCol(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaymentRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateKey }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun savePayment(
        userId: String,
        paymentId: String?,
        worker: Worker,
        dateKey: String,
        amount: Double,
        paymentType: PaymentType,
        paymentMethod: PaymentMethod,
        note: String?
    ): Result<Unit> {
        var docPath = "users/$userId/payments"
        return try {
            val uid = requireUserId(userId)
            require(worker.id.isNotBlank()) { "Worker ID is required." }
            require(amount > 0.0 && amount <= 10_000_000.0) { "Amount must be greater than zero." }
            val monthKey = DateUtils.monthKeyFromDate(dateKey)
            val cleanNote = note?.trim()?.take(200)
            val cleanAmount = WageReportCalculator.roundTwoDecimals(amount)

            if (paymentId.isNullOrBlank()) {
                val ref = paymentsCol(uid).document()
                docPath = ref.path
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "workerId" to worker.id,
                    "workerName" to worker.name.trim().take(60),
                    "dateKey" to dateKey,
                    "monthKey" to monthKey,
                    "amount" to cleanAmount,
                    "paymentType" to paymentType.name,
                    "paymentMethod" to paymentMethod.name,
                    "note" to cleanNote?.ifEmpty { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                ref.set(payload).await()
            } else {
                val ref = paymentsCol(uid).document(paymentId)
                docPath = ref.path
                val updates = mutableMapOf<String, Any>(
                    "workerName" to worker.name.trim().take(60),
                    "dateKey" to dateKey,
                    "monthKey" to monthKey,
                    "amount" to cleanAmount,
                    "paymentType" to paymentType.name,
                    "paymentMethod" to paymentMethod.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNote.isNullOrEmpty()) {
                    updates["note"] = FieldValue.delete()
                } else {
                    updates["note"] = cleanNote
                }
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (paymentId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deletePayment(userId: String, paymentId: String): Result<Unit> {
        var docPath = "users/$userId/payments/$paymentId"
        return try {
            val uid = requireUserId(userId)
            require(paymentId.isNotBlank()) { "Payment ID is required." }
            val ref = paymentsCol(uid).document(paymentId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun handleFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
