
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

private val EqPurple = Color(0xFFC49AFF)
private val EqMuted = Color(0xFF9992A7)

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
    isDarkTheme: Boolean = true
) {
    BackHandler {
        onBack()
    }

    val backgroundColor =
        if (isDarkTheme) Color(0xFF08070D) else Color(0xFFF5F2FA)

    val primaryText =
        if (isDarkTheme) Color.White else Color(0xFF211A2B)

    val secondaryText =
        if (isDarkTheme) Color(0xFFAAA2B8) else Color(0xFF71677E)

    val accentColor =
        if (isDarkTheme) EqPurple else Color(0xFF7950B5)

    val inactiveTrack =
        if (isDarkTheme) Color(0xFF484052) else Color(0xFFD8CDE8)

    val managerState = remember {
        mutableStateOf(AudioEffectsManager.current)
    }

    var manager by managerState

    LaunchedEffect(Unit) {
        manager = AudioEffectsManager.current
    }

    val bandCount = manager?.bandCount ?: 0
    val range = manager?.bandLevelRange ?: intArrayOf(0, 0)

    val minLevel = range.getOrElse(0) { 0 }
    val maxLevel = range.getOrElse(1) { 0 }

    var enabled by remember(manager) {
        mutableStateOf(manager?.isEqualizerEnabled ?: false)
    }

    var bassEnabled by remember(manager) {
        mutableStateOf(manager?.isBassBoostEnabled ?: false)
    }

    var virtualizerEnabled by remember(manager) {
        mutableStateOf(manager?.isVirtualizerEnabled ?: false)
    }

    var bassStrength by remember(manager) {
        mutableFloatStateOf(manager?.bassStrength?.toFloat() ?: 500f)
    }

    var virtualizerStrength by remember(manager) {
        mutableFloatStateOf(manager?.virtualizerStrength?.toFloat() ?: 500f)
    }

    var selectedPreset by remember(manager) {
        mutableStateOf(manager?.selectedPreset ?: "Flat")
    }

    var levels by remember(manager) {
        mutableStateOf(
            List(bandCount) { index ->
                manager?.getBandLevel(index)?.toFloat() ?: 0f
            }
        )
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
            GlassPanel(isDarkTheme = isDarkTheme) {
                Text(
                    "Audio effects are not available yet. Start playing a song, then reopen Audio Studio.",
                    color = primaryText,
                    fontSize = 14.sp
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                // Equalizer master control
                GlassPanel(isDarkTheme = isDarkTheme) {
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
                                manager?.setEqualizerEnabled(it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentColor
                            )
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    "PRESETS",
                    color = secondaryText,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp
                )

                Spacer(Modifier.height(10.dp))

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
                                    selected && isDarkTheme ->
                                        Color(0xFF493263)

                                    selected ->
                                        Color(0xFFE8DDF7)

                                    isDarkTheme ->
                                        Color(0xFF1B1723)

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

                Spacer(Modifier.height(18.dp))

                Text(
                    "FREQUENCY BANDS",
                    color = secondaryText,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp
                )

                Spacer(Modifier.height(10.dp))

                GlassPanel(isDarkTheme = isDarkTheme) {
                    if (bandCount == 0) {
                        Text(
                            "No equalizer bands are available for this audio session.",
                            color = secondaryText,
                            fontSize = 13.sp
                        )
                    } else {
                        levels.forEachIndexed { index, level ->
                            val frequency =
                                manager?.getCenterFrequency(index) ?: 0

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

                                        manager?.setBandLevel(
                                            index,
                                            newValue.roundToInt()
                                        )

                                        selectedPreset = "Custom"
                                        manager?.saveSelectedPreset("Custom")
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
                GlassPanel(isDarkTheme = isDarkTheme) {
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
                                manager?.setBassBoostEnabled(it)
                            },
                            enabled = manager?.isBassBoostAvailable == true,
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
                            manager?.setBassBoostStrength(it.roundToInt())
                        },
                        valueRange = 0f..1000f,
                        enabled = bassEnabled &&
                                (manager?.isBassBoostAvailable == true),
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = inactiveTrack,
                            disabledThumbColor = secondaryText,
                            disabledActiveTrackColor = inactiveTrack
                        )
                    )

                    if (manager?.isBassBoostAvailable != true) {
                        Text(
                            "Not supported by this audio session",
                            color = secondaryText,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Virtualizer
                GlassPanel(isDarkTheme = isDarkTheme) {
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
                                manager?.setVirtualizerEnabled(it)
                            },
                            enabled = manager?.isVirtualizerAvailable == true,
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
                            manager?.setVirtualizerStrength(it.roundToInt())
                        },
                        valueRange = 0f..1000f,
                        enabled = virtualizerEnabled &&
                                (manager?.isVirtualizerAvailable == true),
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = inactiveTrack,
                            disabledThumbColor = secondaryText,
                            disabledActiveTrackColor = inactiveTrack
                        )
                    )

                    if (manager?.isVirtualizerAvailable != true) {
                        Text(
                            "Not supported by this audio session",
                            color = secondaryText,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(Modifier.height(25.dp))
            }
        }
    }
}

@Composable
private fun GlassPanel(
    isDarkTheme: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    val panelShape = RoundedCornerShape(22.dp)

    val panelBrush = if (isDarkTheme) {
        Brush.linearGradient(
            listOf(
                Color(0xCC30243F),
                Color(0xCC17131F),
                Color(0xCC30243F)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color(0xFFFFFFFF),
                Color(0xFFF8F4FD),
                Color(0xFFEFE8F8)
            )
        )
    }

    val borderColor = if (isDarkTheme) {
        Color.White.copy(alpha = 0.15f)
    } else {
        Color(0xFFE1D6EF)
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
