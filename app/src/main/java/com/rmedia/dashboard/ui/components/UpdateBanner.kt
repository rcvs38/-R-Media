package com.rmedia.dashboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import com.rmedia.dashboard.system.UpdateManager
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmAccentBright
import com.rmedia.dashboard.ui.theme.RmGreen
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import com.rmedia.dashboard.ui.theme.RmViolet

/**
 * Uygulama açılışında yeni sürüm bulunduğunda ekranın üstünde beliren cam efektli
 * "Yeni Sürüm Mevcut — Tek Dokunuşla Güncelle" bildirimi.
 *
 * Bildirime dokunulduğunda [onUpdate] çağrılır; APK indirilir ve Android kurulum
 * ekranı açılır. İndirme sürerken ilerleme yüzdesi ve ilerleme çubuğu gösterilir.
 */
@Composable
fun UpdateBanner(
    release: UpdateManager.ReleaseInfo,
    progress: Pair<Long, Long>?,
    error: String?,
    compact: Boolean,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val downloading = progress != null
    val total = progress?.second ?: 0L
    val downloaded = progress?.first ?: 0L
    val percent = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
    val hasKnownSize = total > 0L

    val title = "Yeni Sürüm Mevcut — Tek Dokunuşla Güncelle"
    val subtitle = when {
        error != null -> "İndirme başarısız — tekrar denemek için dokun"
        downloading -> if (hasKnownSize) {
            "v${release.versionName} indiriliyor %$percent • Kurulum ekranı açılacak"
        } else {
            "v${release.versionName} indiriliyor… • Kurulum ekranı açılacak"
        }
        else -> "v${release.versionName} hazır • APK indirilip kurulum ekranı açılır"
    }
    val subtitleColor = when {
        error != null -> Color(0xFFFF8A9A)
        downloading -> RmTextPrimary
        else -> RmTextSecondary
    }

    val outerShape = RoundedCornerShape(if (compact) 24.dp else 30.dp)

    Column(
        modifier = modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .shadow(12.dp, outerShape, clip = false)
            .clip(outerShape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xF21B1433),
                        Color(0xF2181D3A),
                        Color(0xF22A1740)
                    )
                )
            )
            .border(
                width = 1.25.dp,
                brush = Brush.horizontalGradient(
                    listOf(RmAccentBright, RmViolet, Color(0xFFFFD54F))
                ),
                shape = outerShape
            )
            .clickable(
                enabled = !downloading,
                role = Role.Button,
                onClick = onUpdate
            )
            .semantics {
                contentDescription = "Yeni sürüm mevcut, tek dokunuşla güncelle"
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (compact) 8.dp else 10.dp,
                    end = if (compact) 6.dp else 8.dp,
                    top = if (compact) 5.dp else 7.dp,
                    bottom = if (compact) 5.dp else 7.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Sol ikon: mor/pembe gradyan daire içinde güncelleme simgesi
            Box(
                modifier = Modifier
                    .size(if (compact) 30.dp else 36.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(RmAccent, Color(0xFF8E24AA), RmViolet))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = Color(0xFFFFF3C4),
                    modifier = Modifier.size(if (compact) 16.dp else 19.dp)
                )
            }

            Spacer(Modifier.width(if (compact) 8.dp else 10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = RmTextPrimary,
                    fontSize = if (compact) 10.5.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = if (compact) 13.sp else 16.sp)
                )
                Text(
                    text = subtitle,
                    color = subtitleColor,
                    fontSize = if (compact) 8.sp else 10.sp,
                    fontWeight = if (downloading) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = if (compact) 10.sp else 13.sp)
                )
            }

            if (downloading && hasKnownSize) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "%$percent",
                    color = RmGreen,
                    fontSize = if (compact) 10.sp else 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            } else if (!downloading) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = RmAccentBright,
                    modifier = Modifier.size(if (compact) 20.dp else 24.dp)
                )
            }

            Spacer(Modifier.width(if (compact) 2.dp else 4.dp))

            // Sağdaki küçük kapatma butonu (dokunma alanı rahat)
            Box(
                modifier = Modifier
                    .size(if (compact) 28.dp else 32.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.07f))
                    .clickable(role = Role.Button, onClick = onDismiss)
                    .semantics { contentDescription = "Güncelleme bildirimini kapat" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = RmTextSecondary,
                    modifier = Modifier.size(if (compact) 15.dp else 17.dp)
                )
            }
        }

        if (downloading) {
            if (hasKnownSize) {
                LinearProgressIndicator(
                    progress = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                    color = RmAccentBright,
                    trackColor = Color.White.copy(alpha = 0.1f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            } else {
                LinearProgressIndicator(
                    color = RmAccentBright,
                    trackColor = Color.White.copy(alpha = 0.1f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }
        }
    }
}
