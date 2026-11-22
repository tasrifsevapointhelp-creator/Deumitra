package com.tasrif.duemitra

import android.content.Context

/** All settings and the login session. Stored only on this phone. */
class Prefs(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("duemitra", Context.MODE_PRIVATE)

    var bangla: Boolean
        get() = p.getBoolean("bn", true)
        set(v) = p.edit().putBoolean("bn", v).apply()

    var dark: Boolean
        get() = p.getBoolean("dark", false)
        set(v) = p.edit().putBoolean("dark", v).apply()

    var remindHour: Int
        get() = p.getInt("hour", 9)
        set(v) = p.edit().putInt("hour", v).apply()

    var dailyLate: Boolean
        get() = p.getBoolean("daily", true)
        set(v) = p.edit().putBoolean("daily", v).apply()

    var lockOn: Boolean
        get() = p.getBoolean("lock", false)
        set(v) = p.edit().putBoolean("lock", v).apply()

    var pinHash: String
        get() = p.getString("pin", "") ?: ""
        set(v) = p.edit().putString("pin", v).apply()

    var userName: String
        get() = p.getString("uname", "") ?: ""
        set(v) = p.edit().putString("uname", v).apply()

    /** Website member mobile number (10 digits). Key kept as "uemail" for old installs. */
    var userEmail: String
        get() = p.getString("uemail", "") ?: ""
        set(v) = p.edit().putString("uemail", v).apply()

    /** Website password hash (never the password itself). */
    var token: String
        get() = p.getString("token", "") ?: ""
        set(v) = p.edit().putString("token", v).apply()

    var plan: String
        get() = p.getString("plan", "") ?: ""
        set(v) = p.edit().putString("plan", v).apply()

    var expiry: String
        get() = p.getString("exp", "") ?: ""
        set(v) = p.edit().putString("exp", v).apply()

    var lastCheck: Long
        get() = p.getLong("chk", 0L)
        set(v) = p.edit().putLong("chk", v).apply()

    /** Old guest mode — no longer used (app is Premium-only). */
    var guest: Boolean
        get() = false
        set(v) = p.edit().putBoolean("guest", false).apply()

    /** Old Gmail-login installs have a token but no "v2" marker → they must log in again with website account. */
    val v2: Boolean get() = p.getBoolean("v2", false)
    fun markV2() = p.edit().putBoolean("v2", true).apply()

    val loggedIn: Boolean get() = v2 && token.isNotBlank() && userEmail.isNotBlank()

    /** Logout only removes the login. Bills and khata on the phone are NOT deleted. */
    fun logout() {
        p.edit().remove("token").remove("uname").remove("uemail").remove("plan").remove("exp").remove("chk")
            .putBoolean("guest", false).apply()
    }
}
