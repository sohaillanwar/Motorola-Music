
package com.sohail.motorolamusic

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val EqPurple = Color(0xFFB58CFF)
private val EqMuted = Color(0xFFA19BAF)

private data class EqPreset(
    val name: String,
    val values: List<Float>
)

private val eqPresets = listOf(
    EqPreset("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    EqPreset("Bass", listOf(7f, 6f, 5f, 3f, 1f, 0f, 0f, 0f, 0f, 0f)),
    EqPreset("Pop", listOf(-1f, 2f, 4f, 5f, 3f, 0f, -1f, -1f, 0f, 1f)),
    EqPreset("Rock", listOf(5f, 3f, -2f, -4f, 1f, 3f, 5f, 6f, 6f, 5f)),
    EqPreset("Jazz", listOf(4f, 3f, 1f, 2f, -2f, -2f, 0f, 2f, 3f, 4f)),
    EqPreset("Classical", listOf(5f, 4f, 3f, 1f, -1f, -1f, 0f, 2f, 3f, 4f)),
    EqPreset("Vocal", listOf(-3f, -2f, 0f, 3f, 5f, 5f, 3f, 1f, 0f, -1f))
)

@Composable
fun EqualizerScreen(
    onBack: () -> Unit,
    isDarkTheme: Boolean = true,
    accentColor: Color = if (isDarkTheme) EqPurple else Color(0xFF7950B5)
) {
    BackHandler {
        onBack()
    }

    val backgroundColor =
        if (isDarkTheme) Color(0xFF000000) else Color(0xFFF5F4F9)

    val primaryText =
        if (isDarkTheme) Color.White else Color(0xFF1B1924)

    val secondaryText =
        if (isDarkTheme) Color(0xFFA19BAF) else Color(0xFF6A6678)

    val inactiveTrack =
        if (isDarkTheme) Color(0xFF393342) else Color(0xFFDCD8E8)

    val manager = AudioEffectsManager.current
    val effectsRevision = manager?.effectsRevision ?: 0

    LaunchedEffect(manager) {
        manager?.ensureEffectsInitialized()
    }

    val bandCount = remember(manager, effectsRevision) {
        manager?.bandCount ?: 0
    }
    val range = remember(manager, effectsRevision) {
        manager?.bandLevelRange ?: intArrayOf(0, 0)
    }
    val centerFrequencies = remember(manager, bandCount, effectsRevision) {
        List(bandCount) { index ->
            manager?.getCenterFrequency(index) ?: 0
        }
    }

    val minLevel = range.getOrElse(0) { 0 }
    val maxLevel = range.getOrElse(1) { 0 }

    var enabled by remember(manager, effectsRevision) {
        mutableStateOf(manager?.isEqualizerEnabled ?: false)
    }

    var bassEnabled by remember(manager, effectsRevision) {
        mutableStateOf(manager?.isBassBoostEnabled ?: false)
    }

    var virtualizerEnabled by remember(manager, effectsRevision) {
        mutableStateOf(manager?.isVirtualizerEnabled ?: false)
    }

    var bassStrength by remember(manager, effectsRevision) {
        mutableFloatStateOf(manager?.bassStrength?.toFloat() ?: 500f)
    }

    var virtualizerStrength by remember(manager, effectsRevision) {
        mutableFloatStateOf(manager?.virtualizerStrength?.toFloat() ?: 500f)
    }

    var selectedPreset by remember(manager, effectsRevision) {
        mutableStateOf(manager?.selectedPreset ?: "Flat")
    }

    var levels by remember(manager, effectsRevision) {
        mutableStateOf(
            List(bandCount) { index ->
                manager?.getBandLevel(index)?.toFloat() ?: 0f
            }
        )
    }

    var customPresets by remember(manager, effectsRevision) {
        mutableStateOf(manager?.getCustomPresets() ?: emptyList())
    }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var customPresetName by remember { mutableStateOf("") }

    fun applyCustomPreset(preset: CustomEqPreset) {
        val activeManager = manager ?: return
        if (bandCount == 0) return

        val newLevels = List(bandCount) { index ->
            preset.bandLevels.getOrElse(index) { 0 }
                .toFloat()
                .coerceIn(minLevel.toFloat(), maxLevel.toFloat())
        }
        levels = newLevels
        newLevels.forEachIndexed { index, value ->
            activeManager.setBandLevel(index, value.roundToInt())
        }
        selectedPreset = preset.name
        activeManager.saveSelectedPreset(preset.name)
        if (!enabled) {
            enabled = true
            activeManager.setEqualizerEnabled(true)
        }
    }

    fun applyPreset(preset: EqPreset) {
        val activeManager = manager ?: return
        if (bandCount == 0) return

        val magnitude = maxOf(
            kotlin.math.abs(minLevel),
            kotlin.math.abs(maxLevel)
        ).toFloat()

        val newLevels = List(bandCount) { index ->
            val presetValue = preset.values.getOrElse(index) { 0f }

            (presetValue / 10f * magnitude)
                .coerceIn(minLevel.toFloat(), maxLevel.toFloat())
        }

        levels = newLevels

        newLevels.forEachIndexed { index, value ->
            activeManager.setBandLevel(index, value.roundToInt())
        }

        selectedPreset = preset.name
        activeManager.saveSelectedPreset(preset.name)

        if (!enabled) {
            enabled = true
            activeManager.setEqualizerEnabled(true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text(
                    "‹ Back",
                    color = accentColor,
                    fontSize = 17.sp
                )
            }

            Spacer(Modifier.weight(1f))

            Text(
                "AUDIO STUDIO",
                color = accentColor,
                fontSize = 11.sp,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(55.dp))
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "Equalizer",
            color = primaryText,
            fontSize = 31.sp,
            fontWeight = FontWeight.Light
        )

        Spacer(Modifier.height(5.dp))

        Text(
            "Customize your listening experience",
            color = secondaryText,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(20.dp))

        if (manager == null) {
            GlassPanel(isDarkTheme = isDarkTheme, accentColor = accentColor) {
                Text(
                    "Audio effects are not available yet. Start playing a song, then reopen Audio Studio.",
                    color = primaryText,
                    fontSize = 14.sp
                )
            }
        } else {
            val bassAvailable = remember(manager, effectsRevision) {
                manager.isBassBoostAvailable
            }
            val virtualizerAvailable = remember(manager, effectsRevision) {
                manager.isVirtualizerAvailable
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                // Equalizer master control
                GlassPanel(isDarkTheme = isDarkTheme, accentColor = accentColor) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Equalizer",
                                color = primaryText,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                "$bandCount frequency bands detected",
                                color = secondaryText,
                                fontSize = 11.sp
                            )
                        }

                        Switch(
                            checked = enabled,
                            onCheckedChange = {
                                enabled = it
                                manager.setEqualizerEnabled(it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentColor
                            )
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "PRESETS",
                        color = secondaryText,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                        modifier = Modifier.weight(1f)
                    )

                    if (bandCount > 0) {
                        TextButton(
                            onClick = {
                                customPresetName = ""
                                showSavePresetDialog = true
                            }
                        ) {
                            Text(
                                "+ Save preset",
                                color = accentColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                eqPresets.chunked(3).forEach { rowPresets ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPresets.forEach { preset ->
                            val selected = selectedPreset == preset.name

                            Surface(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    applyPreset(preset)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    selected ->
                                        accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.16f)

                                    isDarkTheme ->
                                        Color(0xFF09090D)

                                    else ->
                                        Color.White
                                },
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (selected) accentColor
                                    else if (isDarkTheme)
                                        Color.White.copy(alpha = 0.10f)
                                    else
                                        Color(0xFFE1D8EC)
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 13.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        preset.name,
                                        color = if (selected) accentColor else primaryText,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected)
                                            FontWeight.SemiBold
                                        else
                                            FontWeight.Normal
                                    )
                                }
                            }
                        }

                        repeat(3 - rowPresets.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }

                if (customPresets.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "CUSTOM PRESETS",
                        color = secondaryText,
                        fontSize = 10.sp,
                        letterSpacing = 1.8.sp
                    )
                    Spacer(Modifier.height(8.dp))

                    customPresets.forEach { custom ->
                        val selected = selectedPreset == custom.name
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                onClick = { applyCustomPreset(custom) },
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    selected -> accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.16f)
                                    isDarkTheme -> Color(0xFF09090D)
                                    else -> Color.White
                                },
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (selected) accentColor
                                    else if (isDarkTheme) Color.White.copy(alpha = 0.10f)
                                    else Color(0xFFE1D8EC)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        custom.name,
                                        color = if (selected) accentColor else primaryText,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            manager.deleteCustomPreset(custom.name)
                                            customPresets = manager.getCustomPresets()
                                            if (selectedPreset == custom.name) {
                                                selectedPreset = "Custom"
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("Delete", color = Color(0xFFFF7180), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    "FREQUENCY BANDS",
                    color = secondaryText,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp
                )

                Spacer(Modifier.height(10.dp))

                GlassPanel(isDarkTheme = isDarkTheme, accentColor = accentColor) {
                    if (bandCount == 0) {
                        Text(
                            "No equalizer bands are available for this audio session.",
                            color = secondaryText,
                            fontSize = 13.sp
                        )
                    } else {
                        levels.forEachIndexed { index, level ->
                            val frequency = centerFrequencies.getOrElse(index) { 0 }

                            val frequencyLabel =
                                if (frequency >= 1_000_000) {
                                    "${frequency / 1_000_000} kHz"
                                } else {
                                    "${frequency / 1000} Hz"
                                }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    frequencyLabel,
                                    color = primaryText,
                                    fontSize = 11.sp,
                                    modifier = Modifier.width(65.dp)
                                )

                                Slider(
                                    value = level,
                                    onValueChange = { newValue ->
                                        val updated = levels.toMutableList()
                                        updated[index] = newValue
                                        levels = updated

                                        manager.setBandLevel(
                                            index,
                                            newValue.roundToInt()
                                        )

                                        selectedPreset = "Custom"
                                        manager.saveSelectedPreset("Custom")
                                    },
                                    valueRange = if (maxLevel > minLevel) {
                                        minLevel.toFloat()..maxLevel.toFloat()
                                    } else {
                                        -1f..1f
                                    },
                                    enabled = enabled && maxLevel > minLevel,
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(
                                        thumbColor = accentColor,
                                        activeTrackColor = accentColor,
                                        inactiveTrackColor = inactiveTrack,
                                        disabledThumbColor = secondaryText,
                                        disabledActiveTrackColor = inactiveTrack
                                    )
                                )

                                Text(
                                    "${level.roundToInt()}",
                                    color = accentColor,
                                    fontSize = 10.sp,
                                    modifier = Modifier.width(30.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Bass Boost
                GlassPanel(isDarkTheme = isDarkTheme, accentColor = accentColor) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Bass Boost",
                                color = primaryText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                "Enhance low frequencies",
                                color = secondaryText,
                                fontSize = 11.sp
                            )
                        }

                        Switch(
                            checked = bassEnabled,
                            onCheckedChange = {
                                bassEnabled = it
                                manager.setBassBoostEnabled(it)
                            },
                            enabled = bassAvailable,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentColor
                            )
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        "Strength: ${bassStrength.roundToInt()} / 1000",
                        color = secondaryText,
                        fontSize = 12.sp
                    )

                    Slider(
                        value = bassStrength,
                        onValueChange = {
                            bassStrength = it
                            manager.setBassBoostStrength(it.roundToInt())
                        },
                        valueRange = 0f..1000f,
                        enabled = bassEnabled && bassAvailable,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = inactiveTrack,
                            disabledThumbColor = secondaryText,
                            disabledActiveTrackColor = inactiveTrack
                        )
                    )

                    if (manager.isBassBoostUsingEqFallback && bassEnabled) {
                        Text(
                            "Enhanced via audio session EQ low-band boost",
                            color = secondaryText,
                            fontSize = 11.sp
                        )
                    } else if (!bassAvailable) {
                        Text(
                            manager.bassBoostUnavailableReason
                                ?: "Not supported by this audio session",
                            color = secondaryText,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Virtualizer
                GlassPanel(isDarkTheme = isDarkTheme, accentColor = accentColor) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Virtualizer",
                                color = primaryText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                "Spatial audio effect",
                                color = secondaryText,
                                fontSize = 11.sp
                            )
                        }

                        Switch(
                            checked = virtualizerEnabled,
                            onCheckedChange = {
                                virtualizerEnabled = it
                                manager.setVirtualizerEnabled(it)
                            },
                            enabled = virtualizerAvailable,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentColor
                            )
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        "Strength: ${virtualizerStrength.roundToInt()} / 1000",
                        color = secondaryText,
                        fontSize = 12.sp
                    )

                    Slider(
                        value = virtualizerStrength,
                        onValueChange = {
                            virtualizerStrength = it
                            manager.setVirtualizerStrength(it.roundToInt())
                        },
                        valueRange = 0f..1000f,
                        enabled = virtualizerEnabled && virtualizerAvailable,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = inactiveTrack,
                            disabledThumbColor = secondaryText,
                            disabledActiveTrackColor = inactiveTrack
                        )
                    )

                    if (manager.isVirtualizerUsingEqFallback && virtualizerEnabled) {
                        Text(
                            "Enhanced via audio session spatial clarity",
                            color = secondaryText,
                            fontSize = 11.sp
                        )
                    } else if (!virtualizerAvailable) {
                        Text(
                            manager.virtualizerUnavailableReason
                                ?: "Not supported by this audio session",
                            color = secondaryText,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(Modifier.height(25.dp))
            }
        }
    }

    if (showSavePresetDialog && manager != null) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            containerColor = if (isDarkTheme) Color(0xFF09090D) else Color.White,
            title = {
                Text("Save EQ preset", color = primaryText)
            },
            text = {
                OutlinedTextField(
                    value = customPresetName,
                    onValueChange = { customPresetName = it },
                    singleLine = true,
                    label = { Text("Preset name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = primaryText,
                        unfocusedTextColor = primaryText,
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = secondaryText,
                        focusedLabelColor = accentColor,
                        unfocusedLabelColor = secondaryText
                    )
                )
            },
            confirmButton = {
                TextButton(
                    enabled = customPresetName.isNotBlank(),
                    onClick = {
                        val saved = manager.saveCustomPreset(
                            name = customPresetName.trim(),
                            bandLevels = levels.map { it.roundToInt() }
                        )
                        if (saved) {
                            customPresets = manager.getCustomPresets()
                            selectedPreset = customPresetName.trim()
                        }
                        showSavePresetDialog = false
                    }
                ) {
                    Text("Save", color = accentColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) {
                    Text("Cancel", color = secondaryText)
                }
            }
        )
    }
}

@Composable
private fun GlassPanel(
    isDarkTheme: Boolean,
    accentColor: Color = if (isDarkTheme) EqPurple else Color(0xFF7950B5),
    content: @Composable ColumnScope.() -> Unit
) {
    val panelShape = RoundedCornerShape(22.dp)

    val panelBrush = if (isDarkTheme) {
        Brush.linearGradient(
            listOf(
                accentColor.copy(alpha = 0.12f),
                Color(0xFF09090D),
                Color(0xFF09090D)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color(0xFFFFFFFF),
                Color(0xFFF9F8FC),
                accentColor.copy(alpha = 0.08f)
            )
        )
    }

    val borderColor = if (isDarkTheme) {
        accentColor.copy(alpha = 0.20f)
    } else {
        accentColor.copy(alpha = 0.18f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(panelBrush, panelShape)
            .border(1.dp, borderColor, panelShape)
            .padding(16.dp),
        content = content
    )
}
