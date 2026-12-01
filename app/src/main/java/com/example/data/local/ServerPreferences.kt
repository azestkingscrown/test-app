package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ServerConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.serverDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "urimoim_server_prefs",
)

class ServerPreferences(private val context: Context) {

    private object Keys {
        val SERVER_BASE_URL = stringPreferencesKey("server_base_url")
        val GROUP_ID = stringPreferencesKey("group_id")
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val MY_DISPLAY_NAME = stringPreferencesKey("my_display_name")
        val MY_PHONE_NUMBER = stringPreferencesKey("my_phone_number")
        val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
    }

    val configFlow: Flow<ServerConfig> = context.serverDataStore.data.map { prefs ->
        ServerConfig(
            serverBaseUrl = prefs[Keys.SERVER_BASE_URL] ?: "",
            groupId = prefs[Keys.GROUP_ID] ?: "my-circle",
            authToken = prefs[Keys.AUTH_TOKEN] ?: "",
            myDisplayName = prefs[Keys.MY_DISPLAY_NAME] ?: "나",
            myPhoneNumber = prefs[Keys.MY_PHONE_NUMBER] ?: "",
            lastSyncedAt = prefs[Keys.LAST_SYNCED_AT] ?: 0L,
        )
    }

    suspend fun getConfigOnce(): ServerConfig = configFlow.first()

    suspend fun saveConfig(
        serverBaseUrl: String,
        groupId: String,
        authToken: String,
        myDisplayName: String,
        myPhoneNumber: String,
    ) {
        context.serverDataStore.edit { prefs ->
            prefs[Keys.SERVER_BASE_URL] = serverBaseUrl.trim()
            prefs[Keys.GROUP_ID] = groupId.trim().ifEmpty { "my-circle" }
            prefs[Keys.AUTH_TOKEN] = authToken.trim()
            prefs[Keys.MY_DISPLAY_NAME] = myDisplayName.trim().ifEmpty { "나" }
            prefs[Keys.MY_PHONE_NUMBER] = myPhoneNumber.trim()
        }
    }

    suspend fun updateLastSyncedAt(timestamp: Long) {
        context.serverDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNCED_AT] = timestamp
        }
    }
}
