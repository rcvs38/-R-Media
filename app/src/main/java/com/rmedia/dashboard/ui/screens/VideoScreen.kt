package com.rmedia.dashboard.ui.screens

import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.rmedia.dashboard.data.RightContent
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import kotlinx.coroutines.delay

/**
 * Sağ panelde kenardan kenara, en-boy oranını bozmadan tam sığdırılmış (RESIZE_MODE_FIT)
 * Media3 ExoPlayer video oynatıcısı. Görüntüye dokunmak kontrol çubuğunu / üst barı gösterir-gizler.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoScreen(
    viewModel: RMediaViewModel,
    content: RightContent.Video,
    onToggleChrome: () -> Unit = {}
) {
    val context = LocalContext.current
    val state by viewModel.video.state.collectAsStateWithLifecycle()
    val player = viewModel.video.currentPlayer ?: remember { viewModel.video.ensurePlayer() }
    var controlsVisible by remember { mutableStateOf(true) }
    var sliderFraction by remember { mutableStateOf<Float?>(null) }

    // İçerikten çıkılınca video oynatımı durur (oynatıcı örneği yeniden kullanılabilir kalır).
    DisposableEffect(Unit) {
        onDispose { runCatching { viewModel.video.stop() } }
    }

    // Oynatma sırasında ilerleme çubuğunu düzenli olarak güncelle.
    LaunchedEffect(state.isPlaying) {
        while (state.isPlaying) {
            viewModel.video.syncPosition()
            delay(400L)
        }
    }

    val duration = state.durationMs.takeIf { it > 0L } ?: content.video.durationMs
    val position = state.positionMs.coerceAtLeast(0L)
    val realFraction = if (duration > 0L) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val fraction = sliderFraction ?: realFraction

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
                onToggleChrome()
            }
    ) {
        // Kenardan kenara video yüzeyi
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(AndroidColor.BLACK)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    this.player = player
                }
            },
            update = { view ->
                if (view.player !== player) view.player = player
            },
            modifier = Modifier.fillMaxSize()
        )

        if (controlsVisible) {
            // Üstte başlık şeridi (video tam ekranda üst bar gizlendiğinde bilgiyi burada gösterir)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xCC05060E), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = content.video.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = 18.sp)
                )
            }

            // Altta oynatma kontrolleri
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xE605060E))
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(0xFFF0528A), RmAccent, Color(0xFFD6155B))))
                        .clickable(role = Role.Button) { viewModel.video.togglePlayPause() }
                        .semantics { contentDescription = if (state.isPlaying) "Duraklat" else "Oynat" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = formatTime((fraction * duration).toLong()),
                    color = RmTextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Slider(
                    value = fraction,
                    onValueChange = { sliderFraction = it },
                    onValueChangeFinished = {
                        val target = sliderFraction
                        if (target != null && duration > 0L) viewModel.video.seekTo((target * duration).toLong())
                        sliderFraction = null
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = RmAccent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.20f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                )
                Text(
                    text = formatTime(duration),
                    color = RmTextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Suppress("unused")
private val unusedBorder = RmBorder
