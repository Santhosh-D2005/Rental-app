package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nearbyDataStore: DataStore<Preferences> by preferencesDataStore(name = "basera_nearby_prefs")

data class NearbyPrefsSnapshot(
    val radiusKm: Int = PropertyFilter.DEFAULT_RADIUS_KM,
    val alertsEnabled: Boolean = true,
    val notifiedPropertyIds: Set<String> = emptySet(),
    val readAlertIds: Set<String> = emptySet()
)

class NearbyPreferences(private val context: Context, private val uid: String) {
    private val keyRadius = intPreferencesKey("radius_km_$uid")
    private val keyAlertsEnabled = booleanPreferencesKey("alerts_enabled_$uid")
    private val keyNotified = stringSetPreferencesKey("notified_ids_$uid")
    private val keyRead = stringSetPreferencesKey("read_ids_$uid")

    val snapshotFlow: Flow<NearbyPrefsSnapshot> = context.nearbyDataStore.data.map { prefs ->
        NearbyPrefsSnapshot(
            radiusKm = (prefs[keyRadius] ?: PropertyFilter.DEFAULT_RADIUS_KM)
                .coerceIn(PropertyFilter.MIN_RADIUS_KM, PropertyFilter.MAX_RADIUS_KM),
            alertsEnabled = prefs[keyAlertsEnabled] ?: true,
            notifiedPropertyIds = prefs[keyNotified] ?: emptySet(),
            readAlertIds = prefs[keyRead] ?: emptySet()
        )
    }

    suspend fun setRadiusKm(km: Int) {
        val clamped = km.coerceIn(PropertyFilter.MIN_RADIUS_KM, PropertyFilter.MAX_RADIUS_KM)
        context.nearbyDataStore.edit { prefs ->
            prefs[keyRadius] = clamped
        }
    }

    suspend fun setAlertsEnabled(enabled: Boolean) {
        context.nearbyDataStore.edit { prefs ->
            prefs[keyAlertsEnabled] = enabled
        }
    }

    suspend fun markNotified(propertyIds: Set<String>) {
        if (propertyIds.isEmpty()) return
        context.nearbyDataStore.edit { prefs ->
            val current = prefs[keyNotified] ?: emptySet()
            prefs[keyNotified] = current + propertyIds
        }
    }

    suspend fun markRead(propertyIds: Set<String>) {
        if (propertyIds.isEmpty()) return
        context.nearbyDataStore.edit { prefs ->
            val current = prefs[keyRead] ?: emptySet()
            prefs[keyRead] = current + propertyIds
        }
    }

    suspend fun clearAll() {
        context.nearbyDataStore.edit { prefs ->
            prefs.remove(keyRadius)
            prefs.remove(keyAlertsEnabled)
            prefs.remove(keyNotified)
            prefs.remove(keyRead)
        }
    }
}
