package com.saiful.vipremote.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.saiful.vipremote.data.model.TurnConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "saiful_vip_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val TURN_URL = stringPreferencesKey("turn_url")
        val TURN_USERNAME = stringPreferencesKey("turn_username")
        val TURN_CREDENTIAL = stringPreferencesKey("turn_credential")
        val USE_CUSTOM_TURN = booleanPreferencesKey("use_custom_turn")
    }

    val turnConfigFlow: Flow<TurnConfig> = context.settingsDataStore.data.map { prefs ->
        TurnConfig(
            turnUrl = prefs[Keys.TURN_URL].orEmpty(),
            turnUsername = prefs[Keys.TURN_USERNAME].orEmpty(),
            turnCredential = prefs[Keys.TURN_CREDENTIAL].orEmpty(),
            useCustomTurn = prefs[Keys.USE_CUSTOM_TURN] ?: false
        )
    }

    suspend fun saveTurnConfig(config: TurnConfig) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.TURN_URL] = config.turnUrl.trim()
            prefs[Keys.TURN_USERNAME] = config.turnUsername.trim()
            prefs[Keys.TURN_CREDENTIAL] = config.turnCredential
            prefs[Keys.USE_CUSTOM_TURN] = config.useCustomTurn
        }
    }

    suspend fun clearTurnConfig() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(Keys.TURN_URL)
            prefs.remove(Keys.TURN_USERNAME)
            prefs.remove(Keys.TURN_CREDENTIAL)
            prefs[Keys.USE_CUSTOM_TURN] = false
        }
    }
}
