package com.petebuilds.dualsimmonitor.data

import android.content.Context
import android.content.SharedPreferences
import com.petebuilds.dualsimmonitor.model.Overrides

/** All settings live in app-private SharedPreferences. Nothing leaves the device. */
class Settings(context: Context) : Overrides {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Whether the persistent notification service should run. On by default. */
    var monitoringEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ENABLED, value).apply()

    override fun nameFor(storageKey: String): String? = prefs.getString(NAME + storageKey, null)

    override fun badgeFor(storageKey: String): Char? =
        prefs.getString(BADGE + storageKey, null)?.firstOrNull()

    /** Blank [name] or [badge] clears that override and restores the automatic value. */
    fun setOverrides(storageKey: String, name: String, badge: String) {
        prefs.edit().apply {
            if (name.isBlank()) remove(NAME + storageKey) else putString(NAME + storageKey, name.trim().take(MAX_NAME))
            if (badge.isBlank()) remove(BADGE + storageKey) else putString(BADGE + storageKey, badge.trim().take(1).uppercase())
        }.apply()
    }

    companion object {
        const val MAX_NAME = 24
        private const val FILE = "settings"
        private const val KEY_ENABLED = "monitoring_enabled"
        private const val NAME = "name:"
        private const val BADGE = "badge:"
    }
}
