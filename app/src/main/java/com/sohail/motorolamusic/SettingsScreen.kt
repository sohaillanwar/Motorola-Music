package com.sohail.motorolamusic

import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sohail.motorolamusic.ui.theme.AmoledBackground
import com.sohail.motorolamusic.ui.theme.AppAccentTheme
import com.sohail.motorolamusic.ui.theme.AppThemeMode
import com.sohail.motorolamusic.ui.theme.DarkDivider
import com.sohail.motorolamusic.ui.theme.DarkSurface
import com.sohail.motorolamusic.ui.theme.DarkSurfaceVariant
import com.sohail.motorolamusic.ui.theme.DarkTextPrimary
import com.sohail.motorolamusic.ui.theme.DarkTextSecondary
import com.sohail.motorolamusic.ui.theme.LightBackground
import com.sohail.motorolamusic.ui.theme.LightDivider
import com.sohail.motorolamusic.ui.theme.LightSurface
import com.sohail.motorolamusic.ui.theme.LightSurfaceVariant
import com.sohail.motorolamusic.ui.theme.LightTextPrimary
import com.sohail.motorolamusic.ui.theme.LightTextSecondary
import com.sohail.motorolamusic.ui.theme.onAccentColor

private const val REPO_URL = "https://github.com/sohaillanwar/Motorola-Music"
private const val DEV_GITHUB_URL = "https://github.com/sohaillanwar"
private const val RELEASES_URL = "https://github.com/sohaillanwar/Motorola-Music/releases"
private const val ISSUES_URL = "https://github.com/sohaillanwar/Motorola-Music/issues"

@Composable
fun SettingsScreen(
    isDarkTheme: Boolean,
    accent: Color,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    accentTheme: AppAccentTheme,
    onAccentThemeChange: (AppAccentTheme) -> Unit,
    showAmbientGlow: Boolean,
    onShowAmbientGlowChange: (Boolean) -> Unit,
    crossfadeEnabled: Boolean,
    crossfadeDuration: Int,
    onCrossfadeEnabledChange: (Boolean) -> Unit,
    onCrossfadeDurationChange: (Int) -> Unit,
    defaultPlaybackSpeed: Float,
    onDefaultPlaybackSpeedChange: (Float) -> Unit,
    keepScreenOn: Boolean,
    onKeepScreenOnChange: (Boolean) -> Unit,
    minDurationMs: Long,
    onMinDurationChange: (Long) -> Unit,
    trackCount: Int,
    favoriteCount: Int,
    hiddenTrackCount: Int,
    onRescanLibrary: () -> Unit,
    onRestoreHiddenTracks: () -> Unit,
    onClearRecentlyPlayed: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    val background = if (isDarkTheme) AmoledBackground else LightBackground
    val surface = if (isDarkTheme) DarkSurface else LightSurface
    val surfaceVariant = if (isDarkTheme) DarkSurfaceVariant else LightSurfaceVariant
    val primaryText = if (isDarkTheme) DarkTextPrimary else LightTextPrimary
    val secondaryText = if (isDarkTheme) DarkTextSecondary else LightTextSecondary
    val divider = if (isDarkTheme) DarkDivider else LightDivider

    val appVersionLabel = remember(context) {
        try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            "v${info.versionName ?: "2.0"} (Build $code)"
        } catch (_: Exception) {
            "v2.0 (Build 2)"
        }
    }

    fun openExternalUrl(url: String) {
        try {
            uriHandler.openUri(url)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onBack,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
            ) {
                Text("‹ Back", color = accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "PREFERENCES",
                    color = accent,
                    fontSize = 9.sp,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Settings",
                    color = primaryText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. APPEARANCE & THEME
            SettingsSectionCard(
                eyebrow = "APPEARANCE & THEME",
                surface = surface,
                accent = accent,
            ) {
                AppThemeMode.entries.forEach { mode ->
                    val selected = mode == themeMode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) accent.copy(alpha = if (isDarkTheme) 0.16f else 0.11f)
                                else Color.Transparent,
                            )
                            .clickable { onThemeModeChange(mode) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                mode.label,
                                color = primaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                mode.subtitle,
                                color = secondaryText,
                                fontSize = 11.sp,
                            )
                        }
                        RadioButton(
                            selected = selected,
                            onClick = { onThemeModeChange(mode) },
                            colors = RadioButtonDefaults.colors(selectedColor = accent),
                        )
                    }
                }

                HorizontalDivider(color = divider)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Accent Color",
                        color = primaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        accentTheme.label,
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppAccentTheme.entries.forEach { option ->
                        val swatchColor = option.accentFor(isDarkTheme)
                        val isSelected = option == accentTheme
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) primaryText else divider,
                                    shape = CircleShape,
                                )
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .clickable { onAccentThemeChange(option) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Text(
                                    "✓",
                                    color = onAccentColor(swatchColor),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = divider)

                SettingsToggleRow(
                    title = "Ambient Header Glow",
                    subtitle = "Soft accent aura on Home and Now Playing",
                    checked = showAmbientGlow,
                    onCheckedChange = onShowAmbientGlowChange,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    accent = accent,
                )
            }

            // 2. PLAYBACK & DISPLAY
            SettingsSectionCard(
                eyebrow = "PLAYBACK & DISPLAY",
                surface = surface,
                accent = accent,
            ) {
                SettingsToggleRow(
                    title = "Crossfade",
                    subtitle = "Smooth volume transition between tracks",
                    checked = crossfadeEnabled,
                    onCheckedChange = onCrossfadeEnabledChange,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    accent = accent,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Crossfade duration",
                        color = secondaryText,
                        fontSize = 12.sp,
                    )
                    Text(
                        "$crossfadeDuration seconds",
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                }

                Slider(
                    value = crossfadeDuration.toFloat(),
                    onValueChange = { onCrossfadeDurationChange(it.toInt()) },
                    valueRange = 2f..12f,
                    steps = 9,
                    enabled = crossfadeEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = accent.copy(alpha = 0.20f),
                    ),
                )

                HorizontalDivider(color = divider)

                Text(
                    "Default Playback Speed",
                    color = primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.8f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                        val selected = kotlin.math.abs(defaultPlaybackSpeed - speed) < 0.02f
                        SettingsChip(
                            label = "${speed}x",
                            selected = selected,
                            accent = accent,
                            surfaceVariant = surfaceVariant,
                            primaryText = primaryText,
                            modifier = Modifier.weight(1f),
                            onClick = { onDefaultPlaybackSpeedChange(speed) },
                        )
                    }
                }

                HorizontalDivider(color = divider)

                SettingsToggleRow(
                    title = "Keep Screen On",
                    subtitle = "Stay awake during Now Playing & Visualizer",
                    checked = keepScreenOn,
                    onCheckedChange = onKeepScreenOnChange,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    accent = accent,
                )
            }

            // 3. LIBRARY & STORAGE
            SettingsSectionCard(
                eyebrow = "LIBRARY & STORAGE",
                surface = surface,
                accent = accent,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LibraryStatItem("SONGS", trackCount.toString(), primaryText, secondaryText)
                    LibraryStatItem("FAVORITES", favoriteCount.toString(), primaryText, secondaryText)
                    LibraryStatItem("HIDDEN", hiddenTrackCount.toString(), primaryText, secondaryText)
                }

                Text(
                    "Minimum Track Duration",
                    color = primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Hide short notification clips or voice notes from library",
                    color = secondaryText,
                    fontSize = 11.sp,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        0L to "All",
                        15_000L to "15s+",
                        30_000L to "30s+",
                        60_000L to "60s+",
                    ).forEach { (ms, label) ->
                        SettingsChip(
                            label = label,
                            selected = minDurationMs == ms,
                            accent = accent,
                            surfaceVariant = surfaceVariant,
                            primaryText = primaryText,
                            modifier = Modifier.weight(1f),
                            onClick = { onMinDurationChange(ms) },
                        )
                    }
                }

                HorizontalDivider(color = divider)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onRescanLibrary,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    ) {
                        Text("Rescan Library", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onRestoreHiddenTracks,
                        enabled = hiddenTrackCount > 0,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    ) {
                        Text(
                            if (hiddenTrackCount > 0) "Restore ($hiddenTrackCount)" else "Restore Hidden",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onClearRecentlyPlayed,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = secondaryText),
                ) {
                    Text("Clear Recently Played History", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onExportBackup,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    ) {
                        Text("Export Backup", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onImportBackup,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    ) {
                        Text("Import Backup", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // 4. DEVELOPER & APP DETAILS
            SettingsSectionCard(
                eyebrow = "DEVELOPER & APP DETAILS",
                surface = surface,
                accent = accent,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accent.copy(alpha = if (isDarkTheme) 0.18f else 0.12f),
                                    surfaceVariant,
                                ),
                            ),
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(accent, accent.copy(alpha = 0.68f)),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "SA",
                            color = onAccentColor(accent),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Sohail Anwar",
                            color = primaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Independent Android Developer",
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Siwan, Bihar, India · @sohaillanwar",
                            color = secondaryText,
                            fontSize = 11.sp,
                        )
                    }
                }

                DetailRow("App Version", appVersionLabel, primaryText, secondaryText)
                DetailRow("Package ID", context.packageName, primaryText, secondaryText)
                DetailRow("Tech Stack", "Kotlin · Compose · M3 · Media3", primaryText, secondaryText)
                DetailRow("License", "Apache License 2.0", primaryText, secondaryText)

                HorizontalDivider(color = divider)

                Text(
                    "LINKS & SUPPORT",
                    color = secondaryText,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Bold,
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeveloperLinkRow(
                        title = "GitHub Repository",
                        subtitle = "github.com/sohaillanwar/Motorola-Music",
                        surfaceVariant = surfaceVariant,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accent = accent,
                        onClick = { openExternalUrl(REPO_URL) },
                    )
                    DeveloperLinkRow(
                        title = "Developer Profile",
                        subtitle = "github.com/sohaillanwar",
                        surfaceVariant = surfaceVariant,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accent = accent,
                        onClick = { openExternalUrl(DEV_GITHUB_URL) },
                    )
                    DeveloperLinkRow(
                        title = "Releases & Signed APKs",
                        subtitle = "Check latest versions and release notes",
                        surfaceVariant = surfaceVariant,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accent = accent,
                        onClick = { openExternalUrl(RELEASES_URL) },
                    )
                    DeveloperLinkRow(
                        title = "Report a Bug or Request Feature",
                        subtitle = "Open an issue on GitHub",
                        surfaceVariant = surfaceVariant,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accent = accent,
                        onClick = { openExternalUrl(ISSUES_URL) },
                    )
                }

                Text(
                    "Independent open-source music player. Not affiliated with or endorsed by Motorola Mobility LLC.",
                    color = secondaryText,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                )
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun SettingsSectionCard(
    eyebrow: String,
    surface: Color,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(surface)
            .border(1.dp, accent.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            eyebrow,
            color = accent,
            fontSize = 10.sp,
            letterSpacing = 1.8.sp,
            fontWeight = FontWeight.Bold,
        )
        content()
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                color = secondaryText,
                fontSize = 11.sp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = onAccentColor(accent),
                checkedTrackColor = accent,
                uncheckedThumbColor = secondaryText,
                uncheckedTrackColor = accent.copy(alpha = 0.08f),
                uncheckedBorderColor = secondaryText.copy(alpha = 0.35f),
            ),
        )
    }
}

@Composable
private fun SettingsChip(
    label: String,
    selected: Boolean,
    accent: Color,
    surfaceVariant: Color,
    primaryText: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.copy(alpha = 0.20f) else surfaceVariant)
            .border(
                width = 1.dp,
                color = if (selected) accent else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) accent else primaryText.copy(alpha = 0.88f),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun LibraryStatItem(
    label: String,
    value: String,
    primaryText: Color,
    secondaryText: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            color = primaryText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            label,
            color = secondaryText,
            fontSize = 9.sp,
            letterSpacing = 1.sp,
        )
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    primaryText: Color,
    secondaryText: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = secondaryText, fontSize = 12.sp)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            color = primaryText,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DeveloperLinkRow(
    title: String,
    subtitle: String,
    surfaceVariant: Color,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = primaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                subtitle,
                color = secondaryText,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text("↗", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
