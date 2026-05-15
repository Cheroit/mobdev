package io.github.mobdev

import android.content.Context
import androidx.core.content.edit

class SessionStore(context: Context) {
    private val preferences = context.getSharedPreferences("chat_session", Context.MODE_PRIVATE)

    fun read(): SavedSession? {
        val name = preferences.getString(KEY_NAME, null)?.takeIf { it.isNotBlank() } ?: return null
        val password = preferences.getString(KEY_PASSWORD, null) ?: return null
        val token = preferences.getString(KEY_TOKEN, null)
        return SavedSession(name, password, token)
    }

    fun save(session: SavedSession) {
        preferences.edit {
            putString(KEY_NAME, session.name)
            putString(KEY_PASSWORD, session.password)
            putString(KEY_TOKEN, session.token)
        }
    }

    fun clearToken() {
        preferences.edit { remove(KEY_TOKEN) }
    }

    fun clearAll() {
        preferences.edit { clear() }
    }

    private companion object {
        const val KEY_NAME = "name"
        const val KEY_PASSWORD = "password"
        const val KEY_TOKEN = "token"
    }
}
