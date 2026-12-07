
package com.sohail.motorolamusic

import android.Manifest
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

private val VisualizerBackground = Color(0xFF000000)
private val VisualizerPurple = Color(0xFFB58CFF)
private val VisualizerMuted = Color(0xFFA19BAF)
private val VisualizerCard = Color(0xFF14121B)

private enum class VisualizerStyle {
    SPECTRUM,
    WAVEFORM,
    MIRROR
}

@Composable
fun VisualizerScreen(
    controller: MediaController,
    onBack: () -> Unit,
    isDarkTheme: Boolean = true
) {
    BackHandler {
        onBack()
    }

    val context = LocalContext.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var permissionDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        permissionDenied = !granted
    }

    var style by remember {
        mutableStateOf(VisualizerStyle.SPECTRUM)
    }

    var spectrum by remember {
        mutableStateOf(FloatArray(48))
    }

    var waveform by remember {
        mutableStateOf(FloatArray(128))
    }

    var visualizerError by remember {
        mutableStateOf<String?>(null)
    }

    var visualizerReady by remember {
        mutableStateOf(false)
    }

    val background = if (isDarkTheme) {
        VisualizerBackground
    } else {
        Color(0xFFF6F4FA)
    }

    val textColor = if (isDarkTheme) {
        Color.White
    } else {
        Color(0xFF211B2B)
    }

    val mutedColor = if (isDarkTheme) {
        VisualizerMuted
    } else {
        Color(0xFF716A7B)
    }

    val cardColor = if (isDarkTheme) {
        VisualizerCard
    } else {
        Color.White
    }

    val accent = if (isDarkTheme) {
        VisualizerPurple
    } else {
        Color(0xFF7546A8)
    }

    val audioSessionId = controller.audioSessionId

    LaunchedEffect(hasPermission) {
        if (!hasPermission && !permissionDenied) {
            permissionLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }

    DisposableEffect(audioSessionId, hasPermission) {
        var audioVisualizer: Visualizer? = null
        val mainHandler = Handler(Looper.getMainLooper())

        if (hasPermission && audioSessionId > 0) {
            try {
                audioVisualizer = Visualizer(audioSessionId).apply {
                    captureSize = Visualizer.getCaptureSizeRange()[1]

                    setDataCaptureListener(
                        object : Visualizer.OnDataCaptureListener {

                            override fun onWaveFormDataCapture(
                                visualizer: Visualizer,
                                bytes: ByteArray,
                                samplingRate: Int
                            ) {
                                val values = FloatArray(bytes.size) { index ->
                                    bytes[index].toInt() / 128f
                                }

                                mainHandler.post {
                                    waveform = values
                                }
                            }

                            override fun onFftDataCapture(
                                visualizer: Visualizer,
                                bytes: ByteArray,
                                samplingRate: Int
                            ) {
                                val values = FloatArray(48)

                                for (i in values.indices) {
                                    val start = 2 + i * 2

                                    if (start + 1 < bytes.size) {
                                        val real = bytes[start].toInt()
                                        val imaginary = bytes[start + 1].toInt()

                                        val magnitude = sqrt(
                                            (real * real + imaginary * imaginary)
                                                .toFloat()
                                        )

                                        val db = if (magnitude > 0f) {
                                            20f * log10(magnitude)
                                        } else {
                                            -60f
                                        }

                                        values[i] = (
                                                (db + 60f) / 60f
                                                ).coerceIn(0f, 1f)
                                    }
                                }

                                mainHandler.post {
                                    spectrum = values
                                }
                            }
                        },
                        Visualizer.getMaxCaptureRate() / 2,
                        true,
                        true
                    )

                    enabled = true
                }

                visualizerReady = true
                visualizerError = null

            } catch (e: Exception) {
                visualizerReady = false
                visualizerError = e.message
                    ?: "Unable to initialize audio visualizer"
            }
        } else {
            visualizerReady = false
        }

        onDispose {
            try {
                audioVisualizer?.enabled = false
                audioVisualizer?.release()
            } catch (_: Exception) {
            }

            mainHandler.removeCallbacksAndMessages(null)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("‹  BACK", color = accent)
            }

            Spacer(Modifier.weight(1f))

            Text(
                "MOTOROLA MUSIC",
                color = mutedColor,
                fontSize = 10.sp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(35.dp))

        Text(
            "Audio",
            color = textColor,
            fontSize = 34.sp,
            fontWeight = FontWeight.Light
        )

        Text(
            "VISUALIZER",
            color = accent,
            fontSize = 12.sp,
            letterSpacing = 3.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(28.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardColor)
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            VisualizerStyle.entries.forEach { item ->
                val selected = style == item

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selected) accent.copy(alpha = 0.22f)
                            else Color.Transparent
                        )
                        .clickable { style = item }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        item.name,
                        color = if (selected) accent else mutedColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(25.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(25.dp))
                .background(cardColor)
                .border(
                    1.dp,
                    accent.copy(alpha = 0.18f),
                    RoundedCornerShape(25.dp)
                )
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                !hasPermission -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            if (permissionDenied) {
                                "Audio permission required"
                            } else {
                                "Waiting for permission"
                            },
                            color = textColor,
                            fontWeight = FontWeight.SemiBold
                        )

                        Spacer(Modifier.height(12.dp))

                        Button(
                            onClick = {
                                permissionDenied = false
                                permissionLauncher.launch(
                                    Manifest.permission.RECORD_AUDIO
                                )
                            }
                        ) {
                            Text("Grant permission")
                        }
                    }
                }

                audioSessionId <= 0 -> {
                    Text(
                        "Start playing music to activate the visualizer",
                        color = mutedColor
                    )
                }

                visualizerError != null -> {
                    Text(
                        "Visualizer unavailable:\n$visualizerError",
                        color = mutedColor
                    )
                }

                else -> {
                    when (style) {
                        VisualizerStyle.SPECTRUM -> {
                            SpectrumCanvas(
                                values = spectrum,
                                color = accent
                            )
                        }

                        VisualizerStyle.WAVEFORM -> {
                            WaveformCanvas(
                                values = waveform,
                                color = accent
                            )
                        }

                        VisualizerStyle.MIRROR -> {
                            MirrorCanvas(
                                values = spectrum,
                                color = accent
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (visualizerReady) Color(0xFF55D69A)
                        else mutedColor
                    )
            )

            Spacer(Modifier.width(8.dp))

            Text(
                if (visualizerReady) {
                    "AUDIO VISUALIZER ACTIVE"
                } else {
                    "WAITING FOR AUDIO"
                },
                color = mutedColor,
                fontSize = 10.sp,
                letterSpacing = 1.5.sp
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            "Enjoy your music.",
            modifier = Modifier.fillMaxWidth(),
            color = textColor,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Real-time audio visualization powered by your device audio session.",
            modifier = Modifier.fillMaxWidth(),
            color = mutedColor,
            fontSize = 11.sp
        )

        Spacer(Modifier.height(25.dp))
    }
}

@Composable
private fun SpectrumCanvas(
    values: FloatArray,
    color: Color
) {
    Canvas(Modifier.fillMaxSize()) {
        val count = values.size
        val gap = size.width * 0.012f
        val barWidth = (size.width - gap * (count - 1)) / count

        values.forEachIndexed { index, value ->
            val height = size.height * value.coerceIn(0.03f, 1f)
            val left = index * (barWidth + gap)

            drawRoundRect(
                color = color.copy(
                    alpha = 0.45f + value * 0.55f
                ),
                topLeft = androidx.compose.ui.geometry.Offset(
                    left,
                    size.height - height
                ),
                size = androidx.compose.ui.geometry.Size(
                    barWidth,
                    height
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    barWidth / 2,
                    barWidth / 2
                )
            )
        }
    }
}

@Composable
private fun WaveformCanvas(
    values: FloatArray,
    color: Color
) {
    Canvas(Modifier.fillMaxSize()) {
        if (values.isEmpty()) return@Canvas

        val path = Path()
        val centerY = size.height / 2f
        val step = size.width / (values.size - 1).coerceAtLeast(1)

        values.forEachIndexed { index, value ->
            val x = index * step
            val y = centerY + value.coerceIn(-1f, 1f) *
                    size.height * 0.42f

            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }

        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        )
    }
}

@Composable
private fun MirrorCanvas(
    values: FloatArray,
    color: Color
) {
    Canvas(Modifier.fillMaxSize()) {
        val count = values.size
        val gap = size.width * 0.012f
        val barWidth = (size.width - gap * (count - 1)) / count
        val centerY = size.height / 2f

        values.forEachIndexed { index, value ->
            val height = size.height * 0.42f *
                    value.coerceIn(0.03f, 1f)

            val left = index * (barWidth + gap)

            drawRoundRect(
                color = color.copy(alpha = 0.8f),
                topLeft = androidx.compose.ui.geometry.Offset(
                    left,
                    centerY - height
                ),
                size = androidx.compose.ui.geometry.Size(
                    barWidth,
                    height
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    barWidth / 2,
                    barWidth / 2
                )
            )

            drawRoundRect(
                color = color.copy(alpha = 0.4f),
                topLeft = androidx.compose.ui.geometry.Offset(
                    left,
                    centerY
                ),
                size = androidx.compose.ui.geometry.Size(
                    barWidth,
                    height
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    barWidth / 2,
                    barWidth / 2
                )
            )
        }
    }
}
