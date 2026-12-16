package com.rmedia.dashboard.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rmedia.dashboard.data.AppSlot
import com.rmedia.dashboard.data.RightContent
import com.rmedia.dashboard.media.PlayerUiState
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmBorderGlass
import com.rmedia.dashboard.ui.theme.RmBorderSoft
import com.rmedia.dashboard.ui.theme.RmBorderSoftGlass
import com.rmedia.dashboard.ui.theme.RmBrandRed
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmPanel
import com.rmedia.dashboard.ui.theme.RmPanelGlass
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmPanelRaisedGlass
import com.rmedia.dashboard.ui.theme.RmPanelSoft
import com.rmedia.dashboard.ui.theme.RmPanelSoftGlass
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary

/**
 * Orta-sol panel: R-Media başlığı, 2x3 uygulama kartları, alt mini oynatıcı ve en altta StatusStrip.
 * Genişliğin %35'ini kaplar (kök yerleşimde weight(0.35f) ile).
 */
@Composable
fun LeftPanel(
    slots: List<AppSlot>,
    content: RightContent,
    playerState: PlayerUiState,
    dims: RmDimens,
    onSlotClick: (AppSlot) -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    onSlotLongClick: (AppSlot, Int) -> Unit = { _, _ -> },
    useGlassTheme: Boolean = false,
    showSpeed: Boolean = false,
    speedKmh: Float? = null
) {
    val compact = dims.compact
    val shape = RoundedCornerShape(dims.panelCorner)
    
    val panelBg = if (useGlassTheme) RmPanelGlass else RmPanel
    val panelBorder = if (useGlassTheme) RmBorderGlass else RmBorder
    val panelRaisedBg = if (useGlassTheme) RmPanelRaisedGlass else RmPanelRaised
    val panelSoftBg = if (useGlassTheme) RmPanelSoftGlass else RmPanelSoft
    val panelBorderSoft = if (useGlassTheme) RmBorderSoftGlass else RmBorderSoft

    val selectedSlotId: String? = when (content) {
        is RightContent.App -> slots.firstOrNull { it.builtin == content.app }?.id
        is RightContent.External -> slots.firstOrNull { it.packageName == content.packageName }?.id
        is RightContent.AppPicker -> slots.getOrNull(content.slotIndex)?.id
        else -> null
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(panelBg)
            .border(1.dp, panelBorder, shape)
            .padding(dims.panelPadding)
    ) {
        // ------------------------------------------------------------ Başlık
        Column {
            Row {
                Text(
                    text = "R-",
                    color = RmBrandRed,
                    fontSize = if (compact) 21.sp else 27.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(lineHeight = if (compact) 25.sp else 32.sp),
                    modifier = Modifier.alignByBaseline()
                )
                Text(
                    text = "Media",
                    color = Color.White,
                    fontSize = if (compact) 21.sp else 27.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp,
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(lineHeight = if (compact) 25.sp else 32.sp),
                    modifier = Modifier.alignByBaseline()
                )
            }
            Spacer(Modifier.height(if (compact) 1.dp else 2.dp))
            Text(
                text = "Bir uygulama seç, sağda açılsın",
                color = RmTextSecondary,
                fontSize = if (compact) 9.5.sp else 12.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 13.sp else 16.sp)
            )
        }

        // ------------------------------------------------------- 2 x 3 Kartlar
        val cardGap = if (compact) 6.dp else 10.dp
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = if (compact) 6.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(cardGap)
        ) {
            for (row in 0 until 3) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(cardGap)
                ) {
                    for (col in 0 until 2) {
                        val index = row * 2 + col
                        val slot = slots.getOrNull(index)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            if (slot != null) {
                                AppCard(
                                    slot = slot,
                                    selected = slot.id == selectedSlotId,
                                    compact = compact,
                                    onClick = { onSlotClick(slot) },
                                    onLongClick = { onSlotLongClick(slot, index) }
                                )
                            } else {
                                EmptyAppCard(compact = compact, useGlassTheme = useGlassTheme)
                            }
                        }
                    }
                }
            }
        }

        // ------------------------------------------------------ Mini Oynatıcı
        MiniPlayer(
            title = playerState.currentTrack?.displayName ?: "Müzik seçilmedi",
            isPlaying = playerState.isPlaying,
            compact = compact,
            onPrevious = onPrevious,
            onPlayPause = onPlayPause,
            onNext = onNext,
            useGlassTheme = useGlassTheme
        )

        // ------------------------------------------------------ StatusStrip (Saat, Hava, Pil) - Mini Player'ın hemen altı
        Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
        StatusStrip(
            dims = dims,
            showSpeed = showSpeed,
            speedKmh = speedKmh,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppCard(
    slot: AppSlot,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val shape = RoundedCornerShape(16.dp)
    val start = Color(slot.startArgb)
    val end = Color(slot.endArgb)
    val scale by animateFloatAsState(targetValue = if (selected) 1.018f else 1f, label = "appCardScale")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (selected) {
                    Modifier.shadow(
                        elevation = if (compact) 10.dp else 16.dp,
                        shape = shape,
                        ambientColor = Color.White.copy(alpha = 0.55f),
                        spotColor = Color.White.copy(alpha = 0.65f)
                    )
                } else {
                    Modifier.shadow(
                        elevation = if (compact) 2.dp else 5.dp,
                        shape = shape,
                        ambientColor = end.copy(alpha = 0.35f),
                        spotColor = Color.Black.copy(alpha = 0.35f)
                    )
                }
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(start, end),
                    start = Offset.Zero,
                    end = Offset.Infinite
                )
            )
            .drawWithCache {
                val sheen = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset.Zero,
                    radius = size.width * 1.08f
                )
                val lowerShade = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f)),
                    startY = size.height * 0.42f,
                    endY = size.height
                )
                onDrawWithContent {
                    drawContent()
                    drawRect(brush = sheen)
                    drawRect(brush = lowerShade)
                }
            }
            .border(
                width = if (selected) 2.dp else 1.dp,
                brush = if (selected) {
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White,
                            Color(0xFFEAF6FF),
                            Color.White.copy(alpha = 0.86f),
                            Color.White
                        )
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.05f))
                    )
                },
                shape = shape
            )
            .clip(shape)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics { contentDescription = "${slot.title} · Uzun basınca uygulamayı değiştir" }
            .padding(if (compact) 6.dp else 8.dp)
    ) {
        // Yatay düzen: İkon solda (26.dp), yanında boşluk (10.dp), sağında uygulama adı dikey ortalı
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            // İkon: 26.dp, solda
            SlotIcon(
                slot = slot,
                size = 26.dp
            )
            Spacer(Modifier.width(10.dp))
            // Uygulama adı: beyaz, bold, 15.sp (dar ekranda 13.sp), tek satır, ellipsis
            Text(
                text = slot.title,
                color = Color.White,
                fontSize = if (compact) 13.sp else 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    lineHeight = if (compact) 16.sp else 18.sp,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.35f),
                        offset = Offset(0f, 1f),
                        blurRadius = 4f
                    )
                ),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun EmptyAppCard(compact: Boolean, useGlassTheme: Boolean = false) {
    val shape = RoundedCornerShape(16.dp)
    val panelRaisedBg = if (useGlassTheme) RmPanelRaisedGlass else RmPanelRaised
    val panelBorder = if (useGlassTheme) RmBorderGlass else RmBorder
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(panelRaisedBg.copy(alpha = 0.55f))
            .border(1.dp, panelBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Boş kart",
            tint = RmTextSecondary.copy(alpha = 0.5f),
            modifier = Modifier.size(if (compact) 18.dp else 24.dp)
        )
    }
}

@Composable
private fun MiniPlayer(
    title: String,
    isPlaying: Boolean,
    compact: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    useGlassTheme: Boolean = false
) {
    val shape = RoundedCornerShape(16.dp)
    val panelRaisedBg = if (useGlassTheme) RmPanelRaisedGlass else RmPanelRaised
    val panelBorder = if (useGlassTheme) RmBorderGlass else RmBorder
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(panelRaisedBg)
            .border(1.dp, panelBorder, shape)
            .padding(
                horizontal = if (compact) 9.dp else 12.dp,
                vertical = if (compact) 7.dp else 10.dp
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GradientNoteIcon(size = if (compact) 18.dp else 23.dp)
            Spacer(Modifier.width(if (compact) 6.dp else 9.dp))
            Text(
                text = title,
                color = Color.White,
                fontSize = if (compact) 11.sp else 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 15.sp else 19.sp),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(if (compact) 3.dp else 6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniSideButton(
                icon = Icons.Rounded.SkipPrevious,
                size = if (compact) 30.dp else 36.dp,
                iconSize = if (compact) 17.dp else 20.dp,
                contentDescription = "Önceki parça",
                onClick = onPrevious
            )
            Spacer(Modifier.width(if (compact) 14.dp else 20.dp))
            MiniPlayPauseButton(
                isPlaying = isPlaying,
                size = if (compact) 38.dp else 48.dp,
                iconSize = if (compact) 22.dp else 27.dp,
                onClick = onPlayPause
            )
            Spacer(Modifier.width(if (compact) 14.dp else 20.dp))
            MiniSideButton(
                icon = Icons.Rounded.SkipNext,
                size = if (compact) 30.dp else 36.dp,
                iconSize = if (compact) 17.dp else 20.dp,
                contentDescription = "Sonraki parça",
                onClick = onNext
            )
        }
    }
}

@Composable
private fun MiniSideButton(
    icon: ImageVector,
    size: Dp,
    iconSize: Dp,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF0F1225))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = RmTextPrimary.copy(alpha = 0.92f),
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun MiniPlayPauseButton(
    isPlaying: Boolean,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .shadow(
                elevation = size * 0.34f,
                shape = CircleShape,
                ambientColor = RmAccent.copy(alpha = 0.75f),
                spotColor = RmAccent.copy(alpha = 0.65f)
            )
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFF0528A), RmAccent, Color(0xFFD6155B))
                )
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (isPlaying) "Duraklat" else "Oynat" },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

/** Kart içi boşluk ve hizalama için küçük yardımcı (Row içinde kullanılmaz, ileride genişletilebilir). */
@Suppress("unused")
private fun RowScope.unusedMarker() = Unit
