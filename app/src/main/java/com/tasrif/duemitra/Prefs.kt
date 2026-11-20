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

    var userEmail: String
        get() = p.getString("uemail", "") ?: ""
        set(v) = p.edit().putString("uemail", v).apply()

    var token: String
        get() = p.getString("token", "") ?: ""
        set(v) = p.edit().putString("token", v).apply()

    var guest: Boolean
        get() = p.getBoolean("guest", false)
        set(v) = p.edit().putBoolean("guest", v).apply()

    val loggedIn: Boolean get() = token.isNotBlank()

    fun logout() {
        p.edit().remove("token").remove("uname").remove("uemail").putBoolean("guest", false).apply()
    }
}
