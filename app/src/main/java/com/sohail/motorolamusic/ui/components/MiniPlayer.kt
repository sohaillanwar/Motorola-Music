package com.sohail.motorolamusic.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sohail.motorolamusic.ui.theme.onAccentColor

@Composable
fun MiniPlayer(
    title: String,
    artist: String,
    artwork: Uri?,
    isPlaying: Boolean,
    progress: Float,
    titleColor: Color,
    subtitleColor: Color,
    tileColor: Color,
    accent: Color,
    onOpen: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(23.dp)
    var dragDelta by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mini_player")
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.20f),
                        tileColor,
                        tileColor.copy(alpha = 0.96f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                color = accent.copy(alpha = 0.22f),
                shape = cardShape,
            )
            .pointerInput(onNext, onPrevious) {
                detectHorizontalDragGestures(
                    onDragStart = { dragDelta = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragDelta += dragAmount
                    },
                    onDragEnd = {
                        when {
                            dragDelta < -70f -> onNext()
                            dragDelta > 70f -> onPrevious()
                        }
                        dragDelta = 0f
                    },
                    onDragCancel = { dragDelta = 0f },
                )
            }
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.15f)),
            ) {
                AsyncImage(
                    model = artwork,
                    contentDescription = "Current album artwork",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                if (artwork == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("♫", color = accent, fontSize = 28.sp)
                    }
                }
            }

            Spacer(Modifier.width(9.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpen),
            ) {
                Text(
                    "NOW PLAYING",
                    color = accent,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    title,
                    color = titleColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    artist,
                    color = subtitleColor,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onPrevious,
                modifier = Modifier
                    .size(35.dp)
                    .testTag("mini_player_previous"),
            ) {
                Text("⏮", color = titleColor, fontSize = 17.sp)
            }

            Box(
                modifier = Modifier
                    .size(43.dp)
                    .testTag("mini_player_play_pause")
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(accent, accent.copy(alpha = 0.72f)),
                        ),
                    )
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (isPlaying) "Ⅱ" else "▶",
                    color = onAccentColor(accent),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .size(35.dp)
                    .testTag("mini_player_next"),
            ) {
                Text("⏭", color = titleColor, fontSize = 17.sp)
            }
        }

        if (progress > 0f) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = accent,
                trackColor = accent.copy(alpha = 0.14f),
            )
        }
    }
}
