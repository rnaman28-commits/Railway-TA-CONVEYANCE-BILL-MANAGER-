package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PayLevelTier(val code: String, val label: String, val defaultRate: Double) {
    L1_5("L1-5", "Level 1–5", 625.0),
    L6_8("L6-8", "Level 6–8", 1000.0),
    L9_11("L9-11", "Level 9–11", 1125.0),
    L12_13("L12-13", "Level 12–13", 1250.0),
    L14_PLUS("L14+", "Level 14+", 1500.0),
    CUSTOM("CUSTOM", "Custom", 625.0);

    companion object {
        fun fromCode(code: String?): PayLevelTier =
            entries.firstOrNull { it.code == code } ?: L1_5

        fun detectFromRate(rate: Double): PayLevelTier = when (rate.toInt()) {
            625 -> L1_5
            1000 -> L6_8
            1125 -> L9_11
            1250 -> L12_13
            1500 -> L14_PLUS
            else -> CUSTOM
        }
    }
}

enum class DiaryTag(val code: String, val displayLabel: String) {
    GENERAL("GENERAL", "General / Maintenance"),
    BREAKDOWN("BREAKDOWN", "Breakdown / Tower Wagon"),
    NIGHT("NIGHT", "Night Duty"),
    LEAVE("LEAVE", "Rest / Leave"),
    OTHER("OTHER", "Other Note");

    companion object {
        fun fromCode(code: String?): DiaryTag =
            entries.firstOrNull { it.code == code } ?: GENERAL
    }
}

@Keep
@IgnoreExtraProperties
data class EmployeeProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val nameHindi: String = "",
    val desig: String = "",
    val empid: String = "",
    val payLevel: String = "L1-5",
    val dailyRate: Double = 625.0,
    val basicPay: String = "",
    val payScale: String = "Level-4 / 2400/-",
    val branch: String = "TRD",
    val hq: String = "",
    val division: String = "",
    val activeDepotId: String = "NSZ_DEFAULT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val month: String = "",
    val date: String = "",
    val km: String = "",
    val slab: Double = 0.7,
    val percent: Long = 70L,
    val purpose: String = "",
    val amount: Double = 0.0,
    val outTrain: String = "",
    val outDep: String = "",
    val outArr: String = "",
    val outFrom: String = "",
    val outTo: String = "",
    val retTrain: String = "",
    val retDep: String = "",
    val retArr: String = "",
    val retFrom: String = "",
    val retTo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BreakdownEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val month: String = "",
    val date: String = "",
    val time: String = "",
    val vehicle: String = "",
    val place: String = "",
    val purpose: String = "",
    val amount: Double = 625.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConveyanceEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val month: String = "",
    val date: String = "",
    val fromStn: String = "",
    val toStn: String = "",
    val mode: String = "Bus",
    val km: String = "",
    val amount: Double = 0.0,
    val purpose: String = "OHE कार्य हेतु",
    val includeReturn: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DepotRoute(
    val from: String = "NSZ",
    val to: String = "",
    val km: Long = 0L,
    val day: Long = 0L,
    val night: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "from" to from,
        "to" to to,
        "km" to km,
        "day" to day,
        "night" to night
    )
}

@Keep
@IgnoreExtraProperties
data class DepotRateList(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val baseFrom: String = "NSZ",
    val routes: List<DepotRoute> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DiaryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val tag: String = "GENERAL",
    val location: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

val DEFAULT_NSZ_ROUTES: List<DepotRoute> = listOf(
    DepotRoute("NSZ", "CHOPRA", 6, 40, 50),
    DepotRoute("NSZ", "SUW STN", 13, 50, 60),
    DepotRoute("NSZ", "BVB IBH", 18, 60, 70),
    DepotRoute("NSZ", "BVB STN", 20, 70, 80),
    DepotRoute("NSZ", "DWG SP", 30, 90, 110),
    DepotRoute("NSZ", "DWG STN", 30, 90, 110),
    DepotRoute("NSZ", "BPL SP", 5, 40, 50),
    DepotRoute("NSZ", "SHRN STN", 12, 50, 60),
    DepotRoute("NSZ", "RKMP", 10, 50, 50),
    DepotRoute("NSZ", "MSO STN", 20, 70, 80),
    DepotRoute("NSZ", "MSO SP", 22, 80, 80),
    DepotRoute("NSZ", "MDDP", 28, 90, 100),
    DepotRoute("NSZ", "ITY", 35, 90, 110),
    DepotRoute("NSZ", "ODG STN", 41, 90, 110),
    DepotRoute("NSZ", "UMARIYA", 40, 90, 110),
    DepotRoute("NSZ", "BKA IBH", 42, 100, 120),
    DepotRoute("NSZ", "BKA STN", 52, 100, 130),
    DepotRoute("NSZ", "CHQ STN", 62, 120, 130),
    DepotRoute("NSZ", "MIG STN", 70, 120, 130),
    DepotRoute("NSZ", "BNI STN", 70, 120, 130),
    DepotRoute("NSZ", "BNI IBH", 75, 120, 130),
    DepotRoute("NSZ", "BQE STN", 23, 80, 100),
    DepotRoute("NSZ", "LC 256", 13, 60, 60),
    DepotRoute("NSZ", "BKA SSP", 45, 100, 100),
    DepotRoute("NSZ", "ODG TSS", 38, 90, 90)
)
