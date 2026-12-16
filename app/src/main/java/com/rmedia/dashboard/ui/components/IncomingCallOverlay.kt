package com.rmedia.dashboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.rmedia.dashboard.system.CallManager
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmGreen
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmPanelSoft
import com.rmedia.dashboard.ui.theme.RmRed
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import java.util.Locale

/**
 * Gelen arama tam ekran overlay'i.
 * R-Media'nin üzerine çizer; arka planı koyu yarı saydam, ortada arayan bilgisi + Yeşil Aç / Kırmızı Kapat butonları.
 */
@Composable
fun IncomingCallOverlay(
    call: CallManager.IncomingCall,
    onAnswer: () -> Unit,
    onReject: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC000000)) // Koyu yarı saydam arka plan
            .clickable { } // Dışarıya tıklama engelle
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Arayan avatarı
            Box(
                modifier = Modifier
                    .size(140.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF2E7D32), Color(0xFF43A047)),
                            start = androidx.compose.ui.geometry.Offset(0f, 0f),
                            end = androidx.compose.ui.geometry.Offset(140f, 140f)
                        )
                    )
                    .border(4.dp, Color.White.copy(alpha = 0.3f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(60.dp).align(Alignment.Center)
                )
            }

            Spacer(Modifier.height(24.dp))

            // "Gelen Arama" etiketi
            Text(
                text = "Gelen Arama",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.2.sp,
                style = TextStyle(lineHeight = 20.sp)
            )

            Spacer(Modifier.height(4.dp))

            // Arayan adı
            Text(
                text = call.contactName,
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = 34.sp)
            )

            Spacer(Modifier.height(4.dp))

            // Telefon numarası
            Text(
                text = call.number,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = 20.sp)
            )

            Spacer(Modifier.height(48.dp))

            // Yeşil Aç / Kırmızı Kapat butonları
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Kırmızı Kapat (Reddet)
                CallActionButton(
                    icon = Icons.Rounded.CallEnd,
                    label = "Kapat",
                    iconBackground = RmRed,
                    labelColor = Color.White,
                    expanded = true,
                    onClick = onReject
                )

                // Yeşil Aç (Cevapla)
                CallActionButton(
                    icon = Icons.Rounded.Call,
                    label = "Aç",
                    iconBackground = RmGreen,
                    labelColor = Color.White,
                    expanded = true,
                    onClick = onAnswer
                )
            }
        }
    }
}

/** Arama eylem butonu (Yeşil Aç / Kırmızı Kapat). */
@Composable
private fun CallActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    iconBackground: Color,
    labelColor: Color,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(iconBackground)
            .border(2.dp, Color.White.copy(alpha = 0.3f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(vertical = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = labelColor,
            modifier = Modifier.size(28.dp)
        )
        if (expanded) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                color = labelColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                style = TextStyle(lineHeight = 24.sp)
            )
        }
    }
}

/** Gelen arama bildirimi için küçük banner (uygulama içindeyken arama gelirse). */
@Composable
fun IncomingCallBanner(
    call: CallManager.IncomingCall,
    onAnswer: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1B2A1B))
            .border(1.dp, RmGreen, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF2E7D32), Color(0xFF43A047)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Gelen arama: ${call.contactName}",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = call.number,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(RmRed)
                        .clickable(role = Role.Button, onClick = onReject)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(text = "Kapat", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(RmGreen)
                        .clickable(role = Role.Button, onClick = onAnswer)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(text = "Aç", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}