package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fido_savings_prefs")

data class SessionState(
    val userId: String? = null,
    val userPhone: String? = null,
    val jwtToken: String? = null,
    val activeGroupId: String? = null,
    val backendBaseUrl: String = "http://10.0.2.2:5080/",
    val isOfflineSimulated: Boolean = false,
    val lastSyncTimestamp: Long = 0L,
    val pendingOtpPhone: String? = null,
    val pendingOtpCode: String? = null
)

class SessionPreferences(private val context: Context) {

    private object Keys {
        val USER_ID = stringPreferencesKey("user_id")
        val USER_PHONE = stringPreferencesKey("user_phone")
        val JWT_TOKEN = stringPreferencesKey("jwt_token")
        val ACTIVE_GROUP_ID = stringPreferencesKey("active_group_id")
        val BACKEND_BASE_URL = stringPreferencesKey("backend_base_url")
        val OFFLINE_SIMULATED = booleanPreferencesKey("offline_simulated")
        val LAST_SYNC_TS = longPreferencesKey("last_sync_ts")
        val PENDING_OTP_PHONE = stringPreferencesKey("pending_otp_phone")
        val PENDING_OTP_CODE = stringPreferencesKey("pending_otp_code")
    }

    val sessionFlow: Flow<SessionState> = context.dataStore.data.map { prefs ->
        SessionState(
            userId = prefs[Keys.USER_ID],
            userPhone = prefs[Keys.USER_PHONE],
            jwtToken = prefs[Keys.JWT_TOKEN],
            activeGroupId = prefs[Keys.ACTIVE_GROUP_ID],
            backendBaseUrl = prefs[Keys.BACKEND_BASE_URL] ?: "http://10.0.2.2:5080/",
            isOfflineSimulated = prefs[Keys.OFFLINE_SIMULATED] ?: false,
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_TS] ?: 0L,
            pendingOtpPhone = prefs[Keys.PENDING_OTP_PHONE],
            pendingOtpCode = prefs[Keys.PENDING_OTP_CODE]
        )
    }

    suspend fun current(): SessionState = sessionFlow.first()

    suspend fun saveAuthSession(userId: String, phone: String, token: String, activeGroupId: String?) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_ID] = userId
            prefs[Keys.USER_PHONE] = phone
            prefs[Keys.JWT_TOKEN] = token
            if (activeGroupId != null) {
                prefs[Keys.ACTIVE_GROUP_ID] = activeGroupId
            }
        }
    }

    suspend fun setActiveGroupId(groupId: String?) {
        context.dataStore.edit { prefs ->
            if (groupId == null) prefs.remove(Keys.ACTIVE_GROUP_ID)
            else prefs[Keys.ACTIVE_GROUP_ID] = groupId
        }
    }

    suspend fun setBackendUrl(url: String) {
        val normalized = if (url.endsWith("/")) url else "$url/"
        context.dataStore.edit { prefs ->
            prefs[Keys.BACKEND_BASE_URL] = normalized
        }
    }

    suspend fun setOfflineSimulated(offline: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.OFFLINE_SIMULATED] = offline
        }
    }

    suspend fun setLastSyncTimestamp(ts: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TS] = ts
        }
    }

    suspend fun setPendingOtp(phone: String?, code: String?) {
        context.dataStore.edit { prefs ->
            if (phone == null) prefs.remove(Keys.PENDING_OTP_PHONE) else prefs[Keys.PENDING_OTP_PHONE] = phone
            if (code == null) prefs.remove(Keys.PENDING_OTP_CODE) else prefs[Keys.PENDING_OTP_CODE] = code
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USER_PHONE)
            prefs.remove(Keys.JWT_TOKEN)
            prefs.remove(Keys.ACTIVE_GROUP_ID)
            prefs.remove(Keys.PENDING_OTP_PHONE)
            prefs.remove(Keys.PENDING_OTP_CODE)
        }
    }
}
