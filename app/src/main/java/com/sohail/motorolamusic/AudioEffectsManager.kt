package com.sohail.motorolamusic

import android.content.Context
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToInt

data class CustomEqPreset(
    val name: String,
    val bandLevels: List<Int>,
)

class AudioEffectsManager(
    context: Context,
    private val audioSessionId: Int,
) {

    companion object {
        private var currentState by mutableStateOf<AudioEffectsManager?>(null)

        val current: AudioEffectsManager?
            get() = currentState

        private val managers = linkedSetOf<AudioEffectsManager>()

        @Synchronized
        fun activate(manager: AudioEffectsManager?) {
            if (manager == null || managers.contains(manager)) {
                currentState = manager
            }
        }

        @Synchronized
        private fun allManagers(): List<AudioEffectsManager> {
            return managers.toList()
        }

        private fun hasSystemEffect(type: UUID): Boolean {
            return try {
                AudioEffect.queryEffects()?.any { it.type == type } == true
            } catch (_: Exception) {
                false
            }
        }

        fun computeFallbackDelta(
            freqHz: Int,
            maxLift: Float,
            bassFallbackActive: Boolean,
            bassStrength: Int,
            virtualizerFallbackActive: Boolean,
            virtualizerStrength: Int,
        ): Int {
            if (maxLift <= 0f) return 0
            var delta = 0

            if (bassFallbackActive) {
                val bassWeight = when {
                    freqHz in 1..120 -> 0.65f
                    freqHz in 121..300 -> 0.30f
                    else -> 0f
                }
                if (bassWeight > 0f) {
                    delta += ((bassStrength.coerceIn(0, 1000) / 1000f) * maxLift * bassWeight)
                        .roundToInt()
                }
            }

            if (virtualizerFallbackActive) {
                val virtualWeight = when {
                    freqHz in 121..600 -> -0.14f
                    freqHz in 601..2000 -> 0.22f
                    freqHz > 2000 -> 0.48f
                    else -> 0.08f
                }
                delta += ((virtualizerStrength.coerceIn(0, 1000) / 1000f) * maxLift * virtualWeight)
                    .roundToInt()
            }

            return delta
        }
    }

    private val preferences = context.applicationContext
        .getSharedPreferences("motorola_music_eq", Context.MODE_PRIVATE)

    @Volatile
    private var equalizer: Equalizer? = null

    @Volatile
    private var bassBoost: BassBoost? = null

    @Volatile
    private var virtualizer: Virtualizer? = null

    private var equalizerAttempted = false
    private var bassBoostAttempted = false
    private var virtualizerAttempted = false

    private var cachedBandCount = 0
    private var cachedBandLevelRange = intArrayOf(0, 0)
    private var cachedCenterFrequencies = IntArray(0)

    private val deviceSupportsBassBoost =
        hasSystemEffect(AudioEffect.EFFECT_TYPE_BASS_BOOST)

    @Suppress("DEPRECATION")
    private val deviceSupportsVirtualizer =
        hasSystemEffect(AudioEffect.EFFECT_TYPE_VIRTUALIZER)

    var effectsRevision by mutableIntStateOf(0)
        private set

    var bassBoostUnavailableReason by mutableStateOf<String?>(null)
        private set

    var virtualizerUnavailableReason by mutableStateOf<String?>(null)
        private set

    val bandCount: Int
        get() = cachedBandCount

    val bandLevelRange: IntArray
        get() = cachedBandLevelRange

    val isEqualizerAvailable: Boolean
        get() = cachedBandCount > 0

    val isEqualizerEnabled: Boolean
        get() = preferences.getBoolean("equalizer_enabled", false)

    val isBassBoostUsingEqFallback: Boolean
        get() = bassBoost == null && bassBoostAttempted && isEqualizerAvailable

    val isBassBoostAvailable: Boolean
        get() = (bassBoost != null) ||
            (deviceSupportsBassBoost && !bassBoostAttempted) ||
            isEqualizerAvailable

    val isBassBoostEnabled: Boolean
        get() {
            if (!preferences.getBoolean("bass_enabled", false)) return false
            return (bassBoost != null) || !bassBoostAttempted || isEqualizerAvailable
        }

    val bassStrength: Int
        get() = preferences.getInt("bass_strength", 500)

    val isVirtualizerUsingEqFallback: Boolean
        get() = virtualizer == null && virtualizerAttempted && isEqualizerAvailable

    val isVirtualizerAvailable: Boolean
        get() = (virtualizer != null) ||
            (deviceSupportsVirtualizer && !virtualizerAttempted) ||
            isEqualizerAvailable

    val isVirtualizerEnabled: Boolean
        get() {
            if (!preferences.getBoolean("virtualizer_enabled", false)) return false
            return (virtualizer != null) || !virtualizerAttempted || isEqualizerAvailable
        }

    val virtualizerStrength: Int
        get() = preferences.getInt("virtualizer_strength", 500)

    val selectedPreset: String
        get() = preferences.getString("selected_preset", "Flat") ?: "Flat"

    init {
        require(audioSessionId > 0) {
            "Invalid audio session ID: $audioSessionId"
        }

        synchronized(companionLock()) {
            managers.add(this)
        }

        ensureEffectsInitialized()
    }

    private fun companionLock(): Any = AudioEffectsManager::class.java

    @Synchronized
    fun ensureEffectsInitialized() {
        var changed = false

        if (equalizer == null && !equalizerAttempted) {
            equalizerAttempted = true
            try {
                val eq = Equalizer(0, audioSessionId)
                equalizer = eq
                cacheEqualizerMetadata(eq)
                changed = true
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        if (preferences.getBoolean("bass_enabled", false) &&
            bassBoost == null &&
            !bassBoostAttempted
        ) {
            if (initBassBoostInternal()) {
                changed = true
            }
        }

        if (preferences.getBoolean("virtualizer_enabled", false) &&
            virtualizer == null &&
            !virtualizerAttempted
        ) {
            if (initVirtualizerInternal()) {
                changed = true
            }
        }

        if (equalizer != null) {
            applyAllEqualizerBandsAndState()
        }

        if (changed) {
            effectsRevision++
        }
    }

    private fun cacheEqualizerMetadata(eq: Equalizer) {
        try {
            val count = eq.numberOfBands.toInt().coerceAtLeast(0)
            val range = eq.bandLevelRange?.let {
                intArrayOf(it[0].toInt(), it[1].toInt())
            } ?: intArrayOf(0, 0)
            val freqs = IntArray(count) { band ->
                try {
                    eq.getCenterFreq(band.toShort())
                } catch (_: Exception) {
                    0
                }
            }
            cachedBandCount = count
            cachedBandLevelRange = range
            cachedCenterFrequencies = freqs
        } catch (e: Exception) {
            e.printStackTrace()
            cachedBandCount = 0
            cachedBandLevelRange = intArrayOf(0, 0)
            cachedCenterFrequencies = IntArray(0)
        }
    }

    private fun initBassBoostInternal(): Boolean {
        bassBoostAttempted = true
        return try {
            val effect = BassBoost(0, audioSessionId)
            applyBassBoostState(effect, enabled = true, strength = bassStrength)
            bassBoost = effect
            bassBoostUnavailableReason = null
            true
        } catch (e: Exception) {
            e.printStackTrace()
            bassBoost = null
            bassBoostUnavailableReason = if (isEqualizerAvailable) {
                null
            } else {
                "Unavailable on this audio session"
            }
            false
        }
    }

    @Suppress("DEPRECATION")
    private fun initVirtualizerInternal(): Boolean {
        virtualizerAttempted = true
        return try {
            val effect = Virtualizer(0, audioSessionId)
            applyVirtualizerState(effect, enabled = true, strength = virtualizerStrength)
            virtualizer = effect
            virtualizerUnavailableReason = null
            true
        } catch (e: Exception) {
            e.printStackTrace()
            virtualizer = null
            virtualizerUnavailableReason = if (isEqualizerAvailable) {
                null
            } else {
                "Unavailable on this audio session"
            }
            false
        }
    }

    private fun applyAllEqualizerBandsAndState() {
        val eq = equalizer ?: return
        try {
            val range = cachedBandLevelRange
            if (range[1] > range[0]) {
                for (band in 0 until cachedBandCount) {
                    val effectiveLevel = computeEffectiveBandLevel(band, range)
                    eq.setBandLevel(band.toShort(), effectiveLevel.toShort())
                }
            }
            val shouldEnableEq = isEqualizerEnabled ||
                (isBassBoostUsingEqFallback && isBassBoostEnabled) ||
                (isVirtualizerUsingEqFallback && isVirtualizerEnabled)
            eq.enabled = shouldEnableEq
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun computeEffectiveBandLevel(band: Int, range: IntArray): Int {
        val baseLevel = if (isEqualizerEnabled) {
            preferences.getInt("band_$band", 0).coerceIn(range[0], range[1])
        } else {
            0
        }

        val freqHz = getCenterFrequency(band) / 1000
        val maxLift = range[1].coerceAtLeast(0).toFloat()
        val delta = computeFallbackDelta(
            freqHz = freqHz,
            maxLift = maxLift,
            bassFallbackActive = isBassBoostUsingEqFallback && isBassBoostEnabled,
            bassStrength = bassStrength,
            virtualizerFallbackActive = isVirtualizerUsingEqFallback && isVirtualizerEnabled,
            virtualizerStrength = virtualizerStrength,
        )

        return (baseLevel + delta).coerceIn(range[0], range[1])
    }

    private fun applyBassBoostState(
        effect: BassBoost,
        enabled: Boolean,
        strength: Int,
    ) {
        val safeStrength = strength.coerceIn(0, 1000).toShort()
        if (enabled) {
            effect.enabled = true
            if (effect.strengthSupported) {
                effect.setStrength(safeStrength)
            }
        } else {
            if (effect.strengthSupported) {
                effect.setStrength(0.toShort())
            }
            effect.enabled = false
        }
    }

    @Suppress("DEPRECATION")
    private fun applyVirtualizerState(
        effect: Virtualizer,
        enabled: Boolean,
        strength: Int,
    ) {
        val safeStrength = strength.coerceIn(0, 1000).toShort()
        if (enabled) {
            effect.enabled = true
            if (effect.strengthSupported) {
                effect.setStrength(safeStrength)
            }
        } else {
            if (effect.strengthSupported) {
                effect.setStrength(0.toShort())
            }
            effect.enabled = false
        }
    }

    fun getCenterFrequency(band: Int): Int {
        return cachedCenterFrequencies.getOrElse(band) { 0 }
    }

    fun getBandLevel(band: Int): Int {
        if (band !in 0 until cachedBandCount) return 0
        val range = cachedBandLevelRange
        return preferences.getInt("band_$band", 0)
            .coerceIn(range[0], range[1])
    }

    fun setBandLevel(band: Int, level: Int) {
        if (band < 0) return
        val activeManagers = allManagers()
        val sampleRange = activeManagers.firstOrNull()?.bandLevelRange ?: intArrayOf(0, 0)
        val safeLevel = if (sampleRange[1] > sampleRange[0]) {
            level.coerceIn(sampleRange[0], sampleRange[1])
        } else {
            level
        }

        preferences.edit {
            putInt("band_$band", safeLevel)
        }

        activeManagers.forEach {
            it.applySingleBandLocal(band)
        }
    }

    private fun applySingleBandLocal(band: Int) {
        try {
            val effect = equalizer ?: return
            if (band !in 0 until cachedBandCount) return

            val range = cachedBandLevelRange
            if (range[1] <= range[0]) return

            val effectiveLevel = computeEffectiveBandLevel(band, range)
            effect.setBandLevel(band.toShort(), effectiveLevel.toShort())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        preferences.edit {
            putBoolean("equalizer_enabled", enabled)
        }

        allManagers().forEach {
            it.applyAllEqualizerBandsAndState()
        }
    }

    fun setBassBoostEnabled(enabled: Boolean) {
        preferences.edit {
            putBoolean("bass_enabled", enabled)
        }

        allManagers().forEach { manager ->
            if (enabled) {
                if (manager.bassBoost == null && !manager.bassBoostAttempted) {
                    val ok = manager.initBassBoostInternal()
                    if (!ok && !manager.isEqualizerAvailable) {
                        manager.preferences.edit {
                            putBoolean("bass_enabled", false)
                        }
                    }
                } else {
                    try {
                        manager.bassBoost?.let { effect ->
                            manager.applyBassBoostState(effect, true, manager.bassStrength)
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            } else {
                try {
                    manager.bassBoost?.let { effect ->
                        manager.applyBassBoostState(effect, false, 0)
                        effect.release()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                manager.bassBoost = null
                manager.bassBoostAttempted = false
                manager.bassBoostUnavailableReason = null
            }

            manager.applyAllEqualizerBandsAndState()
            manager.effectsRevision++
        }
    }

    fun setBassBoostStrength(strength: Int) {
        val safeStrength = strength.coerceIn(0, 1000)

        preferences.edit {
            putInt("bass_strength", safeStrength)
        }

        allManagers().forEach { manager ->
            try {
                manager.bassBoost?.let { effect ->
                    manager.applyBassBoostState(
                        effect,
                        manager.isBassBoostEnabled,
                        safeStrength,
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            if (manager.isBassBoostUsingEqFallback) {
                manager.applyAllEqualizerBandsAndState()
            }
        }
    }

    fun setVirtualizerEnabled(enabled: Boolean) {
        preferences.edit {
            putBoolean("virtualizer_enabled", enabled)
        }

        allManagers().forEach { manager ->
            if (enabled) {
                if (manager.virtualizer == null && !manager.virtualizerAttempted) {
                    val ok = manager.initVirtualizerInternal()
                    if (!ok && !manager.isEqualizerAvailable) {
                        manager.preferences.edit {
                            putBoolean("virtualizer_enabled", false)
                        }
                    }
                } else {
                    try {
                        manager.virtualizer?.let { effect ->
                            manager.applyVirtualizerState(
                                effect,
                                true,
                                manager.virtualizerStrength,
                            )
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            } else {
                try {
                    manager.virtualizer?.let { effect ->
                        manager.applyVirtualizerState(effect, false, 0)
                        effect.release()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                manager.virtualizer = null
                manager.virtualizerAttempted = false
                manager.virtualizerUnavailableReason = null
            }

            manager.applyAllEqualizerBandsAndState()
            manager.effectsRevision++
        }
    }

    fun setVirtualizerStrength(strength: Int) {
        val safeStrength = strength.coerceIn(0, 1000)

        preferences.edit {
            putInt("virtualizer_strength", safeStrength)
        }

        allManagers().forEach { manager ->
            try {
                manager.virtualizer?.let { effect ->
                    manager.applyVirtualizerState(
                        effect,
                        manager.isVirtualizerEnabled,
                        safeStrength,
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            if (manager.isVirtualizerUsingEqFallback) {
                manager.applyAllEqualizerBandsAndState()
            }
        }
    }

    fun saveSelectedPreset(name: String) {
        preferences.edit {
            putString("selected_preset", name)
        }
    }

    fun getCustomPresets(): List<CustomEqPreset> {
        val raw = preferences.getString("custom_presets_json", "[]") ?: "[]"
        val result = mutableListOf<CustomEqPreset>()
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isBlank()) continue
                val levelsJson = obj.optJSONArray("levels") ?: continue
                val levels = List(levelsJson.length()) { idx -> levelsJson.optInt(idx, 0) }
                result.add(CustomEqPreset(name = name, bandLevels = levels))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }

    fun saveCustomPreset(name: String, bandLevels: List<Int>): Boolean {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return false

        val existing = getCustomPresets().filterNot {
            it.name.equals(cleanName, ignoreCase = true)
        }.toMutableList()
        existing.add(CustomEqPreset(name = cleanName, bandLevels = bandLevels))

        writeCustomPresets(existing)
        saveSelectedPreset(cleanName)
        return true
    }

    fun deleteCustomPreset(name: String) {
        val updated = getCustomPresets().filterNot {
            it.name.equals(name, ignoreCase = true)
        }
        writeCustomPresets(updated)
        if (selectedPreset.equals(name, ignoreCase = true)) {
            saveSelectedPreset("Custom")
        }
    }

    private fun writeCustomPresets(presets: List<CustomEqPreset>) {
        val array = JSONArray()
        presets.forEach { preset ->
            val levels = JSONArray()
            preset.bandLevels.forEach { levels.put(it) }
            array.put(
                JSONObject().apply {
                    put("name", preset.name)
                    put("levels", levels)
                },
            )
        }
        preferences.edit {
            putString("custom_presets_json", array.toString())
        }
    }

    fun release() {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        try {
            bassBoost?.release()
        } catch (_: Exception) {
        }
        try {
            virtualizer?.release()
        } catch (_: Exception) {
        }

        equalizer = null
        bassBoost = null
        virtualizer = null

        synchronized(companionLock()) {
            managers.remove(this)

            if (currentState === this) {
                currentState = managers.lastOrNull()
            }
        }
    }
}
