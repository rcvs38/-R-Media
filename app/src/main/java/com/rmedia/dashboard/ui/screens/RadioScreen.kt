package com.rmedia.dashboard.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rmedia.dashboard.R
import com.rmedia.dashboard.media.RadioManager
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
import com.rmedia.dashboard.ui.theme.RmBrandRed
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun RadioScreen(
    viewModel: RMediaViewModel,
    dims: RmDimens
) {
    val radio = viewModel.radio
    val state by radio.state.collectAsStateWithLifecycle()
    val filteredStations by radio.filteredStations.collectAsStateWithLifecycle()
    val allStations by radio.allStations.collectAsStateWithLifecycle()
    val isLoading by radio.isLoading.collectAsStateWithLifecycle()
    val loadError by radio.loadError.collectAsStateWithLifecycle()
    val currentFilter by radio.currentFilter.collectAsStateWithLifecycle()
    val searchQuery by radio.searchQuery.collectAsStateWithLifecycle()
    val favorites by radio.repo.favorites.collectAsStateWithLifecycle()

    RadioContent(
        state = state,
        stations = filteredStations,
        allStations = allStations,
        isLoading = isLoading,
        loadError = loadError,
        currentFilter = currentFilter,
        searchQuery = searchQuery,
        favorites = favorites,
        dims = dims,
        onToggle = { station -> radio.toggle(station) },
        onFilterChange = { filter -> radio.setFilter(filter) },
        onSearchChange = { query -> radio.setSearchQuery(query) },
        onFavoriteToggle = { station -> radio.toggleFavorite(station) },
        isFavorite = { station -> radio.isFavorite(station) }
    )
}

/** Radyo ekranının ana içeriği - Yeni düzen: Üstte filtre çipleri, arama, altta LazyColumn listesi. */
@Composable
internal fun RadioContent(
    state: RadioUiState,
    stations: List<RadioStation>,
    allStations: List<RadioStation>,
    isLoading: Boolean,
    loadError: String?,
    currentFilter: RadioManager.FilterType,
    searchQuery: String,
    favorites: Set<String>,
    dims: RmDimens,
    onToggle: (RadioStation) -> Unit,
    onFilterChange: (RadioManager.FilterType) -> Unit,
    onSearchChange: (String) -> Unit,
    onFavoriteToggle: (RadioStation) -> Unit,
    isFavorite: (RadioStation) -> Boolean
) {
    val compact = dims.compact
    val current = state.station
    var searchText by remember { mutableStateOf(searchQuery) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // ---------------------------------------------- Şimdi çalan radyo kartı
        NowPlayingCard(
            state = state,
            current = current,
            compact = compact,
            dims = dims
        )

        // ---------------------------------------------------- Ülke filtre çipleri (Yatay, height 40dp, weight YOK)
        FilterChipsRow(
            currentFilter = currentFilter,
            compact = compact,
            favoritesCount = favorites.size,
            onFilterChange = onFilterChange
        )

        // ---------------------------------------------------- Arama kutusu (height 48dp)
        SearchBar(
            searchText = searchText,
            compact = compact,
            onSearchChange = { text ->
                searchText = text
                onSearchChange(text)
            },
            onClear = { searchText = ""; onSearchChange("") }
        )

        // ---------------------------------------------------- Radyo İstasyon Listesi (LazyColumn - kalan alanı kaplar)
        if (isLoading) {
            LoadingIndicator(compact = compact, modifier = Modifier.weight(1f).fillMaxWidth())
        } else if (loadError != null) {
            ErrorMessage(
                message = loadError,
                compact = compact,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            StationList(
                stations = stations,
                currentStation = current,
                isPlaying = state.isPlaying,
                isBuffering = state.isBuffering,
                compact = compact,
                dims = dims,
                isFavorite = isFavorite,
                onStationClick = onToggle,
                onFavoriteClick = onFavoriteToggle,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }
}

/** Şimdi çalan radyo kartı. */
@Composable
private fun NowPlayingCard(
    state: RadioUiState,
    current: RadioStation?,
    compact: Boolean,
    dims: RmDimens
) {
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
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = when {
                    current == null -> "Canlı Dünya Radyosu"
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
                text = state.error ?: current?.genre ?: "Ülke/filtre seçin ve bir istasyona dokunun",
                color = if (state.error != null) Color(0xFFFFD0D6) else Color.White.copy(alpha = 0.78f),
                fontSize = if (compact) 9.5.sp else 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
            )
            if (current != null) {
                Text(
                    text = "${current.countryFlag} ${current.bitrateDisplay}",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = if (compact) 8.sp else 9.5.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = if (compact) 10.sp else 12.sp)
                )
            }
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
}

/** Ülke filtre çipleri: Türkiye, Almanya, Dünya, Favoriler - Yatay Row, height 40dp, weight YOK. */
@Composable
private fun FilterChipsRow(
    currentFilter: RadioManager.FilterType,
    compact: Boolean,
    favoritesCount: Int,
    onFilterChange: (RadioManager.FilterType) -> Unit
) {
    val chips = listOf(
        RadioManager.FilterType.TURKEY to "🇹🇷 Türkiye",
        RadioManager.FilterType.GERMANY to "🇩🇪 Almanya",
        RadioManager.FilterType.WORLD to "🌍 Dünya",
        RadioManager.FilterType.FAVORITES to "⭐ Favoriler ($favoritesCount)"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        chips.forEach { (filter, label) ->
            val isSelected = currentFilter == filter
            FilterChip(
                label = label,
                selected = isSelected,
                compact = compact,
                onClick = { onFilterChange(filter) }
            )
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(shape)
            .background(if (selected) Color(RmAccent.value) else Color(0xFF1E2440))
            .border(1.dp, if (selected) Color.White.copy(alpha = 0.3f) else RmBorderSoft, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 16.dp)
            .semantics { contentDescription = "$label filtresi${if (selected) " seçili" else ""}" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
            fontSize = if (compact) 11.sp else 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(lineHeight = if (compact) 14.sp else 16.sp)
        )
    }
}

/** Arama çubuğu - height 56dp minimum (placeholder yazısının altı kesilmesin). */
@Composable
private fun SearchBar(
    searchText: String,
    compact: Boolean,
    onSearchChange: (String) -> Unit,
    onClear: () -> Unit
) {
    val shape = RoundedCornerShape(if (compact) 10.dp else 12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(Color(0xFF1E2440))
            .border(1.dp, RmBorderSoft, shape)
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 4.dp else 6.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = RmTextSecondary,
            modifier = Modifier.size(if (compact) 18.dp else 22.dp).padding(end = 8.dp)
        )
        OutlinedTextField(
            value = searchText,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 44.dp else 48.dp),
            singleLine = true,
            label = { Text("Radyo adı veya şehir ara...", color = RmTextSecondary, fontSize = if (compact) 11.sp else 13.sp) },
            visualTransformation = VisualTransformation.None,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = if (compact) 12.sp else 14.sp, color = Color.White)
        )
        if (searchText.isNotBlank()) {
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.Search, contentDescription = "Temizle", tint = RmTextSecondary, modifier = Modifier.size(if (compact) 18.dp else 22.dp))
            }
        }
    }
}

/** Yükleniyor göstergesi. */
@Composable
private fun LoadingIndicator(compact: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
        ) {
            CircularProgressIndicator(color = RmAccent, strokeWidth = 3.dp, modifier = Modifier.size(if (compact) 28.dp else 36.dp))
            Text("İstasyonlar yükleniyor…", color = RmTextSecondary, fontSize = if (compact) 11.sp else 13.sp)
        }
    }
}

/** Hata mesajı. */
@Composable
private fun ErrorMessage(message: String, compact: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Radio,
                contentDescription = null,
                tint = Color(0xFFFF6B6B),
                modifier = Modifier.size(if (compact) 36.dp else 48.dp)
            )
            Text(
                text = message,
                color = Color(0xFFFFD0D6),
                fontSize = if (compact) 11.sp else 13.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp)
            )
        }
    }
}

/** Radyo İstasyon Listesi - Kaydırılabilir LazyColumn. */
@Composable
private fun StationList(
    stations: List<RadioStation>,
    currentStation: RadioStation?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    compact: Boolean,
    dims: RmDimens,
    isFavorite: (RadioStation) -> Boolean,
    onStationClick: (RadioStation) -> Unit,
    onFavoriteClick: (RadioStation) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 8.dp)
    ) {
        items(stations, key = { it.id }) { station ->
            StationListItem(
                station = station,
                isActive = currentStation?.id == station.id,
                isPlaying = currentStation?.id == station.id && isPlaying,
                isBuffering = currentStation?.id == station.id && isBuffering,
                isFavorite = isFavorite(station),
                compact = compact,
                onClick = { onStationClick(station) },
                onFavoriteClick = { onFavoriteClick(station) },
                dims = dims
            )
        }
    }
}

/** İstasyon liste öğesi (satır) - Logo, isim, şehir/tür, favori, oynat. */
@Composable
private fun StationListItem(
    station: RadioStation,
    isActive: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isFavorite: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    dims: RmDimens
) {
    val shape = RoundedCornerShape(if (compact) 12.dp else 15.dp)
    val start = Color(station.accentStart)
    val end = Color(station.accentEnd)
    val isPlayingThis = isActive && isPlaying

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = if (isPlayingThis) {
                    Brush.linearGradient(
                        colors = listOf(start.copy(alpha = 0.25f), Color(0xFF1A1E38).copy(alpha = 0.9f), Color(0xFF1A1E38)),
                        start = Offset.Zero,
                        end = Offset.Infinite
                    )
                } else if (isActive) {
                    Brush.horizontalGradient(listOf(RmPanelRaised, RmPanelRaised))
                } else {
                    Brush.horizontalGradient(listOf(Color(0xFF181C35), Color(0xFF181C35)))
                },
                shape = shape
            )
            .clip(shape)
            .border(
                width = if (isPlayingThis) 2.dp else if (isActive) 1.5.dp else 1.dp,
                color = if (isPlayingThis) start.copy(alpha = 0.95f) else if (isActive) start.copy(alpha = 0.85f) else RmBorderSoft,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${station.name} istasyonunu ${if (isPlaying) "duraklat" else "çal"} - ${station.genre}" }
            .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = if (compact) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Logo / favicon
        Box(
            modifier = Modifier
                .size(if (compact) 40.dp else 48.dp)
                .clip(RoundedCornerShape(if (compact) 8.dp else 10.dp))
                .background(Brush.linearGradient(listOf(start, end))),
            contentAlignment = Alignment.Center
        ) {
            StationLogo(
                logoUrl = station.logoUrl,
                stationName = station.name,
                size = if (compact) 32.dp else 40.dp
            )
        }
        Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
        // İsim ve şehir/tür
        Column(modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(end = 8.dp)
        ) {
            Text(
                text = station.name,
                color = Color.White,
                fontSize = if (compact) 13.sp else 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 16.sp else 19.sp)
            )
            Text(
                text = station.genre,
                color = RmTextTertiary,
                fontSize = if (compact) 10.sp else 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 13.sp else 15.sp)
            )
            if (station.bitrate != null) {
                Text(
                    text = "${station.countryFlag} ${station.bitrateDisplay}",
                    color = RmTextTertiary.copy(alpha = 0.7f),
                    fontSize = if (compact) 8.5.sp else 9.5.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = if (compact) 10.sp else 12.sp)
                )
            }
        }
        // Favori butonu
        Box(
            modifier = Modifier
                .size(if (compact) 28.dp else 34.dp)
                .clip(CircleShape)
                .background(if (isFavorite) Color(RmAccent.value).copy(alpha = 0.9f) else Color(0xFF1E2440))
                .border(1.dp, if (isFavorite) Color.White.copy(alpha = 0.4f) else RmBorder, CircleShape)
                .clickable(
                    role = Role.Button,
                    onClick = onFavoriteClick
                )
                .semantics { contentDescription = if (isFavorite) "Favorilerden çıkar" else "Favorilere ekle" }
                .padding(if (compact) 2.dp else 3.dp)
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = null,
                tint = if (isFavorite) Color.White else RmTextPrimary,
                modifier = Modifier.size(if (compact) 16.dp else 20.dp)
            )
        }
        Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
        // Oynat / duraklat yuvarlağı
        Box(
            modifier = Modifier
                .size(if (compact) 32.dp else 40.dp)
                .then(
                    if (isPlayingThis) {
                        Modifier.shadow(
                            elevation = if (compact) 6.dp else 8.dp,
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
                    if (isPlayingThis) {
                        Brush.verticalGradient(listOf(Color(0xFFF0528A), RmAccent))
                    } else if (isActive && isBuffering) {
                        Brush.verticalGradient(listOf(Color(0xFF888888), Color(0xFF666666)))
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
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(if (compact) 16.dp else 20.dp)
                )
            } else {
                Icon(
                    imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (isPlayingThis) Color.White else RmTextPrimary,
                    modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                )
            }
        }
    }
}

/** İstasyon logosu (favicon) yükleyici. */
@Composable
private fun StationLogo(
    logoUrl: String?,
    stationName: String,
    size: androidx.compose.ui.unit.Dp
) {
    var painter by remember(logoUrl) { mutableStateOf<Painter?>(null) }
    var loadError by remember(logoUrl) { mutableStateOf(false) }

    // Load bitmap in LaunchedEffect without composable calls in try-catch
    val bitmapHolder = remember(logoUrl) { mutableStateOf<android.graphics.Bitmap?>(null) }
    
    androidx.compose.runtime.LaunchedEffect(logoUrl) {
        if (logoUrl.isNullOrBlank()) return@LaunchedEffect
        loadError = false
        try {
            val url = java.net.URL(logoUrl)
            val connection = url.openConnection()
            connection.connectTimeout = 5000
            connection.readTimeout = 8000
            val inputStream = connection.getInputStream()
            val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            bitmapHolder.value = bitmap
        } catch (e: Exception) {
            loadError = true
            bitmapHolder.value = null
        }
    }
    
    // Create painter from bitmap outside of LaunchedEffect
    val currentBitmap = bitmapHolder.value
    if (currentBitmap != null && painter == null) {
        val imageBitmap = currentBitmap.asImageBitmap()
        painter = remember(imageBitmap) { BitmapPainter(imageBitmap) }
    }

    val fallbackInitial = stationName.take(1).uppercase()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.3f)),
        contentAlignment = Alignment.Center
    ) {
        if (painter != null) {
            androidx.compose.foundation.Image(
                painter = painter!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(6.dp))
            )
        } else {
            Text(
                text = fallbackInitial,
                color = Color.White,
                fontSize = (size.value * 0.45f).sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(lineHeight = (size.value * 0.55f).sp)
            )
        }
    }
}

/** Çalan radyo için hareketli 4 çubuklu ekolayzır. */
@Composable
private fun RadioEqualizer(compact: Boolean) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "radioEq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2832f,
        animationSpec = infiniteRepeatable(
            tween(1600, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "phase"
    )
    androidx.compose.foundation.Canvas(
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

/** RadioScreen içinde kullanılmayan ama diğer ekranlarda gerekebilecek sabit renk. */
@Suppress("unused")
private val radioIdleTint = RmTextSecondary