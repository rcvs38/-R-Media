package com.rmedia.dashboard.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rmedia.dashboard.data.RightContent
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBadgeYellow
import com.rmedia.dashboard.ui.theme.RmBellYellow
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmPanel
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import com.rmedia.dashboard.ui.theme.RmDimens

@Composable
fun NavRail(
    content: RightContent,
    unreadCount: Int,
    dims: RmDimens,
    onHome: () -> Unit,
    onAllApps: () -> Unit,
    onAssistant: () -> Unit,
    onNotifications: () -> Unit,
    onSettings: () -> Unit,
    onMic: () -> Unit,
    onParking: () -> Unit
) {
    val compact = dims.compact
    val shape = RoundedCornerShape(dims.panelCorner)
    Column(
        modifier = Modifier
            .width(dims.railWidth)
            .fillMaxHeight()
            .clip(shape)
            .background(RmPanel)
            .border(1.dp, RmBorder, shape)
            .padding(horizontal = 3.dp, vertical = if (compact) 5.dp else 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)
    ) {
        // 1) Turuncu/mavi ev — Ana Sayfa
        RailButton(
            selected = content is RightContent.Home,
            selectedAccent = false,
            size = dims.railIcon,
            contentDescription = "Ana Sayfa",
            onClick = onHome
        ) {
            HomeColorIcon(size = dims.railIcon * 0.62f)
        }

        // 2) Beyaz dört kare — Tüm Uygulamalar
        RailButton(
            selected = content is RightContent.AllApps,
            size = dims.railIcon,
            contentDescription = "Tüm Uygulamalar",
            onClick = onAllApps
        ) {
            FourSquaresIcon(
                size = dims.railIcon * 0.47f,
                tint = if (content is RightContent.AllApps) Color.White else RmTextPrimary
            )
        }

        // 3) Google Asistan + "Hey Google"
        AssistantRailButton(
            iconSize = dims.railIcon,
            compact = compact,
            onClick = onAssistant
        )

        // 4) Sarı zil + canlı okunmamış rozeti
        Box(contentAlignment = Alignment.Center) {
            RailButton(
                selected = content is RightContent.Notifications,
                size = dims.railIcon,
                contentDescription = "Bildirimler",
                onClick = onNotifications
            ) {
                Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = null,
                    tint = RmBellYellow,
                    modifier = Modifier.size(dims.railIcon * 0.55f)
                )
            }
            if (unreadCount > 0) {
                val badgeHeight: Dp = if (compact) 15.dp else 18.dp
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-3).dp)
                        .height(badgeHeight)
                        .defaultMinSize(minWidth = badgeHeight)
                        .clip(CircleShape)
                        .background(RmBadgeYellow)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                        color = Color(0xFF0B0D18),
                        style = TextStyle(
                            fontSize = if (compact) 8.5.sp else 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 11.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        // 5) 🅿️ Park Yeri Bul / Kaydet butonu (Zil ile Ayarlar arası)
        ParkingRailButton(
            size = dims.railIcon,
            compact = compact,
            onClick = onParking
        )

        Spacer(Modifier.weight(1f))

        // 6) Gri dişli — Ayarlar
        RailButton(
            selected = content is RightContent.Settings,
            size = dims.railIcon,
            contentDescription = "Ayarlar",
            onClick = onSettings
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                tint = if (content is RightContent.Settings) Color.White else Color(0xFF8E96B8),
                modifier = Modifier.size(dims.railIcon * 0.52f)
            )
        }

        // 7) Pembe/kırmızı çerçeveli mikrofon butonu
        MicOrbButton(
            size = if (compact) 34.dp else 42.dp,
            onClick = onMic
        )
        if (compact) Spacer(Modifier.height(1.dp))
    }
}

@Composable
private fun ParkingRailButton(
    size: Dp,
    compact: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(size * 0.30f)
    RailButton(
        selected = false,
        size = size,
        contentDescription = "Park Yeri Bul / Kaydet",
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(Color(0xFF1E3A2A))
                .border(1.dp, Color(0xFF7FE8D0).copy(alpha = 0.4f), shape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalParking,
                contentDescription = null,
                tint = Color(0xFF7FE8D0),
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

@Composable
private fun RailButton(
    selected: Boolean,
    size: Dp,
    contentDescription: String,
    onClick: () -> Unit,
    selectedAccent: Boolean = true,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(size * 0.30f)
    val bg = when {
        selected && selectedAccent -> RmAccent.copy(alpha = 0.92f)
        selected -> Color.White.copy(alpha = 0.10f)
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .then(
                if (selected) {
                    Modifier.border(1.dp, Color.White.copy(alpha = 0.20f), shape)
                } else {
                    Modifier
                }
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun AssistantRailButton(
    iconSize: Dp,
    compact: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(iconSize * 0.30f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(if (compact) 12.dp else 14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 1.dp)
            .semantics { contentDescription = "Hey Google sesli asistan" }
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(shape)
                .background(RmPanelRaised.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            AssistantColorIcon(size = iconSize * 0.56f)
        }
        Spacer(Modifier.height(if (compact) 1.dp else 2.dp))
        Text(
            text = "Hey Google",
            color = RmTextSecondary,
            fontSize = if (compact) 7.sp else 8.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
            style = TextStyle(lineHeight = if (compact) 8.sp else 10.sp)
        )
    }
}

@Composable
private fun MicOrbButton(
    size: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Sesli asistanı başlat" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.matchParentSize()) {
            val radius = this.size.minDimension / 2f
            val stroke = 2.dp.toPx()
            // Pembe → kırmızı gradyan çerçeve
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFFFF4D86),
                        Color(0xFFFF1744),
                        Color(0xFFFF4081),
                        Color(0xFFFF1744),
                        Color(0xFFFF4D86)
                    )
                ),
                radius = radius - stroke / 2f,
                style = Stroke(width = stroke)
            )
            // Koyu iç daire
            drawCircle(
                color = Color(0xFF1A1D35),
                radius = radius - stroke - 1.dp.toPx()
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(this.size.width * 0.34f, this.size.height * 0.28f),
                    radius = this.size.width * 0.55f
                ),
                radius = radius - stroke - 1.dp.toPx()
            )
        }
        Icon(
            imageVector = Icons.Rounded.Mic,
            contentDescription = null,
            tint = Color(0xFFFF7099),
            modifier = Modifier.size(size * 0.44f)
        )
    }
}
