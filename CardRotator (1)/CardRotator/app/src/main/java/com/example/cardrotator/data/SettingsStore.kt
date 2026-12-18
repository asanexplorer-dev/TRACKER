package com.example.cardrotator.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class Settings(
    val regenerate: Boolean = false,
    val autoAdvance: Boolean = false,
    val autoAdvanceSeconds: Int = 15,
    /** Cards that have never been scanned jump to the front of the queue. */
    val newFirst: Boolean = false,
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val regenerate = booleanPreferencesKey("regenerate")
        val autoAdvance = booleanPreferencesKey("auto_advance")
        val autoAdvanceSeconds = intPreferencesKey("auto_advance_seconds")
        val newFirst = booleanPreferencesKey("new_first")
    }

    val flow: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            regenerate = p[Keys.regenerate] ?: false,
            autoAdvance = p[Keys.autoAdvance] ?: false,
            autoAdvanceSeconds = p[Keys.autoAdvanceSeconds] ?: 15,
            newFirst = p[Keys.newFirst] ?: false,
        )
    }

    suspend fun setRegenerate(v: Boolean) { context.dataStore.edit { it[Keys.regenerate] = v } }
    suspend fun setAutoAdvance(v: Boolean) { context.dataStore.edit { it[Keys.autoAdvance] = v } }
    suspend fun setAutoAdvanceSeconds(v: Int) { context.dataStore.edit { it[Keys.autoAdvanceSeconds] = v } }
    suspend fun setNewFirst(v: Boolean) { context.dataStore.edit { it[Keys.newFirst] = v } }
}
