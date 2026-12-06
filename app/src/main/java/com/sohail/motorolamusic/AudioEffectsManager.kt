
package com.sohail.motorolamusic

import android.content.Context
import android.media.audiofx.Equalizer
import android.media.audiofx.BassBoost
import android.media.audiofx.Virtualizer

class AudioEffectsManager(
    context: Context,
    audioSessionId: Int
) {

    companion object {
        @Volatile
        var current: AudioEffectsManager? = null
            private set

        private val managers = linkedSetOf<AudioEffectsManager>()

        @Synchronized
        fun activate(manager: AudioEffectsManager?) {
            if (manager == null || managers.contains(manager)) {
                current = manager
            }
        }

        @Synchronized
        private fun allManagers(): List<AudioEffectsManager> {
            return managers.toList()
        }
    }

    private val preferences = context.applicationContext
        .getSharedPreferences("motorola_music_eq", Context.MODE_PRIVATE)

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    val bandCount: Int
        get() = try {
            equalizer?.numberOfBands?.toInt() ?: 0
        } catch (e: Exception) {
            0
        }

    val bandLevelRange: IntArray
        get() = try {
            equalizer?.bandLevelRange?.let {
                intArrayOf(it[0].toInt(), it[1].toInt())
            } ?: intArrayOf(0, 0)
        } catch (e: Exception) {
            intArrayOf(0, 0)
        }

    val isEqualizerAvailable: Boolean
        get() = bandCount > 0

    val isEqualizerEnabled: Boolean
        get() = try {
            equalizer?.enabled ?: false
        } catch (e: Exception) {
            false
        }

    val isBassBoostAvailable: Boolean
        get() = bassBoost != null

    val isBassBoostEnabled: Boolean
        get() = preferences.getBoolean("bass_enabled", false)

    val bassStrength: Int
        get() = preferences.getInt("bass_strength", 500)

    val isVirtualizerAvailable: Boolean
        get() = virtualizer != null

    val isVirtualizerEnabled: Boolean
        get() = preferences.getBoolean("virtualizer_enabled", false)

    val virtualizerStrength: Int
        get() = preferences.getInt("virtualizer_strength", 500)

    val selectedPreset: String
        get() = preferences.getString("selected_preset", "Flat") ?: "Flat"

    init {
        require(audioSessionId != 0) {
            "Invalid audio session ID"
        }

        try {
            equalizer = Equalizer(0, audioSessionId)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        try {
            bassBoost = BassBoost(0, audioSessionId)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        try {
            virtualizer = Virtualizer(0, audioSessionId)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        synchronized(companionLock()) {
            managers.add(this)
            current = this
        }

        restoreSettings()
    }

    private fun companionLock(): Any = AudioEffectsManager::class.java

    private fun restoreSettings() {
        try {
            val eq = equalizer

            if (eq != null) {
                for (band in 0 until bandCount) {
                    val savedLevel = preferences.getInt("band_$band", 0)
                    setBandLevelLocal(band, savedLevel)
                }

                eq.enabled = preferences.getBoolean(
                    "equalizer_enabled",
                    false
                )
            }

            bassBoost?.let { effect ->
                effect.enabled = true
                effect.setStrength(
                    if (isBassBoostEnabled) {
                        bassStrength.coerceIn(0, 1000).toShort()
                    } else {
                        0.toShort()
                    }
                )
            }

            virtualizer?.let { effect ->
                effect.enabled = true
                effect.setStrength(
                    if (isVirtualizerEnabled) {
                        virtualizerStrength.coerceIn(0, 1000).toShort()
                    } else {
                        0.toShort()
                    }
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getCenterFrequency(band: Int): Int {
        return try {
            equalizer?.getCenterFreq(band.toShort()) ?: 0
        } catch (e: Exception) {
            0
        }
    }

    fun getBandLevel(band: Int): Int {
        return try {
            equalizer?.getBandLevel(band.toShort())?.toInt() ?: 0
        } catch (e: Exception) {
            0
        }
    }

    fun setBandLevel(band: Int, level: Int) {
        allManagers().forEach {
            it.setBandLevelLocal(band, level)
        }
    }

    private fun setBandLevelLocal(band: Int, level: Int) {
        try {
            val effect = equalizer ?: return
            if (band !in 0 until bandCount) return

            val range = bandLevelRange
            val safeLevel = level.coerceIn(range[0], range[1])

            effect.setBandLevel(band.toShort(), safeLevel.toShort())

            preferences.edit()
                .putInt("band_$band", safeLevel)
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        allManagers().forEach {
            try {
                it.equalizer?.enabled = enabled
                it.preferences.edit()
                    .putBoolean("equalizer_enabled", enabled)
                    .apply()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setBassBoostEnabled(enabled: Boolean) {
        allManagers().forEach {
            try {
                it.bassBoost?.let { effect ->
                    effect.enabled = true
                    effect.setStrength(
                        if (enabled) {
                            it.bassStrength.coerceIn(0, 1000).toShort()
                        } else {
                            0.toShort()
                        }
                    )
                }

                it.preferences.edit()
                    .putBoolean("bass_enabled", enabled)
                    .apply()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setBassBoostStrength(strength: Int) {
        val safeStrength = strength.coerceIn(0, 1000)

        allManagers().forEach {
            try {
                it.preferences.edit()
                    .putInt("bass_strength", safeStrength)
                    .apply()

                it.bassBoost?.let { effect ->
                    effect.enabled = true
                    effect.setStrength(
                        if (it.isBassBoostEnabled) {
                            safeStrength.toShort()
                        } else {
                            0.toShort()
                        }
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setVirtualizerEnabled(enabled: Boolean) {
        allManagers().forEach {
            try {
                it.virtualizer?.let { effect ->
                    effect.enabled = true
                    effect.setStrength(
                        if (enabled) {
                            it.virtualizerStrength.coerceIn(0, 1000).toShort()
                        } else {
                            0.toShort()
                        }
                    )
                }

                it.preferences.edit()
                    .putBoolean("virtualizer_enabled", enabled)
                    .apply()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setVirtualizerStrength(strength: Int) {
        val safeStrength = strength.coerceIn(0, 1000)

        allManagers().forEach {
            try {
                it.preferences.edit()
                    .putInt("virtualizer_strength", safeStrength)
                    .apply()

                it.virtualizer?.let { effect ->
                    effect.enabled = true
                    effect.setStrength(
                        if (it.isVirtualizerEnabled) {
                            safeStrength.toShort()
                        } else {
                            0.toShort()
                        }
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun saveSelectedPreset(name: String) {
        preferences.edit()
            .putString("selected_preset", name)
            .apply()
    }

    fun release() {
        try {
            equalizer?.release()
            bassBoost?.release()
            virtualizer?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        equalizer = null
        bassBoost = null
        virtualizer = null

        synchronized(companionLock()) {
            managers.remove(this)

            if (current === this) {
                current = managers.lastOrNull()
            }
        }
    }
}
