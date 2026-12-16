package com.rmedia.dashboard.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rmedia.dashboard.data.AppIconLoader
import com.rmedia.dashboard.data.AppSlot
import com.rmedia.dashboard.data.BuiltInApp
import com.rmedia.dashboard.ui.theme.RmRouteCyan
import com.rmedia.dashboard.ui.theme.RmTextPrimary

fun iconForBuiltIn(app: BuiltInApp): ImageVector = when (app) {
    BuiltInApp.MUSIC -> Icons.Rounded.MusicNote
    BuiltInApp.MAPS -> Icons.Rounded.Navigation
    BuiltInApp.PHONE -> Icons.Rounded.Call
    BuiltInApp.MESSAGES -> Icons.Rounded.ChatBubble
    BuiltInApp.RADIO -> Icons.Rounded.Radio
    BuiltInApp.WHATSAPP -> Icons.Rounded.Forum
}

/** Yuvarlak, 3D cam efektli ikon yuvası: ışık huzmesi, kenar parlaması ve gölge. */
@Composable
fun GlassIconBadge(
    size: Dp,
    startColor: Color,
    endColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = CircleShape
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = size * 0.16f,
                shape = shape,
                ambientColor = endColor.copy(alpha = 0.55f),
                spotColor = Color.Black.copy(alpha = 0.55f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.46f),
                        Color.White.copy(alpha = 0.13f),
                        Color.Black.copy(alpha = 0.24f)
                    ),
                    start = Offset.Zero,
                    end = Offset.Infinite
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.88f),
                        Color.White.copy(alpha = 0.20f),
                        Color.White.copy(alpha = 0.06f)
                    )
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center,
        content = {
            Canvas(Modifier.matchParentSize()) {
                val w = this.size.width
                val h = this.size.height
                // Sol üst cam parlaması
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(w * 0.30f, h * 0.24f),
                        radius = w * 0.44f
                    ),
                    radius = w * 0.44f,
                    center = Offset(w * 0.30f, h * 0.24f)
                )
                // Sağ alt renk yansıması
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(endColor.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(w * 0.72f, h * 0.82f),
                        radius = w * 0.40f
                    ),
                    radius = w * 0.40f,
                    center = Offset(w * 0.72f, h * 0.82f)
                )
            }
            content()
        }
    )
}

@Composable
fun BuiltInGlassIcon(
    app: BuiltInApp,
    size: Dp,
    modifier: Modifier = Modifier
) {
    GlassIconBadge(
        size = size,
        startColor = Color(app.startArgb),
        endColor = Color(app.endArgb),
        modifier = modifier
    ) {
        Icon(
            imageVector = iconForBuiltIn(app),
            contentDescription = app.title,
            tint = Color.White,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

/** Kartlarda kullanılan ikon: gömülü uygulamada cam ikon, harici uygulamada gerçek ikon. */
@Composable
fun SlotIcon(
    slot: AppSlot,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val builtIn = slot.builtin
    if (builtIn != null) {
        BuiltInGlassIcon(app = builtIn, size = size, modifier = modifier)
        return
    }
    val context = LocalContext.current
    val bitmap = remember(slot.packageName) {
        slot.packageName?.let { AppIconLoader.load(context, it) }
    }
    GlassIconBadge(
        size = size,
        startColor = Color(slot.startArgb),
        endColor = Color(slot.endArgb),
        modifier = modifier
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = slot.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(size * 0.68f)
                    .clip(RoundedCornerShape(size * 0.20f))
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = slot.title,
                tint = Color.White,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

/** Mini oynatıcıdaki mor-mavi gradyan nota ikonu. */
@Composable
fun GradientNoteIcon(
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val brush = Brush.linearGradient(
            colors = listOf(Color(0xFFC58BFF), Color(0xFF8B7CFF), Color(0xFF4D9BFF)),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
        val stemWidth = w * 0.105f

        // Gövdeler
        drawLine(
            brush = brush,
            start = Offset(w * 0.41f, h * 0.27f),
            end = Offset(w * 0.41f, h * 0.74f),
            strokeWidth = stemWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            brush = brush,
            start = Offset(w * 0.83f, h * 0.19f),
            end = Offset(w * 0.83f, h * 0.66f),
            strokeWidth = stemWidth,
            cap = StrokeCap.Round
        )

        // Üst bağlantı kirişi
        val beam = Path().apply {
            moveTo(w * 0.41f, h * 0.27f)
            lineTo(w * 0.83f, h * 0.19f)
            lineTo(w * 0.83f, h * 0.37f)
            lineTo(w * 0.41f, h * 0.45f)
            close()
        }
        drawPath(path = beam, brush = brush)

        // Nota başları
        rotate(degrees = -20f, pivot = Offset(w * 0.33f, h * 0.76f)) {
            drawOval(
                brush = brush,
                topLeft = Offset(w * 0.20f, h * 0.69f),
                size = Size(w * 0.28f, h * 0.185f)
            )
        }
        rotate(degrees = -20f, pivot = Offset(w * 0.75f, h * 0.68f)) {
            drawOval(
                brush = brush,
                topLeft = Offset(w * 0.62f, h * 0.61f),
                size = Size(w * 0.28f, h * 0.185f)
            )
        }
    }
}

/** Navigasyon barındaki turuncu/mavi ev ikonu. */
@Composable
fun HomeColorIcon(
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Baca
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFFFB04A), Color(0xFFF57C00))),
            topLeft = Offset(w * 0.70f, h * 0.20f),
            size = Size(w * 0.12f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )

        // Mavi gövde
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF53B9FF), Color(0xFF1E7FE8))),
            topLeft = Offset(w * 0.19f, h * 0.42f),
            size = Size(w * 0.62f, h * 0.50f),
            cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
        )

        // Beyaz kapı
        drawRoundRect(
            color = Color.White.copy(alpha = 0.94f),
            topLeft = Offset(w * 0.42f, h * 0.65f),
            size = Size(w * 0.16f, h * 0.27f),
            cornerRadius = CornerRadius(w * 0.045f, w * 0.045f)
        )

        // Turuncu çatı (graidentli kalın şerit)
        val roof = Path().apply {
            moveTo(w * 0.04f, h * 0.46f)
            lineTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.96f, h * 0.46f)
            lineTo(w * 0.86f, h * 0.57f)
            lineTo(w * 0.50f, h * 0.27f)
            lineTo(w * 0.14f, h * 0.57f)
            close()
        }
        drawPath(
            path = roof,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFC15A), Color(0xFFFF922B), Color(0xFFFF6D1A)),
                start = Offset(w * 0.5f, 0f),
                end = Offset(w * 0.5f, h)
            )
        )
        drawPath(
            path = roof,
            color = Color.White.copy(alpha = 0.22f),
            style = Stroke(width = w * 0.022f)
        )
    }
}

/** Navigasyon barındaki beyaz dört kare (Tüm Uygulamalar) ikonu. */
@Composable
fun FourSquaresIcon(
    size: Dp,
    tint: Color = RmTextPrimary,
    modifier: Modifier = Modifier
) {
    Canvas(modifier.size(size)) {
        val s = this.size.width
        val gap = s * 0.16f
        val cell = (s - gap) / 2f
        val radius = CornerRadius(cell * 0.26f, cell * 0.26f)
        for (row in 0..1) {
            for (col in 0..1) {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(col * (cell + gap), row * (cell + gap)),
                    size = Size(cell, cell),
                    cornerRadius = radius
                )
            }
        }
    }
}

/** Google Asistan ikonu: mavi, kırmızı, sarı, yeşil dört nokta. */
@Composable
fun AssistantColorIcon(
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier.size(size)) {
        val s = this.size.width
        val c = Offset(s / 2f, s / 2f)
        val dist = s * 0.235f
        val r = s * 0.225f
        drawCircle(Color(0xFF4285F4), r, Offset(c.x, c.y - dist))
        drawCircle(Color(0xFFEA4335), r, Offset(c.x + dist, c.y))
        drawCircle(Color(0xFFFBBC05), r, Offset(c.x, c.y + dist))
        drawCircle(Color(0xFF34A853), r, Offset(c.x - dist, c.y))
        drawCircle(Color.White, s * 0.085f, c)
    }
}

/** Uygulama logosundaki pembe diskli nota (üst bar ve boş ekranlar için). */
@Composable
fun RMediaMark(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF2A3166), Color(0xFF12162E)),
                    start = Offset.Zero,
                    end = Offset.Infinite
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        GradientNoteIcon(size = size * 0.62f)
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = RmRouteCyan,
                radius = this.size.width * 0.055f,
                center = Offset(this.size.width * 0.72f, this.size.height * 0.74f)
            )
        }
    }
}
