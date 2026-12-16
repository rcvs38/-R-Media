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
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rmedia.dashboard.data.MapProvider
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmMapBg
import com.rmedia.dashboard.ui.theme.RmRouteCyan
import com.rmedia.dashboard.ui.theme.RmDestPink
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import com.rmedia.dashboard.ui.theme.SoraFamily
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun MapScreen(
    viewModel: RMediaViewModel,
    dims: RmDimens,
    onVoiceSearch: () -> Unit
) {
    val nav by viewModel.mapNav.collectAsStateWithLifecycle()
    val parking by viewModel.parkingLocation.collectAsStateWithLifecycle()
    val homeAddress by viewModel.homeAddress.collectAsStateWithLifecycle()
    val workAddress by viewModel.workAddress.collectAsStateWithLifecycle()
    val context = LocalContext.current
    MapContent(
        nav = nav,
        dims = dims,
        onVoiceSearch = onVoiceSearch,
        onToggleNavigation = viewModel::toggleNavigation,
        onSelectDestination = viewModel::selectMapDestination,
        onOpenProvider = { provider -> viewModel.launchExternalMaps(provider, context) },
        parkingLocation = parking,
        homeAddress = homeAddress,
        workAddress = workAddress
    )
}

/**
 * Durumsuz harita ekranı: yalnızca [nav] durumunu ve geri çağrıları alır.
 * Android Studio @Preview ve testler ViewModel olmadan bu bileşeni kullanır.
 */
@Composable
internal fun MapContent(
    nav: MapNavState,
    dims: RmDimens,
    onVoiceSearch: () -> Unit,
    onToggleNavigation: () -> Unit,
    onSelectDestination: (MapDestination) -> Unit,
    onOpenProvider: (MapProvider) -> Unit,
    parkingLocation: MapDestination? = null,
    homeAddress: String = "",
    workAddress: String = ""
) {
    val compact = dims.compact
    val destination = nav.destination

    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    fun resetViewport() {
        zoom = 1f
        pan = Offset.Zero
    }

    fun zoomBy(delta: Float) {
        val newZoom = (zoom + delta).coerceIn(1f, 3f)
        zoom = newZoom
        pan = if (newZoom <= 1.001f) Offset.Zero else clampPan(pan, newZoom, canvasSize)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dims.contentPadding),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
    ) {
        MapCanvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            destination = destination,
            navigating = nav.navigating,
            compact = compact,
            zoom = zoom,
            pan = pan,
            onTransform = { panChange, zoomChange ->
                val newZoom = (zoom * zoomChange).coerceIn(1f, 3f)
                zoom = newZoom
                pan = if (newZoom <= 1.001f) {
                    Offset.Zero
                } else {
                    clampPan(pan + panChange, newZoom, canvasSize)
                }
            },
            onSizeChanged = { canvasSize = it },
            onOpenProvider = onOpenProvider
        )

        // Hedef özeti + Başlat/Durdur hap butonu
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = destination.title,
                    color = Color.White,
                    fontSize = if (compact) 16.sp else 21.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = if (compact) 20.sp else 26.sp)
                )
                Spacer(Modifier.height(if (compact) 1.dp else 2.dp))
                Text(
                    text = if (nav.navigating) {
                        "${destination.eta} · ${destination.distance} · Rota aktif"
                    } else {
                        destination.summary
                    },
                    color = RmTextSecondary,
                    fontSize = if (compact) 10.5.sp else 13.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = if (compact) 13.sp else 17.sp)
                )
            }
            Spacer(Modifier.width(8.dp))
            StartPillButton(
                text = if (nav.navigating) "Durdur" else "Başlat",
                compact = compact,
                onClick = onToggleNavigation
            )
        }

        // Yatay kaydırılabilir hedef kapsülleri + sağda dairesel +/- zoom butonları
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Ev adresi
                if (homeAddress.isNotBlank()) {
                    val homeDest = MapDestinations.homeAddress(homeAddress)
                    DestinationCapsule(
                        destination = homeDest,
                        selected = destination.key == homeDest.key,
                        compact = compact,
                        onClick = {
                            resetViewport()
                            onSelectDestination(homeDest)
                        }
                    )
                }
                // İş adresi
                if (workAddress.isNotBlank()) {
                    val workDest = MapDestinations.workAddress(workAddress)
                    DestinationCapsule(
                        destination = workDest,
                        selected = destination.key == workDest.key,
                        compact = compact,
                        onClick = {
                            resetViewport()
                            onSelectDestination(workDest)
                        }
                    )
                }
                // Park konumu varsa
                parkingLocation?.let { parking ->
                    DestinationCapsule(
                        destination = parking,
                        selected = destination.key == parking.key,
                        compact = compact,
                        onClick = {
                            resetViewport()
                            onSelectDestination(parking)
                        }
                    )
                }
                // Hedef yoksa bilgi göster
                if (homeAddress.isBlank() && workAddress.isBlank() && parkingLocation == null) {
                    Text(
                        text = "Ev/İş adresi kaydedin veya 🅿️ park yerini kullanın",
                        color = RmTextSecondary,
                        fontSize = if (compact) 10.sp else 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
            Spacer(Modifier.width(if (compact) 5.dp else 8.dp))
            CircleZoomButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Haritayı yakınlaştır",
                size = if (compact) 27.dp else 33.dp,
                onClick = { zoomBy(0.4f) }
            )
            Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
            CircleZoomButton(
                icon = Icons.Rounded.Remove,
                contentDescription = "Haritayı uzaklaştır",
                size = if (compact) 27.dp else 33.dp,
                onClick = { zoomBy(-0.4f) }
            )
        }

        // Sol altta sesli hedef arama kapsülü
        VoiceSearchCapsule(compact = compact, onClick = onVoiceSearch)
    }
}

@Composable
private fun MapCanvas(
    modifier: Modifier,
    destination: MapDestination,
    navigating: Boolean,
    compact: Boolean,
    zoom: Float,
    pan: Offset,
    onTransform: (panChange: Offset, zoomChange: Float) -> Unit,
    onSizeChanged: (IntSize) -> Unit,
    onOpenProvider: (MapProvider) -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val currentOnTransform by rememberUpdatedState(onTransform)
    val infinite = rememberInfiniteTransition(label = "mapPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse"
    )
    val carPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9500, easing = LinearEasing), RepeatMode.Restart),
        label = "carPhase"
    )
    val shape = RoundedCornerShape(if (compact) 14.dp else 18.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(RmMapBg)
            .border(1.dp, RmBorder, shape)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged(onSizeChanged)
                .pointerInput(Unit) {
                    detectTransformGestures { _, panChange, zoomChange, _ ->
                        currentOnTransform(panChange, zoomChange)
                    }
                }
        ) {
            val canvasW = size.width
            val canvasH = size.height

            fun worldToScreen(point: Offset): Offset {
                val sx = canvasW / 1000f * zoom
                val sy = canvasH / 600f * zoom
                return Offset(
                    x = canvasW / 2f + (point.x - 500f) * sx + pan.x,
                    y = canvasH / 2f + (point.y - 300f) * sy + pan.y
                )
            }

            fun toPath(points: List<Offset>): Path {
                val pts = points.map { worldToScreen(it) }
                val path = Path()
                if (pts.isEmpty()) return path
                path.moveTo(pts.first().x, pts.first().y)
                if (pts.size == 1) return path
                if (pts.size == 2) {
                    path.lineTo(pts[1].x, pts[1].y)
                    return path
                }
                for (i in 0 until pts.size - 1) {
                    val p0 = pts[if (i == 0) 0 else i - 1]
                    val p1 = pts[i]
                    val p2 = pts[i + 1]
                    val p3 = pts[if (i + 2 >= pts.size) pts.lastIndex else i + 2]
                    val c1 = Offset(p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f)
                    val c2 = Offset(p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f)
                    path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
                }
                return path
            }

            // 1) Temiz koyu lacivert kanvas — sahte Frankfurt verisi YOK
            drawRect(color = RmMapBg)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x33080A15), Color.Transparent, Color(0x55080A15))
                )
            )

            // Hafif ızgara deseni (sadece görsel derinlik için, gerçek harita verisi değil)
            val gridSpacing = (canvasW / 8f).coerceAtLeast(40f)
            val gridColor = Color(0xFF1A2340).copy(alpha = 0.15f)
            val gridStroke = 0.5.dp.toPx()
            var x = 0f
            while (x <= canvasW) {
                drawLine(gridColor, start = Offset(x, 0f), end = Offset(x, canvasH), strokeWidth = gridStroke)
                x += gridSpacing
            }
            var y = 0f
            while (y <= canvasH) {
                drawLine(gridColor, start = Offset(0f, y), end = Offset(canvasW, y), strokeWidth = gridStroke)
                y += gridSpacing
            }

            // 2) Rota çizgisi (gerçek hedef varsa)
            val routePx = destination.route.map { worldToScreen(it) }
            val routePath = toPath(destination.route)
            val routeWidth = if (compact) 3.4.dp.toPx() else 4.6.dp.toPx()

            if (destination.route.size >= 2) {
                // Glow efekti
                drawPath(
                    path = routePath,
                    color = RmRouteCyan.copy(alpha = 0.14f),
                    style = Stroke(width = routeWidth * 3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = routePath,
                    color = RmRouteCyan.copy(alpha = 0.24f),
                    style = Stroke(width = routeWidth * 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                // Ana rota çizgisi
                drawPath(
                    path = routePath,
                    color = RmRouteCyan,
                    style = Stroke(width = routeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                // Akan kesikli çizgi (navigasyon aktifse)
                drawPath(
                    path = routePath,
                    color = Color.White.copy(alpha = 0.62f),
                    style = Stroke(
                        width = 1.1.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(
                            intervals = floatArrayOf(5.dp.toPx(), 13.dp.toPx()),
                            phase = if (navigating) -pulse * 18.dp.toPx() else 0f
                        )
                    )
                )
            }

            // 3) Başlangıç noktası (sabit merkez noktası)
            val start = worldToScreen(MapDestinations.startPoint)
            drawCircle(Color(0xFF0B0D18), radius = 9.dp.toPx(), center = start)
            drawCircle(Color.White, radius = 6.dp.toPx(), center = start)
            drawCircle(RmRouteCyan, radius = 3.4.dp.toPx(), center = start)

            // 4) Varış noktası: pembe konum dairesi
            val dest = worldToScreen(destination.endPoint)
            val ringRadius = (13f + 15f * pulse).dp.toPx()
            drawCircle(
                color = RmDestPink.copy(alpha = (1f - pulse) * 0.45f),
                radius = ringRadius,
                center = dest,
                style = Stroke(width = 1.6.dp.toPx())
            )
            drawCircle(
                color = RmDestPink.copy(alpha = 0.20f),
                radius = (if (compact) 18.dp else 22.dp).toPx(),
                center = dest
            )
            drawCircle(
                color = RmDestPink.copy(alpha = 0.30f),
                radius = (if (compact) 13.dp else 15.dp).toPx(),
                center = dest
            )
            drawCircle(
                color = RmDestPink,
                radius = (if (compact) 8.dp else 10.dp).toPx(),
                center = dest
            )
            drawCircle(
                color = Color.White,
                radius = (if (compact) 3.dp else 3.6.dp).toPx(),
                center = dest
            )

            // 5) Navigasyon aktifken rota üzerinde ilerleyen araç işareti
            if (navigating && routePx.size >= 2) {
                val sample = pointAlong(routePx, carPhase)
                val carPos = sample.first
                val angle = sample.second
                rotate(degrees = angle, pivot = carPos) {
                    drawCircle(
                        color = Color(0xFF0B0D18).copy(alpha = 0.35f),
                        radius = 9.dp.toPx(),
                        center = Offset(carPos.x + 1.dp.toPx(), carPos.y + 1.5.dp.toPx())
                    )
                    drawCircle(color = Color.White, radius = 8.dp.toPx(), center = carPos)
                    val arrow = Path().apply {
                        moveTo(carPos.x + 4.6.dp.toPx(), carPos.y)
                        lineTo(carPos.x - 3.4.dp.toPx(), carPos.y - 3.4.dp.toPx())
                        lineTo(carPos.x - 1.6.dp.toPx(), carPos.y)
                        lineTo(carPos.x - 3.4.dp.toPx(), carPos.y + 3.4.dp.toPx())
                        close()
                    }
                    drawPath(path = arrow, color = RmMapBg)
                }
            }
        }

        // Harici harita uygulamaları (sağ panel sınırlarında açılır)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(if (compact) 5.dp else 8.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            ProviderChip(
                label = "G Maps",
                dotColor = Color(0xFF4CD964),
                compact = compact,
                contentDescription = "Google Maps ile sağ pencerede aç",
                onClick = { onOpenProvider(MapProvider.GOOGLE_MAPS) }
            )
            ProviderChip(
                label = "Waze",
                dotColor = Color(0xFF33CCFF),
                compact = compact,
                contentDescription = "Waze ile sağ pencerede aç",
                onClick = { onOpenProvider(MapProvider.WAZE) }
            )
        }
    }
}

@Composable
private fun ProviderChip(
    label: String,
    dotColor: Color,
    compact: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(Color(0xFF0B0D18).copy(alpha = 0.82f))
            .border(1.dp, Color(0xFF323B68), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription }
            .padding(
                horizontal = if (compact) 6.dp else 9.dp,
                vertical = if (compact) 3.dp else 5.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 5.dp else 6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.width(if (compact) 3.dp else 5.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = if (compact) 8.sp else 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(lineHeight = if (compact) 10.sp else 12.sp)
        )
    }
}

@Composable
private fun StartPillButton(
    text: String,
    compact: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .height(if (compact) 30.dp else 38.dp)
            .shadow(
                elevation = if (compact) 5.dp else 8.dp,
                shape = shape,
                ambientColor = RmAccent.copy(alpha = 0.55f),
                spotColor = RmAccent.copy(alpha = 0.45f)
            )
            .clip(shape)
            .background(RmAccent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 17.dp else 23.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = if (compact) 12.sp else 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            style = TextStyle(lineHeight = if (compact) 16.sp else 19.sp)
        )
    }
}

@Composable
private fun DestinationCapsule(
    destination: MapDestination,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .height(if (compact) 27.dp else 34.dp)
            .clip(shape)
            .background(if (selected) Color(0xFF242B54) else Color(0xFF1A1F3B))
            .border(
                width = 1.dp,
                color = if (selected) RmRouteCyan.copy(alpha = 0.55f) else RmBorder,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 9.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = destination.emoji,
            fontSize = if (compact) 10.5.sp else 13.sp,
            style = TextStyle(lineHeight = if (compact) 13.sp else 16.sp)
        )
        Spacer(Modifier.width(if (compact) 4.dp else 5.dp))
        Text(
            text = destination.chipLabel.orEmpty(),
            color = Color.White,
            fontSize = if (compact) 10.5.sp else 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(lineHeight = if (compact) 13.sp else 16.sp)
        )
    }
}

@Composable
private fun CircleZoomButton(
    icon: ImageVector,
    contentDescription: String,
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF1A1F3B))
            .border(1.dp, RmBorder, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.50f)
        )
    }
}

@Composable
private fun VoiceSearchCapsule(
    compact: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(Color(0xFF1A1F3B))
            .border(1.dp, RmBorder, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Sesle hedef ara" }
            .padding(
                horizontal = if (compact) 11.dp else 14.dp,
                vertical = if (compact) 5.dp else 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "🎤",
            fontSize = if (compact) 11.sp else 13.sp,
            style = TextStyle(lineHeight = if (compact) 13.sp else 16.sp)
        )
        Spacer(Modifier.width(if (compact) 5.dp else 7.dp))
        Text(
            text = "Sesle ara",
            color = Color.White,
            fontSize = if (compact) 11.sp else 13.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp)
        )
    }
}

private fun clampPan(pan: Offset, zoom: Float, size: IntSize): Offset {
    if (size.width <= 0 || size.height <= 0) return pan
    val factor = 0.18f + (zoom - 1f) * 0.55f
    val maxX = size.width * factor
    val maxY = size.height * factor
    return Offset(pan.x.coerceIn(-maxX, maxX), pan.y.coerceIn(-maxY, maxY))
}

/** [points] ekran koordinatlarında bir polyline boyunca 0..1 arası ilerleme noktası ve yön açısı. */
private fun pointAlong(points: List<Offset>, fraction: Float): Pair<Offset, Float> {
    if (points.isEmpty()) return Offset.Zero to 0f
    if (points.size == 1) return points[0] to 0f

    val lengths = FloatArray(points.size - 1)
    var total = 0f
    for (i in 0 until points.size - 1) {
        val dx = points[i + 1].x - points[i].x
        val dy = points[i + 1].y - points[i].y
        val len = hypot(dx, dy)
        lengths[i] = len
        total += len
    }
    if (total <= 0f) return points[0] to 0f

    var target = fraction.coerceIn(0f, 1f) * total
    for (i in lengths.indices) {
        val len = lengths[i]
        if (target <= len || i == lengths.lastIndex) {
            val t = if (len > 0f) (target / len).coerceIn(0f, 1f) else 0f
            val p = Offset(
                points[i].x + (points[i + 1].x - points[i].x) * t,
                points[i].y + (points[i + 1].y - points[i].y) * t
            )
            val angle = Math.toDegrees(
                atan2(
                    (points[i + 1].y - points[i].y).toDouble(),
                    (points[i + 1].x - points[i].x).toDouble()
                )
            ).toFloat()
            return p to angle
        }
        target -= len
    }
    return points.last() to 0f
}
