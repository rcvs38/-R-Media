package com.rmedia.dashboard.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rmedia.dashboard.media.RadioStation
import com.rmedia.dashboard.media.RadioUiState
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmBorderSoft
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import com.rmedia.dashboard.ui.theme.RmTextTertiary
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun RadioScreen(
    viewModel: RMediaViewModel,
    dims: RmDimens
) {
    val state by viewModel.radio.state.collectAsStateWithLifecycle()
    RadioContent(
        state = state,
        stations = viewModel.radio.stations,
        dims = dims,
        onToggle = { station -> viewModel.radio.toggle(station) }
    )
}

/** Radyo ekranının ViewModel'siz hali; @Preview ve testlerde kullanılır. */
@Composable
internal fun RadioContent(
    state: RadioUiState,
    stations: List<RadioStation>,
    dims: RmDimens,
    onToggle: (RadioStation) -> Unit
) {
    val compact = dims.compact
    val current = state.station

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dims.contentPadding),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
    ) {
        // ---------------------------------------------- Şimdi çalan radyo
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(if (compact) 14.dp else 17.dp))
                .background(
                    Brush.linearGradient(
                        colors = if (current != null) {
                            listOf(Color(current.accentStart).copy(alpha = 0.80f), Color(current.accentEnd).copy(alpha = 0.62f), Color(0xFF1A1F3E))
                        } else {
                            listOf(Color(0xFF2A2148), Color(0xFF1A1F3E))
                        },
                        start = Offset.Zero,
                        end = Offset.Infinite
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(if (compact) 14.dp else 17.dp))
                .padding(
                    horizontal = if (compact) 11.dp else 15.dp,
                    vertical = if (compact) 8.dp else 11.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 36.dp else 46.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.28f))
                    .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Radio,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 19.dp else 24.dp)
                )
            }
            Spacer(Modifier.width(if (compact) 9.dp else 12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        current == null -> "Canlı Radyo"
                        state.isBuffering -> "${current.name} · Bağlanıyor…"
                        state.isPlaying -> "${current.name} · Canlı"
                        else -> "${current.name} · Duraklatıldı"
                    },
                    color = Color.White,
                    fontSize = if (compact) 12.5.sp else 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = if (compact) 15.sp else 19.sp)
                )
                Text(
                    text = state.error ?: current?.genre ?: "Bir istasyon seç ve dinlemeye başla",
                    color = if (state.error != null) Color(0xFFFFD0D6) else Color.White.copy(alpha = 0.78f),
                    fontSize = if (compact) 9.5.sp else 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
                )
            }
            if (state.isBuffering) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                )
            } else if (state.isPlaying) {
                RadioEqualizer(compact = compact)
            }
        }

        // ---------------------------------------------------- İstasyon listesi
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
            contentPadding = PaddingValues(bottom = 2.dp)
        ) {
            items(stations, key = { it.id }) { station ->
                StationCard(
                    station = station,
                    isActive = current?.id == station.id,
                    isPlaying = current?.id == station.id && state.isPlaying,
                    isBuffering = current?.id == station.id && state.isBuffering,
                    compact = compact,
                    onClick = { onToggle(station) }
                )
            }
        }
    }
}

@Composable
private fun StationCard(
    station: RadioStation,
    isActive: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(if (compact) 12.dp else 15.dp)
    val start = Color(station.accentStart)
    val end = Color(station.accentEnd)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isActive) RmPanelRaised else Color(0xFF181C35))
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) start.copy(alpha = 0.85f) else RmBorderSoft,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${station.name} istasyonunu ${if (isPlaying) "duraklat" else "çal"}" }
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 30.dp else 38.dp)
                .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
                .background(Brush.linearGradient(listOf(start, end))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = station.name.take(1).uppercase(),
                color = Color.White,
                fontSize = if (compact) 13.sp else 16.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(lineHeight = if (compact) 15.sp else 19.sp)
            )
        }
        Spacer(Modifier.width(if (compact) 7.dp else 9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = station.name,
                color = Color.White,
                fontSize = if (compact) 11.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 13.sp else 16.sp)
            )
            Text(
                text = station.genre,
                color = RmTextTertiary,
                fontSize = if (compact) 8.sp else 9.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 10.sp else 12.sp)
            )
        }
        Spacer(Modifier.width(5.dp))
        // Oynat / duraklat yuvarlağı
        Box(
            modifier = Modifier
                .size(if (compact) 27.dp else 33.dp)
                .then(
                    if (isActive && isPlaying) {
                        Modifier.shadow(
                            elevation = if (compact) 5.dp else 7.dp,
                            shape = CircleShape,
                            ambientColor = RmAccent.copy(alpha = 0.6f),
                            spotColor = RmAccent.copy(alpha = 0.5f)
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(
                    if (isActive && (isPlaying || isBuffering)) {
                        Brush.verticalGradient(listOf(Color(0xFFF0528A), RmAccent))
                    } else {
                        Brush.verticalGradient(listOf(RmPanelRaised, RmPanelRaised))
                    }
                )
                .border(1.dp, if (isActive) Color.White.copy(alpha = 0.35f) else RmBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (isActive && isBuffering) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 1.8.dp,
                    modifier = Modifier.size(if (compact) 13.dp else 16.dp)
                )
            } else {
                Icon(
                    imageVector = if (isActive && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (isActive && isPlaying) Color.White else RmTextPrimary,
                    modifier = Modifier.size(if (compact) 16.dp else 20.dp)
                )
            }
        }
    }
}

/** Çalan radyo için hareketli 4 çubuklu ekolayzır. */
@Composable
private fun RadioEqualizer(compact: Boolean) {
    val transition = rememberInfiniteTransition(label = "radioEq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2832f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    Canvas(
        modifier = Modifier
            .width(if (compact) 22.dp else 28.dp)
            .height(if (compact) 16.dp else 20.dp)
    ) {
        val bars = 4
        val gap = size.width * 0.14f
        val barWidth = (size.width - gap * (bars - 1)) / bars
        val radius = CornerRadius(barWidth * 0.45f, barWidth * 0.45f)
        for (i in 0 until bars) {
            val wave = abs(sin(phase + i * 0.85f))
            val fraction = 0.28f + 0.72f * wave
            val barHeight = size.height * fraction
            drawRoundRect(
                color = Color.White.copy(alpha = 0.92f),
                topLeft = Offset(i * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = radius
            )
        }
    }
}

/** Radyo ekranında kullanılmayan ancak başka ekranlarda gerekebilecek sabit renk. */
@Suppress("unused")
private val radioIdleTint = RmTextSecondary
