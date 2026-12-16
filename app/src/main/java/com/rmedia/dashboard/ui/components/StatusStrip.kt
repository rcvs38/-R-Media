package com.rmedia.dashboard.ui.components

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rmedia.dashboard.ui.theme.RmBatteryGreen
import com.rmedia.dashboard.ui.theme.RmBorderSoft
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmSignalCyan
import androidx.compose.foundation.shape.RoundedCornerShape as StripShape
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Sağ panelin altındaki koyu durum şeridi:
 * hava durumu + 8°, LTE + 4 çubuk turkuaz sinyal, yeşil pil ve gerçek sistem saati.
 */
@Composable
fun StatusStrip(
    dims: RmDimens,
    modifier: Modifier = Modifier,
    showSpeed: Boolean = false,
    speedKmh: Float? = null
) {
    val compact = dims.compact
    val time by produceState(initialValue = LocalTime.now()) {
        while (true) {
            value = LocalTime.now()
            delay(500L)
        }
    }
    val batteryPercent = rememberBatteryPercent()
    val clock = String.format(Locale.US, "%02d:%02d", time.hour, time.minute)
    val shape = RoundedCornerShape(if (compact) 12.dp else 16.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(dims.statusHeight)
            .clip(shape)
            .background(Color(0xFF0D1020))
            .border(1.dp, RmBorderSoft, shape)
            .padding(horizontal = if (compact) 10.dp else 16.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // İsteğe bağlı canlı GPS hız göstergesi (km/h) — ayarlardan açılır.
        if (showSpeed) {
            val speedShape = StripShape(50)
            val speedText = if (speedKmh != null) "${speedKmh.roundToInt()} km/h" else "-- km/h"
            Row(
                modifier = Modifier
                    .clip(speedShape)
                    .background(Color(0xFF16203A))
                    .border(1.dp, Color(0xFF35C8E8).copy(alpha = 0.5f), speedShape)
                    .padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 2.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🚗",
                    fontSize = if (compact) 9.sp else 11.sp,
                    style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = speedText,
                    color = RmTextPrimary,
                    fontSize = if (compact) 10.sp else 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(lineHeight = 16.sp)
                )
            }
            Spacer(Modifier.weight(1f))
        }

        // Hava durumu ikonu + sıcaklık
        Icon(
            imageVector = Icons.Rounded.Cloud,
            contentDescription = "Hava durumu",
            tint = Color(0xFFA4BEF7),
            modifier = Modifier.size(if (compact) 15.dp else 19.dp)
        )
        Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
        Text(
            text = "8°",
            color = RmTextPrimary,
            fontSize = if (compact) 11.5.sp else 14.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(lineHeight = 16.sp)
        )

        Spacer(Modifier.width(if (compact) 9.dp else 17.dp))

        // LTE + 4 çubuk turkuaz sinyal
        Text(
            text = "LTE",
            color = RmTextPrimary,
            fontSize = if (compact) 10.5.sp else 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp,
            style = TextStyle(lineHeight = 16.sp)
        )
        Spacer(Modifier.width(if (compact) 5.dp else 7.dp))
        SignalBars(compact = compact)

        Spacer(Modifier.width(if (compact) 9.dp else 17.dp))

        // Yeşil yatay pil
        BatteryIndicator(level = batteryPercent, compact = compact)

        Spacer(Modifier.width(if (compact) 9.dp else 17.dp))

        // Gerçek sistem saati
        Text(
            text = clock,
            color = Color.White,
            fontSize = if (compact) 18.sp else 23.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.2.sp,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(lineHeight = if (compact) 22.sp else 27.sp)
        )
    }
}

@Composable
private fun SignalBars(compact: Boolean) {
    Canvas(
        modifier = Modifier
            .width(if (compact) 17.dp else 21.dp)
            .height(if (compact) 12.dp else 16.dp)
    ) {
        val barCount = 4
        val gap = size.width * 0.085f
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val radius = CornerRadius(barWidth * 0.42f, barWidth * 0.42f)
        for (i in 0 until barCount) {
            val fraction = 0.40f + 0.20f * i
            val barHeight = size.height * fraction
            drawRoundRect(
                color = RmSignalCyan,
                topLeft = Offset(i * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = radius
            )
        }
    }
}

@Composable
private fun BatteryIndicator(level: Int, compact: Boolean) {
    val width = if (compact) 25.dp else 33.dp
    val height = if (compact) 12.dp else 15.dp
    val outline = Color(0xFFC3CBE8)
    Canvas(modifier = Modifier.size(width = width, height = height)) {
        val nubWidth = size.width * 0.075f
        val bodyWidth = size.width - nubWidth - 1.dp.toPx()
        val stroke = 1.5.dp.toPx()
        val corner = CornerRadius(size.height * 0.28f, size.height * 0.28f)

        // Gövde çerçevesi
        drawRoundRect(
            color = outline,
            topLeft = Offset(0f, 0f),
            size = Size(bodyWidth, size.height),
            cornerRadius = corner,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke)
        )
        // Sağdaki pil ucu
        drawRoundRect(
            color = outline,
            topLeft = Offset(bodyWidth + 0.5.dp.toPx(), size.height * 0.30f),
            size = Size(nubWidth, size.height * 0.40f),
            cornerRadius = CornerRadius(nubWidth * 0.5f, nubWidth * 0.5f)
        )
        // Yeşil doluluk
        val padding = 2.3.dp.toPx()
        val innerWidth = (bodyWidth - padding * 2f).coerceAtLeast(0f)
        val innerHeight = (size.height - padding * 2f).coerceAtLeast(0f)
        val fraction = (level.coerceIn(8, 100)) / 100f
        drawRoundRect(
            color = RmBatteryGreen,
            topLeft = Offset(padding, padding),
            size = Size(innerWidth * fraction, innerHeight),
            cornerRadius = CornerRadius(innerHeight * 0.25f, innerHeight * 0.25f)
        )
    }
}

@Composable
private fun rememberBatteryPercent(): Int {
    val context = LocalContext.current
    val state by produceState(initialValue = readBatteryPercent(context)) {
        while (true) {
            value = readBatteryPercent(context)
            delay(20_000L)
        }
    }
    return state
}

private fun readBatteryPercent(context: Context): Int {
    return runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) (level * 100f / scale).toInt().coerceIn(0, 100) else 76
    }.getOrDefault(76)
}
