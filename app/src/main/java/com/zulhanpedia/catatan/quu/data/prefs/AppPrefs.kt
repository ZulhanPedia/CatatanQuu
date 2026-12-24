package com.zulhanpedia.catatan.quu.data.prefs

import android.content.Context
import java.security.MessageDigest

class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("catatanquu_prefs", Context.MODE_PRIVATE)

    var isDarkMode: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DARK_MODE, value).apply()

    var isAppLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_LOCK_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_LOCK_ENABLED, value).apply()

    var isBiometricEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, value).apply()

    var lastBackupTime: String
        get() = prefs.getString(KEY_LAST_BACKUP_TIME, "Belum pernah") ?: "Belum pernah"
        set(value) = prefs.edit().putString(KEY_LAST_BACKUP_TIME, value).apply()

    var googleAccountEmail: String?
        get() = prefs.getString(KEY_GOOGLE_EMAIL, null)
        set(value) = prefs.edit().putString(KEY_GOOGLE_EMAIL, value).apply()

    var widgetNoteId: Long
        get() = prefs.getLong(KEY_WIDGET_NOTE_ID, 0L)
        set(value) = prefs.edit().putLong(KEY_WIDGET_NOTE_ID, value).apply()

    fun setPin(pin: String) {
        prefs.edit().putString(KEY_PIN_HASH, sha256(pin)).apply()
    }

    fun hasPin(): Boolean = !prefs.getString(KEY_PIN_HASH, null).isNullOrEmpty()

    fun verifyPin(pin: String): Boolean {
        val saved = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return saved == sha256(pin)
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_HASH)
            .putBoolean(KEY_LOCK_ENABLED, false)
            .putBoolean(KEY_BIOMETRIC_ENABLED, false)
            .apply()
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_LOCK_ENABLED = "lock_enabled"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_LAST_BACKUP_TIME = "last_backup_time"
        private const val KEY_GOOGLE_EMAIL = "google_account_email"
        private const val KEY_WIDGET_NOTE_ID = "widget_note_id"
    }
}
