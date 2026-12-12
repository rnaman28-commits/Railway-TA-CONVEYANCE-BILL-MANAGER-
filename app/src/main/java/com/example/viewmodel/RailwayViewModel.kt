package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityLog
import com.example.data.BillFormatters
import com.example.data.BreakdownEntry
import com.example.data.ConveyanceEntry
import com.example.data.DEFAULT_NSZ_ROUTES
import com.example.data.DepotRateList
import com.example.data.DepotRoute
import com.example.data.DiaryEntry
import com.example.data.EmployeeProfile
import com.example.data.LocalPreferencesManager
import com.example.data.LocalPrefsState
import com.example.data.OcrAndExportHelper
import com.example.data.PayLevelTier
import com.example.data.RailwayRepository
import com.example.data.TaEntry
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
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

data class RailwayUiSnapshot(
    val profile: EmployeeProfile = EmployeeProfile(),
    val taEntries: List<TaEntry> = emptyList(),
    val breakdownEntries: List<BreakdownEntry> = emptyList(),
    val convEntries: List<ConveyanceEntry> = emptyList(),
    val depotLists: List<DepotRateList> = emptyList(),
    val diaryEntries: List<DiaryEntry> = emptyList(),
    val activityLogs: List<ActivityLog> = emptyList(),
    val prefs: LocalPrefsState = LocalPrefsState()
) {
    val activeMonth: String get() = prefs.activeMonth
    val monthTaEntries: List<TaEntry> get() = taEntries.filter { it.month == activeMonth }
    val monthBreakdownEntries: List<BreakdownEntry> get() = breakdownEntries.filter { it.month == activeMonth }
    val monthConvEntries: List<ConveyanceEntry> get() = convEntries.filter { it.month == activeMonth }

    val effectiveDepots: List<DepotRateList>
        get() = depotLists.ifEmpty {
            listOf(
                DepotRateList(
                    id = "NSZ_DEFAULT",
                    userId = profile.userId,
                    title = "NSZ Rate List (Default)",
                    baseFrom = "NSZ",
                    routes = DEFAULT_NSZ_ROUTES
                )
            )
        }

    val activeDepot: DepotRateList
        get() = effectiveDepots.firstOrNull { it.id == profile.activeDepotId }
            ?: effectiveDepots.first()

    val monthTaGrandTotal: Double
        get() {
            val rate = if (profile.dailyRate > 0) profile.dailyRate else 625.0
            val taSum = monthTaEntries.sumOf { rate * it.slab }
            val bdSum = monthBreakdownEntries.sumOf { if (it.amount > 0) it.amount else rate }
            return taSum + bdSum
        }

    val monthConvGrandTotal: Double
        get() = monthConvEntries.sumOf { it.amount * if (it.includeReturn) 2 else 1 }
}

class RailwayViewModel(
    private val repository: RailwayRepository,
    private val localPrefs: LocalPreferencesManager,
    val currentUserId: String,
    userDisplayName: String?
) : ViewModel() {

    private val _toastFlow = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastFlow: SharedFlow<String> = _toastFlow.asSharedFlow()

    private val _ocrExtractedText = MutableStateFlow("")
    val ocrExtractedText: StateFlow<String> = _ocrExtractedText.asStateFlow()

    private val _isScanningOcr = MutableStateFlow(false)
    val isScanningOcr: StateFlow<Boolean> = _isScanningOcr.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultsInitialized(userDisplayName)
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreErrors(label: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }

    private val profileFlow = repository.observeProfile(currentUserId)
        .map { it ?: EmployeeProfile(userId = currentUserId) }
        .unwrapFirestoreErrors("profile")

    private val taFlow = repository.observeTaEntries(currentUserId).unwrapFirestoreErrors("taEntries")
    private val bdFlow = repository.observeBreakdownEntries(currentUserId).unwrapFirestoreErrors("breakdownEntries")
    private val convFlow = repository.observeConveyanceEntries(currentUserId).unwrapFirestoreErrors("conveyanceEntries")
    private val depotFlow = repository.observeDepotLists(currentUserId).unwrapFirestoreErrors("depotLists")
    private val diaryFlow = repository.observeDiaryEntries(currentUserId).unwrapFirestoreErrors("diaryEntries")
    private val logsFlow = repository.observeActivityLogs(currentUserId).unwrapFirestoreErrors("activityLogs")

    private val corePart1 = combine(profileFlow, taFlow, bdFlow, convFlow) { p, t, b, c ->
        listOf(p, t, b, c)
    }

    private val corePart2 = combine(depotFlow, diaryFlow, logsFlow, localPrefs.prefsFlow) { d, di, l, prefs ->
        Quad(d, di, l, prefs)
    }

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<UiState<RailwayUiSnapshot>> = combine(corePart1, corePart2) { p1, p2 ->
        val pState = p1[0] as UiState<EmployeeProfile>
        val tState = p1[1] as UiState<List<TaEntry>>
        val bState = p1[2] as UiState<List<BreakdownEntry>>
        val cState = p1[3] as UiState<List<ConveyanceEntry>>
        val dState = p2.first
        val diState = p2.second
        val lState = p2.third
        val prefs = p2.fourth

        val firstError = listOf(pState, tState, bState, cState, dState, diState, lState)
            .filterIsInstance<UiState.Error>()
            .firstOrNull()
        if (firstError != null) {
            return@combine UiState.Error(firstError.message)
        }

        if (pState is UiState.Loading && tState is UiState.Loading) {
            return@combine UiState.Loading
        }

        val profile = (pState as? UiState.Success)?.data ?: EmployeeProfile(userId = currentUserId)
        val ta = (tState as? UiState.Success)?.data ?: emptyList()
        val bd = (bState as? UiState.Success)?.data ?: emptyList()
        val conv = (cState as? UiState.Success)?.data ?: emptyList()
        val depots = (dState as? UiState.Success)?.data ?: emptyList()
        val diary = (diState as? UiState.Success)?.data ?: emptyList()
        val logs = (lState as? UiState.Success)?.data ?: emptyList()

        UiState.Success(
            RailwayUiSnapshot(
                profile = profile,
                taEntries = ta,
                breakdownEntries = bd,
                convEntries = conv,
                depotLists = depots,
                diaryEntries = diary,
                activityLogs = logs,
                prefs = prefs
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    private fun currentSnapshot(): RailwayUiSnapshot =
        (uiState.value as? UiState.Success)?.data ?: RailwayUiSnapshot()

    fun emitToast(msg: String) {
        _toastFlow.tryEmit(msg)
    }

    // ==================== MONTH, SHIFT, PIN, LOCAL PHOTOS ====================

    fun setActiveMonth(month: String) {
        if (month.length != 7) return
        viewModelScope.launch {
            localPrefs.setActiveMonth(month)
            emitToast("Month: ${BillFormatters.formatMonthName(month)}")
        }
    }

    fun setFareShift(shift: String) {
        viewModelScope.launch { localPrefs.setFareShift(shift) }
    }

    fun setAppPin(pin: String) {
        viewModelScope.launch {
            localPrefs.setAppPin(pin)
            repository.logActivity(if (pin.isEmpty()) "App PIN disabled" else "4-Digit App PIN enabled")
            emitToast(if (pin.isEmpty()) "App Lock disabled" else "4-Digit App Lock enabled!")
        }
    }

    fun saveProfilePhotoPath(path: String) {
        viewModelScope.launch {
            localPrefs.setProfilePhotoPath(path)
            emitToast("Profile photo updated!")
        }
    }

    fun saveDepotChartPhotoPath(depotId: String, path: String) {
        viewModelScope.launch {
            localPrefs.setDepotChartPhotoPath(depotId, path)
            emitToast(if (path.isBlank()) "Rate chart photo removed" else "Rate chart photo saved!")
        }
    }

    fun saveScannedBillPhotoPath(path: String) {
        viewModelScope.launch {
            localPrefs.setScannedBillPhotoPath(path)
            _ocrExtractedText.value = ""
            if (path.isNotBlank()) {
                repository.logActivity("Scanned bill photo for Print Preview")
                emitToast("Photo ready for OCR or Print Preview!")
            }
        }
    }

    fun updateOcrTextManual(text: String) {
        _ocrExtractedText.value = text
    }

    // ==================== PROFILE & PAY LEVEL ====================

    fun saveProfile(profile: EmployeeProfile) {
        viewModelScope.launch {
            val snap = currentSnapshot()
            val result = repository.saveProfile(profile.copy(userId = currentUserId))
            if (result.isSuccess) {
                repository.updatePayLevelAndRecalculate(
                    payLevel = profile.payLevel,
                    dailyRate = profile.dailyRate,
                    monthEntries = snap.monthTaEntries,
                    monthBreakdowns = snap.monthBreakdownEntries
                )
                repository.logActivity("Updated Profile: ${profile.name.ifBlank { "Employee" }}")
                emitToast("Profile saved!")
            } else {
                emitToast(result.exceptionOrNull()?.message ?: "Failed to save profile")
            }
        }
    }

    fun resetProfileClean() {
        viewModelScope.launch {
            localPrefs.setProfilePhotoPath("")
            val clean = EmployeeProfile(
                userId = currentUserId,
                payLevel = "L1-5",
                dailyRate = 625.0,
                payScale = "Level-4 / 2400/-",
                branch = "TRD",
                activeDepotId = currentSnapshot().profile.activeDepotId
            )
            val res = repository.saveProfile(clean)
            if (res.isSuccess) {
                repository.logActivity("Cleared profile for fresh setup")
                emitToast("Profile cleared! Enter fresh details.")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Failed to clear profile")
            }
        }
    }

    fun updatePayLevelQuick(level: PayLevelTier, customRate: Double? = null) {
        viewModelScope.launch {
            val snap = currentSnapshot()
            val rate = customRate ?: level.defaultRate
            val res = repository.updatePayLevelAndRecalculate(
                payLevel = level.code,
                dailyRate = rate,
                monthEntries = snap.monthTaEntries,
                monthBreakdowns = snap.monthBreakdownEntries
            )
            if (res.isSuccess) {
                emitToast("${level.label} selected (₹${rate.toInt()}/day)")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Failed to update rate")
            }
        }
    }

    // ==================== TA & BREAKDOWN ====================

    fun addTaEntry(
        date: String,
        km: String,
        slab: Double,
        purpose: String,
        outTrain: String,
        outDep: String,
        outArr: String,
        outFrom: String,
        outTo: String,
        retTrain: String,
        retDep: String,
        retArr: String,
        retFrom: String,
        retTo: String
    ) {
        val cleanFrom = outFrom.trim().uppercase()
        val cleanTo = outTo.trim().uppercase()
        if (date.length != 10 || cleanFrom.isBlank() || cleanTo.isBlank()) {
            emitToast("Date, From, and To stations are required!")
            return
        }
        val snap = currentSnapshot()
        val rate = if (snap.profile.dailyRate > 0) snap.profile.dailyRate else 625.0
        val cleanOutTrain = outTrain.trim().uppercase()
        val entry = TaEntry(
            userId = currentUserId,
            month = date.take(7),
            date = date,
            km = km.trim(),
            slab = slab,
            percent = (slab * 100).toLong(),
            purpose = purpose.trim().uppercase(),
            amount = rate * slab,
            outTrain = cleanOutTrain,
            outDep = outDep.trim(),
            outArr = outArr.trim(),
            outFrom = cleanFrom,
            outTo = cleanTo,
            retTrain = retTrain.trim().uppercase().ifBlank { cleanOutTrain },
            retDep = retDep.trim(),
            retArr = retArr.trim(),
            retFrom = retFrom.trim().uppercase().ifBlank { cleanTo },
            retTo = retTo.trim().uppercase().ifBlank { cleanFrom }
        )
        viewModelScope.launch {
            val res = repository.addTaEntry(entry)
            if (res.isSuccess) {
                if (entry.month != snap.activeMonth) localPrefs.setActiveMonth(entry.month)
                repository.logActivity("Added TA Journey (${entry.date}: $cleanFrom → $cleanTo)")
                emitToast("TA Journey added!")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Failed to add TA entry")
            }
        }
    }

    fun deleteTaEntry(id: String) {
        viewModelScope.launch {
            val res = repository.deleteTaEntry(id)
            if (res.isSuccess) {
                repository.logActivity("Deleted a TA Journey entry")
                emitToast("TA entry deleted")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Failed to delete entry")
            }
        }
    }

    fun addBreakdownEntry(
        date: String,
        time: String,
        vehicle: String,
        place: String,
        purpose: String
    ) {
        val cleanPlace = place.trim().uppercase()
        val cleanPurpose = purpose.trim().uppercase()
        if (date.length != 10 || cleanPlace.isBlank() || cleanPurpose.isBlank()) {
            emitToast("Breakdown Date, Place, and Purpose are required!")
            return
        }
        val snap = currentSnapshot()
        val rate = if (snap.profile.dailyRate > 0) snap.profile.dailyRate else 625.0
        val entry = BreakdownEntry(
            userId = currentUserId,
            month = date.take(7),
            date = date,
            time = time.trim(),
            vehicle = vehicle.trim().uppercase().ifBlank { "B/D" },
            place = cleanPlace,
            purpose = cleanPurpose,
            amount = rate
        )
        viewModelScope.launch {
            val res = repository.addBreakdownEntry(entry)
            if (res.isSuccess) {
                repository.logActivity("Added Breakdown (${entry.date}: $cleanPlace)")
                emitToast("Breakdown entry added!")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Failed to add breakdown")
            }
        }
    }

    fun deleteBreakdownEntry(id: String) {
        viewModelScope.launch {
            val res = repository.deleteBreakdownEntry(id)
            if (res.isSuccess) {
                repository.logActivity("Deleted a Breakdown entry")
                emitToast("Breakdown removed")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Failed to delete breakdown")
            }
        }
    }

    // ==================== CONVEYANCE & DEPOT RATE LISTS ====================

    fun addConveyanceEntry(
        date: String,
        fromStn: String,
        toStn: String,
        mode: String,
        km: String,
        amount: Double,
        purpose: String,
        includeReturn: Boolean
    ) {
        val cleanFrom = fromStn.trim().uppercase()
        val cleanTo = toStn.trim().uppercase()
        if (date.length != 10 || cleanFrom.isBlank() || cleanTo.isBlank() || amount <= 0.0) {
            emitToast("Date, From, To, and Fare are required!")
            return
        }
        val entry = ConveyanceEntry(
            userId = currentUserId,
            month = date.take(7),
            date = date,
            fromStn = cleanFrom,
            toStn = cleanTo,
            mode = mode.ifBlank { "Bus" },
            km = km.trim(),
            amount = amount,
            purpose = purpose.trim().ifBlank { "OHE कार्य हेतु" },
            includeReturn = includeReturn
        )
        viewModelScope.launch {
            val res = repository.addConveyanceEntry(entry)
            if (res.isSuccess) {
                repository.logActivity("Added Conveyance (${entry.date}: $cleanFrom ↔ $cleanTo)")
                emitToast("Conveyance entry added!")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Failed to add conveyance")
            }
        }
    }

    fun deleteConveyanceEntry(id: String) {
        viewModelScope.launch {
            val res = repository.deleteConveyanceEntry(id)
            if (res.isSuccess) {
                repository.logActivity("Deleted a Conveyance entry")
                emitToast("Conveyance entry removed")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Failed to delete entry")
            }
        }
    }

    fun selectActiveDepot(depotId: String) {
        viewModelScope.launch {
            val res = repository.updateActiveDepot(depotId)
            if (res.isSuccess) {
                val title = currentSnapshot().effectiveDepots.firstOrNull { it.id == depotId }?.title ?: "Rate List"
                emitToast("Selected: $title")
            }
        }
    }

    fun createDepotList(title: String, baseFrom: String) {
        viewModelScope.launch {
            val res = repository.createDepotList(title, baseFrom)
            if (res.isSuccess) {
                repository.logActivity("Created Depot Rate List: $title")
                emitToast("Created \"$title\"!")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Failed to create rate list")
            }
        }
    }

    fun deleteDepotList(depotId: String) {
        viewModelScope.launch {
            val res = repository.deleteDepotList(depotId)
            if (res.isSuccess) {
                localPrefs.setDepotChartPhotoPath(depotId, "")
                repository.logActivity("Deleted Depot Rate List")
                emitToast("Rate list deleted")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Cannot delete default list")
            }
        }
    }

    fun addSingleRouteToActiveDepot(from: String, to: String, km: Long, day: Long, night: Long) {
        val depot = currentSnapshot().activeDepot
        val cleanTo = to.trim().uppercase()
        if (cleanTo.isBlank() || day <= 0L) {
            emitToast("To Station and Day Fare (₹) are required!")
            return
        }
        val cleanFrom = from.trim().uppercase().ifBlank { depot.baseFrom }
        val updated = depot.routes + DepotRoute(
            from = cleanFrom,
            to = cleanTo,
            km = km.coerceAtLeast(0L),
            day = day,
            night = if (night > 0L) night else day
        )
        viewModelScope.launch {
            val res = repository.updateDepotRoutes(depot.id, updated)
            if (res.isSuccess) {
                emitToast("$cleanFrom → $cleanTo added!")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Failed to add route")
            }
        }
    }

    fun importBulkRoutesToActiveDepot(rawText: String) {
        val depot = currentSnapshot().activeDepot
        val parsed = OcrAndExportHelper.parseRateRoutesFromText(rawText, depot.baseFrom)
        if (parsed.isEmpty()) {
            emitToast("No valid routes found. Format: CHQ STN, 22, 70, 90")
            return
        }
        val updated = (depot.routes + parsed).take(150)
        viewModelScope.launch {
            val res = repository.updateDepotRoutes(depot.id, updated)
            if (res.isSuccess) {
                emitToast("${parsed.size} stations imported to ${depot.title}!")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Import failed")
            }
        }
    }

    fun deleteRouteFromActiveDepot(index: Int) {
        val depot = currentSnapshot().activeDepot
        if (index !in depot.routes.indices) return
        val updated = depot.routes.toMutableList().apply { removeAt(index) }
        viewModelScope.launch {
            val res = repository.updateDepotRoutes(depot.id, updated)
            if (res.isSuccess) emitToast("Station removed")
        }
    }

    fun scanDepotRateChartOcr(filePath: String) {
        viewModelScope.launch {
            _isScanningOcr.value = true
            val res = OcrAndExportHelper.recognizeTextFromFile(filePath)
            _isScanningOcr.value = false
            res.onSuccess { text ->
                importBulkRoutesToActiveDepot(text)
            }.onFailure { err ->
                emitToast(err.message ?: "OCR scan failed")
            }
        }
    }

    // ==================== DUTY DIARY & PHOTO SCAN ====================

    fun addDiaryEntry(date: String, tag: String, location: String, note: String) {
        if (date.length != 10 || note.trim().isBlank()) {
            emitToast("Date and Diary Note are required!")
            return
        }
        viewModelScope.launch {
            val res = repository.addDiaryEntry(
                DiaryEntry(
                    userId = currentUserId,
                    date = date,
                    tag = tag,
                    location = location.trim(),
                    note = note.trim()
                )
            )
            if (res.isSuccess) {
                repository.logActivity("Added Diary entry ($date)")
                emitToast("Diary note saved!")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Failed to save note")
            }
        }
    }

    fun deleteDiaryEntry(id: String) {
        viewModelScope.launch {
            val res = repository.deleteDiaryEntry(id)
            if (res.isSuccess) {
                repository.logActivity("Deleted a Diary entry")
                emitToast("Diary entry removed")
            }
        }
    }

    fun runBillPhotoOcr(filePath: String) {
        viewModelScope.launch {
            _isScanningOcr.value = true
            val res = OcrAndExportHelper.recognizeTextFromFile(filePath)
            _isScanningOcr.value = false
            res.onSuccess { text ->
                _ocrExtractedText.value = text
                emitToast(if (text.isBlank()) "No readable text found; you can still print the photo directly." else "Text extracted! Review and import to TA Bill.")
            }.onFailure { err ->
                emitToast(err.message ?: "OCR scan failed")
            }
        }
    }

    fun importOcrTextToTa(rawText: String, onImported: () -> Unit) {
        val snap = currentSnapshot()
        val rate = if (snap.profile.dailyRate > 0) snap.profile.dailyRate else 625.0
        val rows = OcrAndExportHelper.parseScannedTaRows(
            rawText = rawText,
            activeMonth = snap.activeMonth,
            dailyRate = rate,
            hqFallback = snap.profile.hq
        )
        if (rows.isEmpty()) {
            emitToast("Nothing to import")
            return
        }
        viewModelScope.launch {
            var ok = 0
            rows.forEach { row ->
                if (repository.addTaEntry(row).isSuccess) ok++
            }
            repository.logActivity("Imported $ok scanned rows to TA Bill")
            emitToast("$ok entries added to TA Bill!")
            onImported()
        }
    }

    // ==================== HISTORY, CLEAR MONTH & BACKUP ====================

    fun clearActivityLogs() {
        viewModelScope.launch {
            val res = repository.clearActivityLogs(currentSnapshot().activityLogs)
            if (res.isSuccess) emitToast("History log cleared")
        }
    }

    fun clearSelectedMonthData() {
        val snap = currentSnapshot()
        viewModelScope.launch {
            val res = repository.clearMonthEntries(
                taEntries = snap.monthTaEntries,
                breakdownEntries = snap.monthBreakdownEntries,
                convEntries = snap.monthConvEntries
            )
            if (res.isSuccess) {
                repository.logActivity("Cleared month data (${snap.activeMonth})")
                emitToast("Cleared ${snap.activeMonth} entries")
            } else {
                emitToast(res.exceptionOrNull()?.message ?: "Failed to clear month")
            }
        }
    }

    fun importBackupJson(jsonString: String) {
        viewModelScope.launch {
            val res = repository.importBackupJson(jsonString)
            res.onSuccess { count ->
                repository.logActivity("Restored JSON backup ($count records)")
                emitToast("Backup restored ($count records)!")
            }.onFailure { err ->
                emitToast(err.message ?: "Invalid backup JSON file")
            }
        }
    }

    fun logPrintOrShare(action: String) {
        viewModelScope.launch { repository.logActivity(action) }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private companion object {
        const val TAG = "RailwayVM"
    }
}
