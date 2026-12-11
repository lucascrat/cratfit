package com.fitcrat.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Guarda tokens e o usuário em armazenamento privado do app (não vai para backup: allowBackup=false). */
class TokenStore(context: Context, private val json: Json) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("fitcrat_auth", Context.MODE_PRIVATE)

    var accessToken: String?
        get() = prefs.getString(KEY_ACCESS, null)
        private set(v) = prefs.edit().putString(KEY_ACCESS, v).apply()

    var refreshToken: String?
        get() = prefs.getString(KEY_REFRESH, null)
        private set(v) = prefs.edit().putString(KEY_REFRESH, v).apply()

    fun saveTokens(access: String, refresh: String) {
        prefs.edit().putString(KEY_ACCESS, access).putString(KEY_REFRESH, refresh).apply()
    }

    fun saveUser(user: User) {
        prefs.edit().putString(KEY_USER, json.encodeToString(user)).apply()
    }

    fun loadUser(): User? = prefs.getString(KEY_USER, null)?.let {
        runCatching { json.decodeFromString<User>(it) }.getOrNull()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_USER = "user"
    }
}
