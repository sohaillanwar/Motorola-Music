
package com.sohail.motorolamusic

import android.content.Context

class CrossfadeSettings(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences("motorola_crossfade", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = preferences.getBoolean("enabled", false)
        set(value) {
            preferences.edit().putBoolean("enabled", value).apply()
        }

    var durationSeconds: Int
        get() = preferences.getInt("duration_seconds", 5).coerceIn(2, 12)
        set(value) {
            preferences.edit()
                .putInt("duration_seconds", value.coerceIn(2, 12))
                .apply()
        }
}
