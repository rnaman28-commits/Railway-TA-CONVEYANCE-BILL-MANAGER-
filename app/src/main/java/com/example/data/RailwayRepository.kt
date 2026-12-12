package com.example.data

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
import org.json.JSONArray
import org.json.JSONObject

class RailwayRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) {
            "User must be signed in with Google before accessing Firestore."
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.handleStreamError(uid: String, path: String, op: OperationType): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // ==================== REAL-TIME OBSERVERS ====================

    fun observeProfile(userId: String): Flow<EmployeeProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Mismatched user scope." }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            EmployeeProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .handleStreamError(uid, path, OperationType.GET)
        )
    }

    fun observeTaEntries(userId: String): Flow<List<TaEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/taEntries"
        emitAll(
            userDoc(uid).collection("taEntries").snapshots()
                .map { snap ->
                    snap.toObjects(TaEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.date }
                }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    fun observeBreakdownEntries(userId: String): Flow<List<BreakdownEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/breakdownEntries"
        emitAll(
            userDoc(uid).collection("breakdownEntries").snapshots()
                .map { snap ->
                    snap.toObjects(BreakdownEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.date }
                }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    fun observeConveyanceEntries(userId: String): Flow<List<ConveyanceEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/conveyanceEntries"
        emitAll(
            userDoc(uid).collection("conveyanceEntries").snapshots()
                .map { snap ->
                    snap.toObjects(ConveyanceEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.date }
                }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    fun observeDepotLists(userId: String): Flow<List<DepotRateList>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/depotLists"
        emitAll(
            userDoc(uid).collection("depotLists").snapshots()
                .map { snap ->
                    snap.toObjects(DepotRateList::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { if (it.id == "NSZ_DEFAULT") "" else it.title.lowercase() }
                }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    fun observeDiaryEntries(userId: String): Flow<List<DiaryEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/diaryEntries"
        emitAll(
            userDoc(uid).collection("diaryEntries").snapshots()
                .map { snap ->
                    snap.toObjects(DiaryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.date }
                }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    fun observeActivityLogs(userId: String): Flow<List<ActivityLog>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/activityLogs"
        emitAll(
            userDoc(uid).collection("activityLogs").snapshots()
                .map { snap ->
                    snap.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                        .take(80)
                }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    // ==================== INITIALIZATION & PROFILE ====================

    suspend fun ensureDefaultsInitialized(displayName: String?): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val profileSnap = userDoc(uid).get().await()
            if (!profileSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to (displayName?.take(120) ?: ""),
                    "nameHindi" to "",
                    "desig" to "",
                    "empid" to "",
                    "payLevel" to "L1-5",
                    "dailyRate" to 625.0,
                    "basicPay" to "",
                    "payScale" to "Level-4 / 2400/-",
                    "branch" to "TRD",
                    "hq" to "",
                    "division" to "",
                    "activeDepotId" to "NSZ_DEFAULT",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDoc(uid).set(payload).await()
            }

            val defaultDepotRef = userDoc(uid).collection("depotLists").document("NSZ_DEFAULT")
            path = defaultDepotRef.path
            val depotSnap = defaultDepotRef.get().await()
            if (!depotSnap.exists()) {
                val depotPayload = mapOf(
                    "userId" to uid,
                    "title" to "NSZ Rate List (Default)",
                    "baseFrom" to "NSZ",
                    "routes" to DEFAULT_NSZ_ROUTES.map { it.toMap() },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                defaultDepotRef.set(depotPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProfile(profile: EmployeeProfile): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val cleanLevel = PayLevelTier.fromCode(profile.payLevel).code
            val cleanRate = profile.dailyRate.coerceIn(0.0, 50000.0)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "name" to profile.name.take(120),
                        "nameHindi" to profile.nameHindi.take(120),
                        "desig" to profile.desig.take(120),
                        "empid" to profile.empid.take(64),
                        "payLevel" to cleanLevel,
                        "dailyRate" to cleanRate,
                        "basicPay" to profile.basicPay.take(32),
                        "payScale" to profile.payScale.take(64),
                        "branch" to profile.branch.take(64),
                        "hq" to profile.hq.take(120),
                        "division" to profile.division.take(120),
                        "activeDepotId" to profile.activeDepotId.take(128).ifBlank { "NSZ_DEFAULT" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "name" to profile.name.take(120),
                        "nameHindi" to profile.nameHindi.take(120),
                        "desig" to profile.desig.take(120),
                        "empid" to profile.empid.take(64),
                        "payLevel" to cleanLevel,
                        "dailyRate" to cleanRate,
                        "basicPay" to profile.basicPay.take(32),
                        "payScale" to profile.payScale.take(64),
                        "branch" to profile.branch.take(64),
                        "hq" to profile.hq.take(120),
                        "division" to profile.division.take(120),
                        "activeDepotId" to profile.activeDepotId.take(128).ifBlank { "NSZ_DEFAULT" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateActiveDepot(depotId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "activeDepotId" to depotId.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePayLevelAndRecalculate(
        payLevel: String,
        dailyRate: Double,
        monthEntries: List<TaEntry>,
        monthBreakdowns: List<BreakdownEntry>
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanLevel = PayLevelTier.fromCode(payLevel).code
            val cleanRate = dailyRate.coerceIn(0.0, 50000.0)
            val batch = db.batch()
            val profileRef = userDoc(uid)
            path = profileRef.path
            batch.update(
                profileRef,
                mapOf(
                    "payLevel" to cleanLevel,
                    "dailyRate" to cleanRate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            monthEntries.forEach { entry ->
                if (entry.id.isNotBlank()) {
                    val ref = userDoc(uid).collection("taEntries").document(entry.id)
                    batch.update(
                        ref,
                        mapOf(
                            "amount" to (cleanRate * entry.slab).coerceIn(0.0, 100000.0),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            monthBreakdowns.forEach { bd ->
                if (bd.id.isNotBlank()) {
                    val ref = userDoc(uid).collection("breakdownEntries").document(bd.id)
                    batch.update(
                        ref,
                        mapOf(
                            "amount" to cleanRate.coerceIn(0.0, 100000.0),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== TA ENTRIES ====================

    suspend fun addTaEntry(entry: TaEntry): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/taEntries"
        return try {
            val uid = requireUserId()
            require(entry.outFrom.isNotBlank() && entry.outTo.isNotBlank()) { "From and To stations are required." }
            require(entry.date.length == 10 && entry.month.length == 7) { "Invalid date or month format." }
            val ref = userDoc(uid).collection("taEntries").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "month" to entry.month,
                "date" to entry.date,
                "km" to entry.km.take(16),
                "slab" to entry.slab.coerceIn(0.0, 1.0),
                "percent" to entry.percent.coerceIn(0L, 100L),
                "purpose" to entry.purpose.take(250),
                "amount" to entry.amount.coerceIn(0.0, 100000.0),
                "outTrain" to entry.outTrain.take(64),
                "outDep" to entry.outDep.take(16),
                "outArr" to entry.outArr.take(16),
                "outFrom" to entry.outFrom.take(64),
                "outTo" to entry.outTo.take(64),
                "retTrain" to entry.retTrain.take(64),
                "retDep" to entry.retDep.take(16),
                "retArr" to entry.retArr.take(16),
                "retFrom" to entry.retFrom.take(64),
                "retTo" to entry.retTo.take(64),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTaEntry(entryId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/taEntries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank())
            val ref = userDoc(uid).collection("taEntries").document(entryId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== BREAKDOWN ENTRIES ====================

    suspend fun addBreakdownEntry(entry: BreakdownEntry): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/breakdownEntries"
        return try {
            val uid = requireUserId()
            require(entry.place.isNotBlank() && entry.purpose.isNotBlank()) { "Place and Purpose are required." }
            require(entry.date.length == 10 && entry.month.length == 7) { "Invalid date or month format." }
            val ref = userDoc(uid).collection("breakdownEntries").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "month" to entry.month,
                "date" to entry.date,
                "time" to entry.time.take(16),
                "vehicle" to entry.vehicle.take(64),
                "place" to entry.place.take(120),
                "purpose" to entry.purpose.take(250),
                "amount" to entry.amount.coerceIn(0.0, 100000.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBreakdownEntry(entryId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/breakdownEntries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank())
            val ref = userDoc(uid).collection("breakdownEntries").document(entryId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== CONVEYANCE ENTRIES ====================

    suspend fun addConveyanceEntry(entry: ConveyanceEntry): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conveyanceEntries"
        return try {
            val uid = requireUserId()
            require(entry.fromStn.isNotBlank() && entry.toStn.isNotBlank()) { "From and To stations are required." }
            require(entry.amount > 0.0) { "Fare must be greater than zero." }
            require(entry.date.length == 10 && entry.month.length == 7) { "Invalid date or month format." }
            val ref = userDoc(uid).collection("conveyanceEntries").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "month" to entry.month,
                "date" to entry.date,
                "fromStn" to entry.fromStn.take(64),
                "toStn" to entry.toStn.take(64),
                "mode" to entry.mode.take(48).ifBlank { "Bus" },
                "km" to entry.km.take(16),
                "amount" to entry.amount.coerceIn(0.01, 100000.0),
                "purpose" to entry.purpose.take(200),
                "includeReturn" to entry.includeReturn,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConveyanceEntry(entryId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conveyanceEntries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank())
            val ref = userDoc(uid).collection("conveyanceEntries").document(entryId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== DEPOT RATE LISTS ====================

    suspend fun createDepotList(title: String, baseFrom: String): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/depotLists"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            val cleanBase = baseFrom.trim().uppercase().take(32).ifBlank { "STN" }
            require(cleanTitle.isNotBlank()) { "Depot title is required." }
            val depotId = "DEPOT_${System.currentTimeMillis()}"
            val ref = userDoc(uid).collection("depotLists").document(depotId)
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "baseFrom" to cleanBase,
                "routes" to emptyList<Map<String, Any>>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            userDoc(uid).update(
                mapOf("activeDepotId" to depotId, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(depotId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDepotRoutes(depotId: String, routes: List<DepotRoute>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/depotLists/$depotId"
        return try {
            val uid = requireUserId()
            require(depotId.isNotBlank())
            val bounded = routes.take(150).map { it.toMap() }
            val ref = userDoc(uid).collection("depotLists").document(depotId)
            path = ref.path
            ref.update(
                mapOf(
                    "routes" to bounded,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDepotList(depotId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/depotLists/$depotId"
        return try {
            val uid = requireUserId()
            require(depotId.isNotBlank() && depotId != "NSZ_DEFAULT") { "Default NSZ list cannot be deleted." }
            val ref = userDoc(uid).collection("depotLists").document(depotId)
            path = ref.path
            ref.delete().await()
            userDoc(uid).update(
                mapOf("activeDepotId" to "NSZ_DEFAULT", "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== DUTY DIARY ====================

    suspend fun addDiaryEntry(entry: DiaryEntry): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/diaryEntries"
        return try {
            val uid = requireUserId()
            require(entry.date.length == 10 && entry.note.isNotBlank()) { "Date and Note are required." }
            val ref = userDoc(uid).collection("diaryEntries").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "date" to entry.date,
                "tag" to DiaryTag.fromCode(entry.tag).code,
                "location" to entry.location.take(120),
                "note" to entry.note.take(2000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDiaryEntry(entryId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/diaryEntries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank())
            val ref = userDoc(uid).collection("diaryEntries").document(entryId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== ACTIVITY LOGS ====================

    suspend fun logActivity(text: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/activityLogs"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(300)
            if (cleanText.isBlank()) return Result.success(Unit)
            val ref = userDoc(uid).collection("activityLogs").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearActivityLogs(logs: List<ActivityLog>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/activityLogs"
        return try {
            val uid = requireUserId()
            path = "users/$uid/activityLogs"
            val batch = db.batch()
            logs.filter { it.id.isNotBlank() }.forEach { log ->
                batch.delete(userDoc(uid).collection("activityLogs").document(log.id))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== CLEAR MONTH & JSON BACKUP ====================

    suspend fun clearMonthEntries(
        taEntries: List<TaEntry>,
        breakdownEntries: List<BreakdownEntry>,
        convEntries: List<ConveyanceEntry>
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val batch = db.batch()
            taEntries.filter { it.id.isNotBlank() }.forEach {
                batch.delete(userDoc(uid).collection("taEntries").document(it.id))
            }
            breakdownEntries.filter { it.id.isNotBlank() }.forEach {
                batch.delete(userDoc(uid).collection("breakdownEntries").document(it.id))
            }
            convEntries.filter { it.id.isNotBlank() }.forEach {
                batch.delete(userDoc(uid).collection("conveyanceEntries").document(it.id))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun importBackupJson(jsonString: String): Result<Int> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val root = JSONObject(jsonString)
            var importedCount = 0

            // Profile
            root.optJSONObject("profile")?.let { p ->
                val rateVal = p.optString("rate", p.optDouble("dailyRate", 625.0).toString()).toDoubleOrNull() ?: 625.0
                saveProfile(
                    EmployeeProfile(
                        userId = uid,
                        name = p.optString("name", ""),
                        nameHindi = p.optString("nameHindi", ""),
                        desig = p.optString("desig", ""),
                        empid = p.optString("empid", ""),
                        payLevel = p.optString("payLevel", PayLevelTier.detectFromRate(rateVal).code),
                        dailyRate = rateVal,
                        basicPay = p.optString("basic", p.optString("basicPay", "")),
                        payScale = p.optString("payScale", "Level-4 / 2400/-"),
                        branch = p.optString("branch", "TRD"),
                        hq = p.optString("hq", ""),
                        division = p.optString("division", ""),
                        activeDepotId = root.optString("activeDepotId", "NSZ_DEFAULT")
                    )
                )
            }

            // Records (compatible with both HTML web export format and native Android export)
            root.optJSONObject("records")?.let { recordsObj ->
                val keys = recordsObj.keys()
                while (keys.hasNext()) {
                    val monthKey = keys.next()
                    if (monthKey.length != 7) continue
                    val rec = recordsObj.optJSONObject(monthKey) ?: continue
                    val taArr = rec.optJSONArray("ta") ?: JSONArray()
                    for (i in 0 until taArr.length()) {
                        val item = taArr.optJSONObject(i) ?: continue
                        val o = item.optJSONArray("o")
                        val r = item.optJSONArray("r")
                        val outFrom = item.optString("outFrom", o?.optString(3) ?: "").ifBlank { "HQ" }
                        val outTo = item.optString("outTo", o?.optString(4) ?: "").ifBlank { "OUT" }
                        addTaEntry(
                            TaEntry(
                                month = monthKey,
                                date = item.optString("date", "$monthKey-01"),
                                km = item.optString("km", ""),
                                slab = item.optDouble("slab", 0.7),
                                percent = item.optLong("percent", 70L),
                                purpose = item.optString("purpose", ""),
                                amount = item.optDouble("amount", 0.0),
                                outTrain = item.optString("outTrain", o?.optString(0) ?: ""),
                                outDep = item.optString("outDep", o?.optString(1) ?: ""),
                                outArr = item.optString("outArr", o?.optString(2) ?: ""),
                                outFrom = outFrom,
                                outTo = outTo,
                                retTrain = item.optString("retTrain", r?.optString(0) ?: ""),
                                retDep = item.optString("retDep", r?.optString(1) ?: ""),
                                retArr = item.optString("retArr", r?.optString(2) ?: ""),
                                retFrom = item.optString("retFrom", r?.optString(3) ?: outTo),
                                retTo = item.optString("retTo", r?.optString(4) ?: outFrom)
                            )
                        )
                        importedCount++
                    }
                    val bdArr = rec.optJSONArray("breakdown") ?: JSONArray()
                    for (i in 0 until bdArr.length()) {
                        val b = bdArr.optJSONObject(i) ?: continue
                        val place = b.optString("place", "").ifBlank { "SITE" }
                        val purpose = b.optString("purpose", "").ifBlank { "BREAKDOWN" }
                        addBreakdownEntry(
                            BreakdownEntry(
                                month = monthKey,
                                date = b.optString("date", "$monthKey-01"),
                                time = b.optString("time", ""),
                                vehicle = b.optString("vehicle", "B/D"),
                                place = place,
                                purpose = purpose,
                                amount = b.optDouble("amount", 625.0)
                            )
                        )
                        importedCount++
                    }
                    val convArr = rec.optJSONArray("conv") ?: JSONArray()
                    for (i in 0 until convArr.length()) {
                        val c = convArr.optJSONObject(i) ?: continue
                        val amt = c.optDouble("amount", 0.0)
                        if (amt <= 0.0) continue
                        addConveyanceEntry(
                            ConveyanceEntry(
                                month = monthKey,
                                date = c.optString("date", "$monthKey-01"),
                                fromStn = c.optString("from", c.optString("fromStn", "NSZ")).ifBlank { "NSZ" },
                                toStn = c.optString("to", c.optString("toStn", "STN")).ifBlank { "STN" },
                                mode = c.optString("mode", "Bus"),
                                km = c.optString("km", ""),
                                amount = amt,
                                purpose = c.optString("purpose", "OHE कार्य हेतु"),
                                includeReturn = c.optBoolean("includeReturn", true)
                            )
                        )
                        importedCount++
                    }
                }
            }

            // Diary entries
            val diaryArr = root.optJSONArray("diaryEntries") ?: JSONArray()
            for (i in 0 until diaryArr.length()) {
                val d = diaryArr.optJSONObject(i) ?: continue
                val note = d.optString("note", "")
                val date = d.optString("date", "")
                if (note.isNotBlank() && date.length == 10) {
                    addDiaryEntry(
                        DiaryEntry(
                            date = date,
                            tag = d.optString("tag", "GENERAL"),
                            location = d.optString("location", ""),
                            note = note
                        )
                    )
                    importedCount++
                }
            }
            Result.success(importedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
