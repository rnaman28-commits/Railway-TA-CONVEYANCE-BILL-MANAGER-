package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.railwayPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "railway_ta_local_prefs"
)

data class LocalPrefsState(
    val activeMonth: String = currentYearMonth(),
    val fareShift: String = "DAY",
    val appPin: String = "",
    val profilePhotoPath: String = "",
    val scannedBillPhotoPath: String = "",
    val depotChartPaths: Map<String, String> = emptyMap()
)

fun currentYearMonth(): String =
    SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

fun currentIsoDate(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

class LocalPreferencesManager(private val context: Context) {

    private object Keys {
        val ACTIVE_MONTH = stringPreferencesKey("active_month")
        val FARE_SHIFT = stringPreferencesKey("fare_shift")
        val APP_PIN = stringPreferencesKey("app_pin")
        val PROFILE_PHOTO = stringPreferencesKey("profile_photo_path")
        val SCANNED_BILL_PHOTO = stringPreferencesKey("scanned_bill_photo_path")
        val DEPOT_CHART_PREFIX = "depot_chart_"
    }

    val prefsFlow: Flow<LocalPrefsState> = context.railwayPrefsDataStore.data.map { prefs ->
        val depotCharts = mutableMapOf<String, String>()
        prefs.asMap().forEach { (key, value) ->
            if (key.name.startsWith(Keys.DEPOT_CHART_PREFIX) && value is String && value.isNotBlank()) {
                depotCharts[key.name.removePrefix(Keys.DEPOT_CHART_PREFIX)] = value
            }
        }
        LocalPrefsState(
            activeMonth = prefs[Keys.ACTIVE_MONTH] ?: currentYearMonth(),
            fareShift = prefs[Keys.FARE_SHIFT] ?: "DAY",
            appPin = prefs[Keys.APP_PIN] ?: "",
            profilePhotoPath = prefs[Keys.PROFILE_PHOTO] ?: "",
            scannedBillPhotoPath = prefs[Keys.SCANNED_BILL_PHOTO] ?: "",
            depotChartPaths = depotCharts
        )
    }

    suspend fun setActiveMonth(month: String) {
        context.railwayPrefsDataStore.edit { it[Keys.ACTIVE_MONTH] = month }
    }

    suspend fun setFareShift(shift: String) {
        context.railwayPrefsDataStore.edit { it[Keys.FARE_SHIFT] = shift }
    }

    suspend fun setAppPin(pin: String) {
        context.railwayPrefsDataStore.edit { it[Keys.APP_PIN] = pin }
    }

    suspend fun setProfilePhotoPath(path: String) {
        context.railwayPrefsDataStore.edit { it[Keys.PROFILE_PHOTO] = path }
    }

    suspend fun setScannedBillPhotoPath(path: String) {
        context.railwayPrefsDataStore.edit { it[Keys.SCANNED_BILL_PHOTO] = path }
    }

    suspend fun setDepotChartPhotoPath(depotId: String, path: String) {
        val key = stringPreferencesKey(Keys.DEPOT_CHART_PREFIX + depotId)
        context.railwayPrefsDataStore.edit {
            if (path.isBlank()) it.remove(key) else it[key] = path
        }
    }
}
